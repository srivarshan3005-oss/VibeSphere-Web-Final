package com.vibesphere.api.life;

import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Permission rules for Life Branch journeys, in one place.
 *   OWNER - creator: full control incl. delete, visibility and members.
 *   EDIT  - EDITOR member: change content.
 *   VIEW  - VIEWER member, or any signed-in user for a PUBLIC journey.
 *   NONE  - everyone else. Callers answer 404 so private journeys are not revealed.
 */
@Component
public class LifeAccess {
    public enum Level { NONE, VIEW, EDIT, OWNER }

    private final LifeRepositories.Members members;

    public LifeAccess(LifeRepositories.Members members) { this.members = members; }

    public Level levelFor(LifeJourney j, Long userId) {
        if (userId == null) return Level.NONE;
        if (j.ownerId.equals(userId)) return Level.OWNER;
        Optional<LifeMember> m = members.findByJourneyIdAndUserId(j.id, userId);
        if (m.isPresent()) return "EDITOR".equals(m.get().getRole()) ? Level.EDIT : Level.VIEW;
        if ("PUBLIC".equals(j.visibility)) return Level.VIEW;
        return Level.NONE;
    }

    public boolean canView(LifeJourney j, Long userId) { return levelFor(j, userId).ordinal() >= Level.VIEW.ordinal(); }
    public boolean canEdit(LifeJourney j, Long userId) { return levelFor(j, userId).ordinal() >= Level.EDIT.ordinal(); }
    public boolean isOwner(LifeJourney j, Long userId) { return levelFor(j, userId) == Level.OWNER; }
}
