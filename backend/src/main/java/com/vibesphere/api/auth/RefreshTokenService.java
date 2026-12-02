package com.vibesphere.api.auth;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.security.TokenHasher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Opaque refresh tokens with rotation and reuse detection.
 *
 * rotate(): a valid token is revoked and replaced in the same family. Presenting a token that was already rotated is
 * treated as theft: the entire family is revoked and an audit row is written. Because rotation must commit even on
 * failure paths, these methods return Optional.empty() instead of throwing (a thrown exception would roll back the
 * family revocation).
 *
 * Known limitation: two tabs refreshing with the same token at the same instant will look like reuse and sign the
 * user out. The web client serialises refreshes inside one tab (single-flight), and the refresh token is kept in
 * per-tab sessionStorage, so a second tab has its own session (a browser's "duplicate tab" copies it: rare).
 */
@Service
public class RefreshTokenService {
    public record Rotation(Long userId, String newToken) {}

    private final RefreshTokenRepository repo;
    private final AuditService audit;
    private final Clock clock;
    private final Duration ttl;
    private final Duration familyMax;

    public RefreshTokenService(RefreshTokenRepository repo, AuditService audit, Clock clock,
                               @Value("${app.auth.refresh-ttl-days:7}") long ttlDays,
                               @Value("${app.auth.refresh-family-max-days:30}") long familyMaxDays) {
        this.repo = repo; this.audit = audit; this.clock = clock;
        this.ttl = Duration.ofDays(ttlDays); this.familyMax = Duration.ofDays(familyMaxDays);
    }

    /** Starts a new family (login/register). Returns the raw token; only its hash is stored. */
    @Transactional
    public String issue(Long userId) {
        Instant now = clock.instant();
        return store(userId, UUID.randomUUID().toString(), now, now);
    }

    @Transactional
    public Optional<Rotation> rotate(String presented) {
        if (presented == null || presented.isBlank()) return Optional.empty();
        Instant now = clock.instant();
        Optional<RefreshToken> found = repo.findByTokenHash(TokenHasher.sha256Hex(presented));
        if (found.isEmpty()) return Optional.empty();
        RefreshToken rt = found.get();
        if (rt.getRevokedAt() != null) { // reuse of a rotated/revoked token: assume theft
            repo.revokeFamily(rt.getFamilyId(), now);
            audit.record(rt.getUserId(), "REFRESH_TOKEN_REUSE_DETECTED", "USER", rt.getUserId(), "family revoked");
            return Optional.empty();
        }
        Instant familyEnd = rt.getFamilyStartedAt().plus(familyMax);
        if (!rt.getExpiresAt().isAfter(now) || !familyEnd.isAfter(now)) {
            rt.setRevokedAt(now);
            repo.save(rt);
            return Optional.empty();
        }
        rt.setRevokedAt(now);
        repo.save(rt);
        String next = store(rt.getUserId(), rt.getFamilyId(), rt.getFamilyStartedAt(), now);
        return Optional.of(new Rotation(rt.getUserId(), next));
    }

    /** Logout: revoke the whole family of the presented token. Unknown tokens are ignored. */
    @Transactional
    public void revokeFamilyOf(String presented) {
        if (presented == null || presented.isBlank()) return;
        repo.findByTokenHash(TokenHasher.sha256Hex(presented)).ifPresent(rt -> repo.revokeFamily(rt.getFamilyId(), clock.instant()));
    }

    @Transactional
    public void revokeAll(Long userId) { repo.revokeAllForUser(userId, clock.instant()); }

    /** Housekeeping: rows that expired more than a day ago can no longer matter. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeExpired() { repo.purgeExpiredBefore(clock.instant().minus(Duration.ofDays(1))); }

    private String store(Long userId, String familyId, Instant familyStart, Instant now) {
        String raw = TokenHasher.newToken();
        Instant expires = now.plus(ttl);
        Instant familyEnd = familyStart.plus(familyMax);
        if (expires.isAfter(familyEnd)) expires = familyEnd;
        repo.save(new RefreshToken(userId, TokenHasher.sha256Hex(raw), familyId, familyStart, now, expires));
        return raw;
    }
}
