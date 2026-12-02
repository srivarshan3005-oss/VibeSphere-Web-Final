package com.vibesphere.api.humanity;

import jakarta.persistence.*;
import java.time.Instant;

/** Humanity Mind persistence entity for table hm_entries. Package-private fields. */
@Entity
@Table(name = "hm_entries")
public class HmEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "space_id", nullable = false)
    Long spaceId;

    @Column(name = "author_id", nullable = false)
    Long authorId;

    @Column(name = "kind", nullable = false, length = 14)
    String kind;

    @Column(name = "title", nullable = false, length = 200)
    String title;

    @Column(name = "body", nullable = false, length = 8000)
    String body;

    @Column(name = "status", nullable = false, length = 10)
    String status = "OPEN";

    @Column(name = "hidden", nullable = false)
    boolean hidden = false;

    @Column(name = "ai_generated", nullable = false)
    boolean aiGenerated = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt = Instant.now();

    protected HmEntry() {}

    public Long getId() { return id; }
}
