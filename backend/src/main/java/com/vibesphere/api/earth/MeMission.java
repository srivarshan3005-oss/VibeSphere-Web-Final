package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.time.Instant;

/** Mission Earth mission / initiative / restoration project (table me_missions). */
@Entity
@Table(name = "me_missions")
public class MeMission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "owner_id", nullable = false) Long ownerId;
    @Column(nullable = false, length = 160) String title;
    @Column(length = 4000) String summary;
    @Column(nullable = false, length = 12) String kind = "MISSION";
    @Column(length = 60) String topic;
    @Column(name = "region_text", length = 120) String regionText;
    @Column(nullable = false, length = 10) String status = "DRAFT";
    @Column(nullable = false, length = 10) String visibility = "PUBLIC";
    @Version @Column(nullable = false) Long version = 0L;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) Instant updatedAt = Instant.now();
    @Column(name = "deleted_at") Instant deletedAt;

    protected MeMission() {}
    public Long getId() { return id; }
}
