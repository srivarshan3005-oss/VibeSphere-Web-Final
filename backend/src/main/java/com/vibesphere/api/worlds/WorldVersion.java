package com.vibesphere.api.worlds;

import jakarta.persistence.*;

import java.time.Instant;

/** Immutable snapshot written on every change, so history can be listed and compared. */
@Entity
@Table(name = "pw_versions", uniqueConstraints = @UniqueConstraint(name = "uq_pw_versions", columnNames = {"world_id", "scenario_id", "version"}))
public class WorldVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "world_id", nullable = false)
    private Long worldId;

    @Column(name = "scenario_id")
    private Long scenarioId;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String snapshot;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WorldVersion() {}

    public WorldVersion(Long worldId, Long scenarioId, int version, String snapshot, Long actorId) {
        this.worldId = worldId;
        this.scenarioId = scenarioId;
        this.version = version;
        this.snapshot = snapshot;
        this.actorId = actorId;
    }

    public Long getId() { return id; }
    public Long getWorldId() { return worldId; }
    public Long getScenarioId() { return scenarioId; }
    public int getVersion() { return version; }
    public String getSnapshot() { return snapshot; }
    public Long getActorId() { return actorId; }
    public Instant getCreatedAt() { return createdAt; }
}
