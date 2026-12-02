package com.vibesphere.api.humanity;

import jakarta.persistence.*;
import java.time.Instant;

/** Humanity Mind persistence entity for table hm_comments. Package-private fields. */
@Entity
@Table(name = "hm_comments")
public class HmComment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "entry_id", nullable = false)
    Long entryId;

    @Column(name = "author_id", nullable = false)
    Long authorId;

    @Column(name = "body", nullable = false, length = 2000)
    String body;

    @Column(name = "hidden", nullable = false)
    boolean hidden = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected HmComment() {}

    public Long getId() { return id; }
}
