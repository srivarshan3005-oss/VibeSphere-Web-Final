package com.vibesphere.api.life;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Per-journey collaborator. Composite key (journey_id, user_id). Roles: VIEWER, EDITOR. */
@Entity
@Table(name = "lb_journey_members")
@IdClass(LifeMember.Key.class)
public class LifeMember {
    @Id @Column(name = "journey_id") Long journeyId;
    @Id @Column(name = "user_id") Long userId;
    @Column(nullable = false, length = 12) String role;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected LifeMember() {}
    public LifeMember(Long journeyId, Long userId, String role) { this.journeyId = journeyId; this.userId = userId; this.role = role; }

    public Long getJourneyId() { return journeyId; }
    public Long getUserId() { return userId; }
    public String getRole() { return role; }

    public static class Key implements Serializable {
        public Long journeyId;
        public Long userId;
        public Key() {}
        public Key(Long journeyId, Long userId) { this.journeyId = journeyId; this.userId = userId; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(journeyId, k.journeyId) && Objects.equals(userId, k.userId); }
        @Override public int hashCode() { return Objects.hash(journeyId, userId); }
    }
}
