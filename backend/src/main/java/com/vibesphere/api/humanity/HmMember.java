package com.vibesphere.api.humanity;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Space member (MEMBER or MODERATOR). The owner is implicit and not stored here. */
@Entity
@Table(name = "hm_space_members")
@IdClass(HmMember.Key.class)
public class HmMember {
    @Id @Column(name = "space_id") Long spaceId;
    @Id @Column(name = "user_id") Long userId;
    @Column(nullable = false, length = 12) String role;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected HmMember() {}
    public HmMember(Long spaceId, Long userId, String role) { this.spaceId = spaceId; this.userId = userId; this.role = role; }
    public Long getSpaceId() { return spaceId; }
    public Long getUserId() { return userId; }
    public String getRole() { return role; }

    public static class Key implements Serializable {
        public Long spaceId;
        public Long userId;
        public Key() {}
        public Key(Long spaceId, Long userId) { this.spaceId = spaceId; this.userId = userId; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(spaceId, k.spaceId) && Objects.equals(userId, k.userId); }
        @Override public int hashCode() { return Objects.hash(spaceId, userId); }
    }
}
