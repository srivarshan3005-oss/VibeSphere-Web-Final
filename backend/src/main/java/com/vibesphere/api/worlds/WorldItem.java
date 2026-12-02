package com.vibesphere.api.worlds;

import jakarta.persistence.*;

import java.time.Instant;

/** An assumption, constraint, risk, uncertainty or opportunity recorded against a world. */
@Entity
@Table(name = "pw_world_items")
public class WorldItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "world_id", nullable = false)
    private Long worldId;

    @Column(nullable = false, length = 20)
    private String kind;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String detail;

    private Double probability;

    private Integer impact;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WorldItem() {}

    public WorldItem(Long worldId, String kind, String title, String detail, Double probability, Integer impact, Long createdBy) {
        this.worldId = worldId;
        this.kind = kind;
        this.title = title;
        this.detail = detail;
        this.probability = probability;
        this.impact = impact;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public Long getWorldId() { return worldId; }
    public String getKind() { return kind; }
    public String getTitle() { return title; }
    public String getDetail() { return detail; }
    public Double getProbability() { return probability; }
    public Integer getImpact() { return impact; }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
