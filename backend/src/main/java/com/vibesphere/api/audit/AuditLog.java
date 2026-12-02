package com.vibesphere.api.audit;

import jakarta.persistence.*;

import java.time.Instant;

/** Append-only record of security-relevant actions. Never store secrets, tokens or passwords in {@code detail}. */
@Entity
@Table(name = "audit_log", indexes = {
        @Index(name = "idx_audit_created", columnList = "created_at"),
        @Index(name = "idx_audit_actor", columnList = "actor_id")})
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "actor_id") private Long actorId;
    @Column(nullable = false, length = 60) private String action;
    @Column(name = "target_type", length = 30) private String targetType;
    @Column(name = "target_id") private Long targetId;
    @Column(length = 500) private String detail;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    protected AuditLog() {}
    public AuditLog(Long actorId, String action, String targetType, Long targetId, String detail) {
        this.actorId = actorId; this.action = action; this.targetType = targetType; this.targetId = targetId;
        this.detail = detail == null ? null : (detail.length() > 500 ? detail.substring(0, 500) : detail);
    }
    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public String getDetail() { return detail; }
    public Instant getCreatedAt() { return createdAt; }
}
