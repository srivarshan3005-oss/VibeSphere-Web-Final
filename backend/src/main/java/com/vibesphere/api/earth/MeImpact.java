package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** One impact figure. status is REPORTED, ESTIMATED or VERIFIED; the database enforces the verification rules too. */
@Entity
@Table(name = "me_impacts")
public class MeImpact {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "mission_id", nullable = false) Long missionId;
    @Column(name = "reported_by", nullable = false) Long reportedBy;
    @Column(nullable = false, length = 60) String category;
    @Column(nullable = false, precision = 18, scale = 4) BigDecimal value;
    @Column(nullable = false, length = 30) String unit;
    @Column(length = 1000) String method;
    @Column(length = 500) String source;
    @Column(name = "measured_on") LocalDate measuredOn;
    @Column(nullable = false, length = 9) String status = "REPORTED";
    @Column(nullable = false, length = 1000) String explanation;
    @Column(name = "verified_by") Long verifiedBy;
    @Column(name = "verified_at") Instant verifiedAt;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) Instant updatedAt = Instant.now();

    protected MeImpact() {}
    public Long getId() { return id; }
}
