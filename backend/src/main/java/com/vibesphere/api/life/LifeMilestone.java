package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** Life Branch persistence entity for table lb_milestones. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_milestones")
public class LifeMilestone {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "goal_id")
    Long goalId;

    @Column(name = "branch_id")
    Long branchId;

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "due_date")
    LocalDate dueDate;

    @Column(name = "completed_at")
    Instant completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected LifeMilestone() {}

    public Long getId() { return id; }
}
