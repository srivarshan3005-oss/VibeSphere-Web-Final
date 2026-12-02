package com.vibesphere.api.worlds;

import jakarta.persistence.*;

import java.time.Instant;

/** A named branch of a world. parentId links branches into a tree. modelJson holds the scenario model. */
@Entity
@Table(name = "pw_scenarios")
public class Scenario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "world_id", nullable = false)
    private Long worldId;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(name = "model_json", nullable = false, columnDefinition = "TEXT")
    private String modelJson = "{}";

    @Column(nullable = false)
    private int version = 1;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Scenario() {}

    public Scenario(Long worldId, Long parentId, String name, String description, String modelJson, Long createdBy) {
        this.worldId = worldId;
        this.parentId = parentId;
        this.name = name;
        this.description = description;
        this.modelJson = modelJson;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Long getWorldId() { return worldId; }
    public Long getParentId() { return parentId; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { description = v; }
    public String getModelJson() { return modelJson; }
    public void setModelJson(String v) { modelJson = v; }
    public int getVersion() { return version; }
    public void bumpVersion() { version++; updatedAt = Instant.now(); }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
