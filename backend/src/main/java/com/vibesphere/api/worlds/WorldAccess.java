package com.vibesphere.api.worlds;

import com.vibesphere.api.user.AppUser;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Permission rules for possibility worlds, in one place.
 *
 *   OWNER   - the creator: full control, including delete and sharing settings.
 *   EDITOR  - a member who can change the world, scenarios, items and evidence.
 *   VIEWER  - a member who can read.
 *   PUBLIC  - any signed-in user can read a PUBLIC world.
 *   Others  - nothing. Callers answer 404 (not 403) so private worlds are not revealed.
 */
@Component
public class WorldAccess {

    public enum Level { NONE, VIEW, EDIT, OWNER }

    private final WorldMemberRepository members;

    public WorldAccess(WorldMemberRepository members) {
        this.members = members;
    }

    public Level levelFor(World world, AppUser viewer) {
        if (viewer != null && world.getOwner().getId().equals(viewer.getId())) return Level.OWNER;
        if (viewer != null) {
            Optional<WorldMember> m = members.findByWorldIdAndUserId(world.getId(), viewer.getId());
            if (m.isPresent()) return "EDITOR".equals(m.get().getRole()) ? Level.EDIT : Level.VIEW;
        }
        if ("PUBLIC".equals(world.getVisibility()) && viewer != null) return Level.VIEW;
        return Level.NONE;
    }

    public boolean canView(World world, AppUser viewer) {
        return levelFor(world, viewer).ordinal() >= Level.VIEW.ordinal();
    }

    public boolean canEdit(World world, AppUser viewer) {
        return levelFor(world, viewer).ordinal() >= Level.EDIT.ordinal();
    }

    public boolean isOwner(World world, AppUser viewer) {
        return levelFor(world, viewer) == Level.OWNER;
    }
}
