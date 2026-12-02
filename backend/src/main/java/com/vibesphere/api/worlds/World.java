package com.vibesphere.api.worlds;

import com.vibesphere.api.user.AppUser;
import jakarta.persistence.*;

import java.time.Instant;

/** A possibility world: the top-level container for scenarios, items, members, evidence and history. */
@Entity
@Table(name = "pw_worlds")
public class World {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private AppUser owner;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 4000)
    private String description;

    @Column(nullable = false, length = 10)
    private String visibility = "PRIVATE";

    @Column(nullable = false)
    private int version = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected World() {}

    public World(AppUser owner, String title, String description, String visibility) {
        this.owner = owner;
        this.title = title;
        this.description = description;
        this.visibility = visibility;
    }

    public Long getId() { return id; }
    public AppUser getOwner() { return owner; }
    public String getTitle() { return title; }
    public void setTitle(String v) { title = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { description = v; }
    public String getVisibility() { return visibility; }
    public void setVisibility(String v) { visibility = v; }
    public int getVersion() { return version; }
    public void bumpVersion() { version++; updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public void softDelete() { deletedAt = Instant.now(); }
    public boolean isDeleted() { return deletedAt != null; }
}
