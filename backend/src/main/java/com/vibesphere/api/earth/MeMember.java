package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Mission member (MEMBER, COORDINATOR or REVIEWER). The owner is implicit and not stored here. */
@Entity
@Table(name = "me_members")
@IdClass(MeMember.Key.class)
public class MeMember {
    @Id @Column(name = "mission_id") Long missionId;
    @Id @Column(name = "user_id") Long userId;
    @Column(nullable = false, length = 12) String role;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected MeMember() {}
    public MeMember(Long missionId, Long userId, String role) { this.missionId = missionId; this.userId = userId; this.role = role; }
    public Long getMissionId() { return missionId; }
    public Long getUserId() { return userId; }
    public String getRole() { return role; }

    public static class Key implements Serializable {
        public Long missionId;
        public Long userId;
        public Key() {}
        public Key(Long missionId, Long userId) { this.missionId = missionId; this.userId = userId; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(missionId, k.missionId) && Objects.equals(userId, k.userId); }
        @Override public int hashCode() { return Objects.hash(missionId, userId); }
    }
}
