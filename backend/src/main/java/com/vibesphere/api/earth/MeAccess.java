package com.vibesphere.api.earth;

import com.vibesphere.api.security.Role;
import com.vibesphere.api.user.UserRepository;
import org.springframework.stereotype.Component;

/** Looks up the caller's relationship to a mission; the rules themselves live in {@link MeRules}. */
@Component
public class MeAccess {
    private final MeRepositories.Members members;
    private final UserRepository users;

    public MeAccess(MeRepositories.Members members, UserRepository users) { this.members = members; this.users = users; }

    public MeRules.Level levelFor(MeMission m, Long userId) {
        if (userId == null) return MeRules.Level.NONE;
        String role = members.findByMissionIdAndUserId(m.id, userId).map(MeMember::getRole).orElse(null);
        return MeRules.levelFor(m.ownerId, userId, role, m.visibility);
    }

    public boolean isPlatformModerator(Long userId) {
        return userId != null && users.findById(userId).map(u -> u.getRole().atLeast(Role.MODERATOR)).orElse(false);
    }
}
