package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "me_milestones")
public class MeMilestone {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "mission_id", nullable = false) Long missionId;
    @Column(name = "created_by", nullable = false) Long createdBy;
    @Column(nullable = false, length = 160) String title;
    @Column(name = "due_date") LocalDate dueDate;
    @Column(nullable = false, length = 8) String status = "PENDING";
    @Column(name = "completed_at") Instant completedAt;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected MeMilestone() {}
    public Long getId() { return id; }
}
