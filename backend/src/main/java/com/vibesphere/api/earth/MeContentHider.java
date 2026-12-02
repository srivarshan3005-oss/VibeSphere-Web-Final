package com.vibesphere.api.earth;

import com.vibesphere.api.safety.ContentHider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Set;

/**
 * Lets platform moderators remove reported missions (soft delete) and discussion updates (hidden). Reported impact
 * figures are NOT removable here: they are handled through the impact review workflow so the history stays intact.
 */
@Component
public class MeContentHider implements ContentHider {
    private final MeRepositories.Missions missions;
    private final MeRepositories.Updates updates;

    public MeContentHider(MeRepositories.Missions missions, MeRepositories.Updates updates) { this.missions = missions; this.updates = updates; }

    @Override public boolean supports(String type) { return Set.of("ME_MISSION", "ME_UPDATE").contains(type); }

    @Override @Transactional
    public void hide(String type, Long id, Long moderatorId) {
        if ("ME_MISSION".equals(type)) {
            MeMission m = missions.findLive(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported mission no longer exists"));
            m.deletedAt = Instant.now();
            missions.save(m);
        } else {
            MeUpdate u = updates.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported update no longer exists"));
            u.hidden = true;
            updates.save(u);
        }
    }
}
