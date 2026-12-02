package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** Life Branch persistence entity for table lb_decisions. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_decisions")
public class LifeDecision {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "branch_id")
    Long branchId;

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "context", length = 2000)
    String context;

    @Column(name = "chosen_option", length = 500)
    String chosenOption;

    @Column(name = "decided_on")
    LocalDate decidedOn;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected LifeDecision() {}

    public Long getId() { return id; }
}
