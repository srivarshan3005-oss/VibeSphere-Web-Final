package com.vibesphere.api.worlds;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Per-world collaborator. Composite key (world_id, user_id). */
@Entity
@Table(name = "pw_world_members")
@IdClass(WorldMember.Key.class)
public class WorldMember {
    @Id
    @Column(name = "world_id")
    private Long worldId;

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 12)
    private String role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WorldMember() {}

    public WorldMember(Long worldId, Long userId, String role) {
        this.worldId = worldId;
        this.userId = userId;
        this.role = role;
    }

    public Long getWorldId() { return worldId; }
    public Long getUserId() { return userId; }
    public String getRole() { return role; }
    public void setRole(String v) { role = v; }

    public static class Key implements Serializable {
        public Long worldId;
        public Long userId;

        public Key() {}
        public Key(Long worldId, Long userId) { this.worldId = worldId; this.userId = userId; }

        @Override public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(worldId, k.worldId) && Objects.equals(userId, k.userId);
        }
        @Override public int hashCode() { return Objects.hash(worldId, userId); }
    }
}
