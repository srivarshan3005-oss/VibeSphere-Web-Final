package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;

/** Life Branch persistence entity for table lb_journeys. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_journeys")
public class LifeJourney {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "owner_id", nullable = false)
    Long ownerId;

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "description", length = 4000)
    String description;

    @Column(name = "visibility", nullable = false, length = 10)
    String visibility = "PRIVATE";

    @Column(name = "status", nullable = false, length = 10)
    String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt = Instant.now();

    @Column(name = "deleted_at")
    Instant deletedAt;

    protected LifeJourney() {}

    public Long getId() { return id; }
}
