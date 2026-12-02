package com.vibesphere.api.upload;

import jakarta.persistence.*;

import java.time.Instant;

/** Who uploaded a file. Files uploaded before Milestone 1 have no row; their access is derived from the content that uses them. */
@Entity
@Table(name = "uploads")
public class StoredUpload {
    @Id @Column(length = 64) private String id; // stored file name, e.g. <uuid>.jpg
    @Column(name = "owner_id", nullable = false) private Long ownerId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    protected StoredUpload() {}
    public StoredUpload(String id, Long ownerId) { this.id = id; this.ownerId = ownerId; }
    public String getId() { return id; }
    public Long getOwnerId() { return ownerId; }
}
