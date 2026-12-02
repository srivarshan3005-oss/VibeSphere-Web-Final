package com.vibesphere.api.notify;

import jakarta.persistence.*;
import java.time.Instant;

/** One real event addressed to one user. Holds facts only; text is rendered at read time after an access check. */
@Entity
@Table(name = "notifications")
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "user_id", nullable = false) Long userId;
    @Column(name = "actor_id") Long actorId;
    @Column(nullable = false, length = 40) String type;
    @Column(name = "scope_type", nullable = false, length = 20) String scopeType;
    @Column(name = "scope_id", nullable = false) Long scopeId;
    @Column(name = "target_type", length = 20) String targetType;
    @Column(name = "target_id") Long targetId;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();
    @Column(name = "read_at") Instant readAt;

    protected Notification() {}
    public Long getId() { return id; }
}
