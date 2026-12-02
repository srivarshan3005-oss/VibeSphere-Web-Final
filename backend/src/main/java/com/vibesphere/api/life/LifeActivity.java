package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;

/** Life Branch persistence entity for table lb_activity. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_activity")
public class LifeActivity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "actor_id")
    Long actorId;

    @Column(name = "action", nullable = false, length = 60)
    String action;

    @Column(name = "detail", length = 300)
    String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected LifeActivity() {}

    public Long getId() { return id; }
}
