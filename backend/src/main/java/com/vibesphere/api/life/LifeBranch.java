package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;

/** Life Branch persistence entity for table lb_branches. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_branches")
public class LifeBranch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "parent_id")
    Long parentId;

    @Column(name = "kind", nullable = false, length = 12)
    String kind = "ALTERNATIVE";

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "description", length = 4000)
    String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt = Instant.now();

    protected LifeBranch() {}

    public Long getId() { return id; }
}
