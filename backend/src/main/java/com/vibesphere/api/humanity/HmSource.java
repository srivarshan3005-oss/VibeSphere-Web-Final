package com.vibesphere.api.humanity;

import jakarta.persistence.*;
import java.time.Instant;

/** Humanity Mind persistence entity for table hm_sources. Package-private fields. */
@Entity
@Table(name = "hm_sources")
public class HmSource {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "entry_id", nullable = false)
    Long entryId;

    @Column(name = "added_by", nullable = false)
    Long addedBy;

    @Column(name = "label", nullable = false, length = 200)
    String label;

    @Column(name = "url", length = 2048)
    String url;

    @Column(name = "note", length = 1000)
    String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected HmSource() {}

    public Long getId() { return id; }
}
