package com.vibesphere.api.safety;

import com.vibesphere.api.user.AppUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Set;

/** A block hides both people from each other in both directions (feed, comments, stories, search, profiles, follows). */
@Service
public class BlockService {
    private final BlockRepository blocks;

    public BlockService(BlockRepository blocks) { this.blocks = blocks; }

    /** Ids the viewer must not see, and who must not see the viewer. */
    public Set<Long> hiddenFor(Long userId) {
        Set<Long> out = new HashSet<>(blocks.findBlockedIdsByBlocker(userId));
        out.addAll(blocks.findBlockerIdsByBlocked(userId));
        return out;
    }

    public boolean blockedEitherWay(Long a, Long b) { return !a.equals(b) && blocks.existsBetween(a, b); }

    /** Answers 404 (never 403) so a block is not revealed to the blocked person. */
    public void requireNotBlocked(AppUser viewer, Long otherUserId, String notFoundMessage) {
        if (viewer != null && blockedEitherWay(viewer.getId(), otherUserId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, notFoundMessage);
    }
}
