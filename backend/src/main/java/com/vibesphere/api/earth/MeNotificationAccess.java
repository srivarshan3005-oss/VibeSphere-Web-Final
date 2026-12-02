package com.vibesphere.api.earth;

import com.vibesphere.api.notify.NotificationScopeAccess;
import org.springframework.stereotype.Component;

/** A Mission Earth notification is visible only while the user can still see the mission. */
@Component
public class MeNotificationAccess implements NotificationScopeAccess {
    private final MeRepositories.Missions missions;
    private final MeAccess access;

    public MeNotificationAccess(MeRepositories.Missions missions, MeAccess access) { this.missions = missions; this.access = access; }

    @Override public boolean supports(String scopeType) { return "ME_MISSION".equals(scopeType); }

    @Override public boolean canView(String scopeType, Long scopeId, Long userId) {
        return missions.findLive(scopeId).map(m -> MeRules.canView(access.levelFor(m, userId))).orElse(false);
    }
}
