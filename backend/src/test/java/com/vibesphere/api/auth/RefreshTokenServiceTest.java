package com.vibesphere.api.auth;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.security.TokenHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RefreshTokenServiceTest {
    private final List<RefreshToken> rows = new ArrayList<>();
    private RefreshTokenRepository repo;
    private AuditService audit;
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private RefreshTokenService svc;

    @BeforeEach void setUp() {
        repo = mock(RefreshTokenRepository.class);
        audit = mock(AuditService.class);
        when(repo.save(any(RefreshToken.class))).thenAnswer(i -> { RefreshToken t = i.getArgument(0); if (!rows.contains(t)) rows.add(t); return t; });
        when(repo.findByTokenHash(anyString())).thenAnswer(i -> rows.stream().filter(t -> t.getTokenHash().equals(i.getArgument(0))).findFirst());
        when(repo.revokeFamily(anyString(), any(Instant.class))).thenAnswer(i -> {
            rows.stream().filter(t -> t.getFamilyId().equals(i.getArgument(0)) && t.getRevokedAt() == null).forEach(t -> t.setRevokedAt(i.getArgument(1)));
            return 1;
        });
        Clock clock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId z) { return this; }
            @Override public Instant instant() { return now; }
        };
        svc = new RefreshTokenService(repo, audit, clock, 7, 30);
    }

    @Test void onlyTheHashIsStored() {
        String raw = svc.issue(1L);
        assertEquals(1, rows.size());
        assertNotEquals(raw, rows.get(0).getTokenHash());
        assertEquals(TokenHasher.sha256Hex(raw), rows.get(0).getTokenHash());
    }

    @Test void rotationIssuesANewTokenInTheSameFamilyAndRetiresTheOldOne() {
        String first = svc.issue(1L);
        var rotation = svc.rotate(first).orElseThrow();
        assertEquals(1L, rotation.userId());
        assertNotEquals(first, rotation.newToken());
        assertEquals(2, rows.size());
        assertEquals(rows.get(0).getFamilyId(), rows.get(1).getFamilyId());
        assertNotNull(rows.get(0).getRevokedAt());
        assertNull(rows.get(1).getRevokedAt());
    }

    @Test void reusingARotatedTokenRevokesTheWholeFamilyAndIsAudited() {
        String first = svc.issue(1L);
        String second = svc.rotate(first).orElseThrow().newToken();
        assertTrue(svc.rotate(first).isEmpty());                 // replay of the old token
        assertTrue(rows.stream().allMatch(t -> t.getRevokedAt() != null)); // the legitimate new token is dead too
        assertTrue(svc.rotate(second).isEmpty());
        verify(audit, atLeastOnce()).record(eq(1L), eq("REFRESH_TOKEN_REUSE_DETECTED"), anyString(), eq(1L), anyString());
    }

    @Test void unknownBlankAndExpiredTokensAreRejected() {
        assertTrue(svc.rotate("nope").isEmpty());
        assertTrue(svc.rotate(" ").isEmpty());
        assertTrue(svc.rotate(null).isEmpty());
        String t = svc.issue(1L);
        now = now.plus(Duration.ofDays(8));
        assertTrue(svc.rotate(t).isEmpty());
    }

    @Test void sessionsCannotOutliveTheFamilyCap() {
        String t = svc.issue(1L);
        for (int day = 0; day < 4; day++) { now = now.plus(Duration.ofDays(6)); t = svc.rotate(t).orElseThrow().newToken(); }
        now = now.plus(Duration.ofDays(7)); // 31 days after the first login
        assertTrue(svc.rotate(t).isEmpty());
    }

    @Test void logoutRevokesTheFamily() {
        String first = svc.issue(1L);
        String second = svc.rotate(first).orElseThrow().newToken();
        svc.revokeFamilyOf(second);
        assertTrue(rows.stream().allMatch(t -> t.getRevokedAt() != null));
        assertEquals(Optional.empty(), svc.rotate(second));
    }
}
