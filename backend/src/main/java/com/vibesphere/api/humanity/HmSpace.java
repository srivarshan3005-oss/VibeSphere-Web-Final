package com.vibesphere.api.humanity;

import jakarta.persistence.*;
import java.time.Instant;

/** Humanity Mind persistence entity for table hm_spaces. Package-private fields. */
@Entity
@Table(name = "hm_spaces")
public class HmSpace {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "owner_id", nullable = false)
    Long ownerId;

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "description", length = 4000)
    String description;

    @Column(name = "topic", length = 60)
    String topic;

    @Column(name = "visibility", nullable = false, length = 10)
    String visibility = "PUBLIC";

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt = Instant.now();

    @Column(name = "deleted_at")
    Instant deletedAt;

    protected HmSpace() {}

    public Long getId() { return id; }
}
