package com.vibesphere.api.upload;

import com.vibesphere.api.post.Post;
import com.vibesphere.api.post.PostRepository;
import com.vibesphere.api.safety.BlockService;
import com.vibesphere.api.story.StoryRepository;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.FollowRepository;
import com.vibesphere.api.user.UserRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Who may read an uploaded file.
 *
 * Public to everyone: files used by a PUBLIC post, a user's avatar, or an active story (stories are shown to every
 * signed-in member by the stories API, so their media is treated the same way).
 * Otherwise a signed-in viewer needs to be: the uploader, or the author of a post using it, or a follower of that author
 * (and not blocked). Unreferenced, unknown or expired files are 404 for everyone else.
 */
@Component
public class UploadAccess {
    private final PostRepository posts;
    private final UserRepository users;
    private final StoryRepository stories;
    private final StoredUploadRepository uploads;
    private final FollowRepository follows;
    private final BlockService blocks;

    public UploadAccess(PostRepository posts, UserRepository users, StoryRepository stories, StoredUploadRepository uploads,
                        FollowRepository follows, BlockService blocks) {
        this.posts = posts; this.users = users; this.stories = stories; this.uploads = uploads; this.follows = follows; this.blocks = blocks;
    }

    /** True when anyone, signed in or not, may read the file. */
    public boolean isPublic(String mediaUrl) {
        return posts.existsByMediaUrlAndVisibility(mediaUrl, "PUBLIC")
                || users.existsByAvatarUrl(mediaUrl)
                || stories.existsByMediaUrlAndExpiresAtAfter(mediaUrl, Instant.now());
    }

    public boolean canRead(String fileName, String mediaUrl, AppUser viewer) {
        if (isPublic(mediaUrl)) return true;
        if (viewer == null) return false;
        if (uploads.findById(fileName).map(u -> u.getOwnerId().equals(viewer.getId())).orElse(false)) return true;
        for (Post p : posts.findByMediaUrl(mediaUrl)) {
            Long authorId = p.getUser().getId();
            if (authorId.equals(viewer.getId())) return true;
            if (follows.existsByFollowerIdAndFollowedId(viewer.getId(), authorId) && !blocks.blockedEitherWay(viewer.getId(), authorId)) return true;
        }
        return false;
    }
}
