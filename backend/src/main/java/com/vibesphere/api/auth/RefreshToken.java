package com.vibesphere.api.auth;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Server-side record of one refresh token. Only the SHA-256 of the token is stored. Every rotation creates a new row in
 * the same family; presenting an already-rotated token revokes the whole family (theft detection).
 */
@Entity
@Table(name = "refresh_tokens",
        uniqueConstraints = @UniqueConstraint(name = "uq_refresh_hash", columnNames = "token_hash"),
        indexes = {@Index(name = "idx_refresh_user", columnList = "user_id"), @Index(name = "idx_refresh_family", columnList = "family_id")})
public class RefreshToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "token_hash", nullable = false, length = 64) private String tokenHash;
    @Column(name = "family_id", nullable = false, length = 36) private String familyId;
    @Column(name = "family_started_at", nullable = false) private Instant familyStartedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "revoked_at") private Instant revokedAt;

    protected RefreshToken() {}
    public RefreshToken(Long userId, String tokenHash, String familyId, Instant familyStartedAt, Instant createdAt, Instant expiresAt) {
        this.userId = userId; this.tokenHash = tokenHash; this.familyId = familyId;
        this.familyStartedAt = familyStartedAt; this.createdAt = createdAt; this.expiresAt = expiresAt;
    }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTokenHash() { return tokenHash; }
    public String getFamilyId() { return familyId; }
    public Instant getFamilyStartedAt() { return familyStartedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant t) { this.revokedAt = t; }
}
