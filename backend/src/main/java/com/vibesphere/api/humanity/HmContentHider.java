package com.vibesphere.api.humanity;

import com.vibesphere.api.safety.ContentHider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/** Lets platform moderators remove reported Humanity Mind entries and comments (they are hidden, not erased). */
@Component
public class HmContentHider implements ContentHider {
    private final HmRepositories.Entries entries;
    private final HmRepositories.Comments comments;

    public HmContentHider(HmRepositories.Entries entries, HmRepositories.Comments comments) { this.entries = entries; this.comments = comments; }

    @Override public boolean supports(String type) { return Set.of("HM_ENTRY", "HM_COMMENT").contains(type); }

    @Override @Transactional
    public void hide(String type, Long id, Long moderatorId) {
        if ("HM_ENTRY".equals(type)) {
            HmEntry e = entries.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported entry no longer exists"));
            e.hidden = true;
            entries.save(e);
        } else {
            HmComment c = comments.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The reported comment no longer exists"));
            c.hidden = true;
            comments.save(c);
        }
    }
}
