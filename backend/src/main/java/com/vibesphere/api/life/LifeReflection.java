package com.vibesphere.api.life;

import jakarta.persistence.*;
import java.time.Instant;

/** Life Branch persistence entity for table lb_reflections. Generated mapping; fields are package-private. */
@Entity
@Table(name = "lb_reflections")
public class LifeReflection {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "journey_id", nullable = false)
    Long journeyId;

    @Column(name = "author_id", nullable = false)
    Long authorId;

    @Column(name = "kind", nullable = false, length = 10)
    String kind = "REFLECTION";

    @Column(name = "body", nullable = false, length = 8000)
    String body;

    @Column(name = "attachment_url", length = 2048)
    String attachmentUrl;

    @Column(name = "shared_with_members", nullable = false)
    boolean sharedWithMembers = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt = Instant.now();

    protected LifeReflection() {}

    public Long getId() { return id; }
}
