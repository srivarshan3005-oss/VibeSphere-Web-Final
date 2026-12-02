package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** Life Branch persistence entity for table lb_goals. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_goals")
public class LifeGoal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "branch_id")
    Long branchId;

    @Column(name = "category", nullable = false, length = 12)
    String category = "OTHER";

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "description", length = 2000)
    String description;

    @Column(name = "status", nullable = false, length = 12)
    String status = "OPEN";

    @Column(name = "progress", nullable = false)
    int progress = 0;

    @Column(name = "target_date")
    LocalDate targetDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt = Instant.now();

    protected LifeGoal() {}

    public Long getId() { return id; }
}
