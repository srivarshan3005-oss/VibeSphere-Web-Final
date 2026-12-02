package com.vibesphere.api.humanity;

import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Permission rules for Humanity Mind spaces, in one place.
 *   OWNER     - creator: everything, including members, settings and delete.
 *   MODERATOR - hide/unhide entries and comments, decide proposals, contribute.
 *   MEMBER    - contribute, comment, vote.
 *   READER    - any signed-in user in a PUBLIC space may read AND contribute (open spaces); modelled as MEMBER-equivalent
 *               for contribution. SHARED and PRIVATE spaces need explicit membership. NONE answers 404.
 */
@Component
public class HmAccess {
    public enum Level { NONE, MEMBER, MODERATOR, OWNER }

    private final HmRepositories.Members members;

    public HmAccess(HmRepositories.Members members) { this.members = members; }

    public Level levelFor(HmSpace s, Long userId) {
        if (userId == null) return Level.NONE;
        if (s.ownerId.equals(userId)) return Level.OWNER;
        Optional<HmMember> m = members.findBySpaceIdAndUserId(s.id, userId);
        if (m.isPresent()) return "MODERATOR".equals(m.get().getRole()) ? Level.MODERATOR : Level.MEMBER;
        if ("PUBLIC".equals(s.visibility)) return Level.MEMBER;
        return Level.NONE;
    }

    public boolean canView(HmSpace s, Long uid) { return levelFor(s, uid) != Level.NONE; }
    public boolean canContribute(HmSpace s, Long uid) { return levelFor(s, uid) != Level.NONE; }
    public boolean canModerate(HmSpace s, Long uid) { return levelFor(s, uid).ordinal() >= Level.MODERATOR.ordinal(); }
    public boolean isOwner(HmSpace s, Long uid) { return levelFor(s, uid) == Level.OWNER; }
}
