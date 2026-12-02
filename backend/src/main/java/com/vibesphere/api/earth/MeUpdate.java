package com.vibesphere.api.earth;

import jakarta.persistence.*;
import java.time.Instant;

/** Progress update or discussion post. Moderators hide it; it is never silently deleted. */
@Entity
@Table(name = "me_updates")
public class MeUpdate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "mission_id", nullable = false) Long missionId;
    @Column(name = "author_id", nullable = false) Long authorId;
    @Column(name = "parent_id") Long parentId;
    @Column(nullable = false, length = 4000) String body;
    @Column(nullable = false) boolean hidden = false;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt = Instant.now();

    protected MeUpdate() {}
    public Long getId() { return id; }
}
