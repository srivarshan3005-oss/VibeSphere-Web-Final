package com.vibesphere.api.auth;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Revokes every session of a user: access tokens (token_version bump) and refresh tokens. */
@Service
public class SessionService {
    private final UserRepository users;
    private final RefreshTokenService refreshTokens;
    private final AuditService audit;

    public SessionService(UserRepository users, RefreshTokenService refreshTokens, AuditService audit) {
        this.users = users; this.refreshTokens = refreshTokens; this.audit = audit;
    }

    @Transactional
    public void revokeAllSessions(AppUser target, Long actorId, String reason) {
        target.setTokenVersion(target.getTokenVersion() + 1);
        users.save(target);
        refreshTokens.revokeAll(target.getId());
        audit.record(actorId, "SESSIONS_REVOKED", "USER", target.getId(), reason);
    }
}
