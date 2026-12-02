package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.time.Instant;

/** Append-only review history. The service never updates or deletes these rows. */
@Entity
@Table(name = "me_impact_reviews")
public class MeImpactReview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "impact_id", nullable = false) Long impactId;
    @Column(name = "reviewer_id", nullable = false) Long reviewerId;
    @Column(nullable = false, length = 20) String decision;
    @Column(nullable = false, length = 1000) String note;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected MeImpactReview() {}
    public MeImpactReview(Long impactId, Long reviewerId, String decision, String note) {
        this.impactId = impactId; this.reviewerId = reviewerId; this.decision = decision; this.note = note;
    }
    public Long getId() { return id; }
}
