package com.vibesphere.api.humanity;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** One vote per user per entry, value +1 or -1. */
@Entity
@Table(name = "hm_votes")
@IdClass(HmVote.Key.class)
public class HmVote {
    @Id @Column(name = "entry_id") Long entryId;
    @Id @Column(name = "user_id") Long userId;
    @Column(name = "value", nullable = false) short value;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected HmVote() {}
    public HmVote(Long entryId, Long userId, short value) { this.entryId = entryId; this.userId = userId; this.value = value; }
    public short getValue() { return value; }

    public static class Key implements Serializable {
        public Long entryId;
        public Long userId;
        public Key() {}
        public Key(Long entryId, Long userId) { this.entryId = entryId; this.userId = userId; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(entryId, k.entryId) && Objects.equals(userId, k.userId); }
        @Override public int hashCode() { return Objects.hash(entryId, userId); }
    }
}
