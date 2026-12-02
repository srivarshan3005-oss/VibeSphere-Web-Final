package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;

/** Life Branch persistence entity for table lb_habits. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_habits")
public class LifeHabit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "title", nullable = false, length = 160)
    String title;

    @Column(name = "cadence", nullable = false, length = 8)
    String cadence = "DAILY";

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected LifeHabit() {}

    public Long getId() { return id; }
}
