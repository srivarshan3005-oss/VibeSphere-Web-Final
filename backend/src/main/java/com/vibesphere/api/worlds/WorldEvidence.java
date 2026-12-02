package com.vibesphere.api.worlds;

import jakarta.persistence.*;

import java.time.Instant;

/** Evidence or source attached to a world, an item or a scenario. */
@Entity
@Table(name = "pw_evidence")
public class WorldEvidence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "world_id", nullable = false)
    private Long worldId;

    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "scenario_id")
    private Long scenarioId;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(name = "source_url", length = 2048)
    private String sourceUrl;

    @Column(length = 2000)
    private String note;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WorldEvidence() {}

    public WorldEvidence(Long worldId, Long itemId, Long scenarioId, String label, String sourceUrl, String note, Long createdBy) {
        this.worldId = worldId;
        this.itemId = itemId;
        this.scenarioId = scenarioId;
        this.label = label;
        this.sourceUrl = sourceUrl;
        this.note = note;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Long getWorldId() { return worldId; }
    public Long getItemId() { return itemId; }
    public Long getScenarioId() { return scenarioId; }
    public String getLabel() { return label; }
    public String getSourceUrl() { return sourceUrl; }
    public String getNote() { return note; }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
