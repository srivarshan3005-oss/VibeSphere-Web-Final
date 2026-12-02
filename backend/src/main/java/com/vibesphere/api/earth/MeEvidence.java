package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** A human-entered evidence reference (https link, stored upload path, or a note). Never generated. */
@Entity
@Table(name = "me_evidence")
public class MeEvidence {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "mission_id", nullable = false) Long missionId;
    @Column(name = "submitted_by", nullable = false) Long submittedBy;
    @Column(nullable = false, length = 160) String label;
    @Column(length = 500) String url;
    @Column(length = 2000) String note;
    @Column(name = "collected_on") LocalDate collectedOn;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected MeEvidence() {}
    public Long getId() { return id; }
}
