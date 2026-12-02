package com.vibesphere.api.humanity;

import com.vibesphere.api.humanity.HmDtos.*;
import com.vibesphere.api.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/** Humanity Mind API under /api/hm. Thin: identity here, rules in {@link HmService}. */
@RestController
@RequestMapping("/hm")
public class HmController {
    private final HmService svc;
    private final UserRepository users;

    public HmController(HmService svc, UserRepository users) { this.svc = svc; this.users = users; }

    private Long me(Authentication a) {
        if (a == null || !a.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }

    @GetMapping("/spaces")
    public List<SpaceSummary> spaces(Authentication a, @RequestParam(defaultValue = "") String topic, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return svc.discover(me(a), topic, page, size);
    }
    @PostMapping("/spaces") @ResponseStatus(HttpStatus.CREATED)
    public SpaceSummary createSpace(Authentication a, @Valid @RequestBody SpaceRequest r) { return svc.createSpace(me(a), r); }
    @GetMapping("/spaces/{id}")
    public SpaceDetail space(Authentication a, @PathVariable Long id) { return svc.spaceDetail(me(a), id); }
    @PutMapping("/spaces/{id}")
    public SpaceSummary updateSpace(Authentication a, @PathVariable Long id, @Valid @RequestBody SpaceRequest r) { return svc.updateSpace(me(a), id, r); }
    @DeleteMapping("/spaces/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSpace(Authentication a, @PathVariable Long id) { svc.deleteSpace(me(a), id); }

    @PutMapping("/spaces/{id}/members/{username}")
    public MemberDto setMember(Authentication a, @PathVariable Long id, @PathVariable String username, @Valid @RequestBody MemberRequest r) { return svc.setMember(me(a), id, username, r.role()); }
    @DeleteMapping("/spaces/{id}/members/{userId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(Authentication a, @PathVariable Long id, @PathVariable Long userId) { svc.removeMember(me(a), id, userId); }

    @GetMapping("/spaces/{id}/entries")
    public List<EntryDto> entries(Authentication a, @PathVariable Long id, @RequestParam(defaultValue = "") String kind, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return svc.listEntries(me(a), id, kind, page, size);
    }
    @PostMapping("/spaces/{id}/entries") @ResponseStatus(HttpStatus.CREATED)
    public EntryDto createEntry(Authentication a, @PathVariable Long id, @Valid @RequestBody EntryRequest r) { return svc.createEntry(me(a), id, r); }
    @GetMapping("/entries/{id}")
    public EntryDetail entry(Authentication a, @PathVariable Long id) { return svc.entryDetail(me(a), id); }
    @PutMapping("/entries/{id}")
    public EntryDto updateEntry(Authentication a, @PathVariable Long id, @Valid @RequestBody EntryUpdate r) { return svc.updateEntry(me(a), id, r); }
    @DeleteMapping("/entries/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEntry(Authentication a, @PathVariable Long id) { svc.deleteEntry(me(a), id); }
    @PostMapping("/entries/{id}/hide")
    public EntryDto hide(Authentication a, @PathVariable Long id) { return svc.setHidden(me(a), id, true); }
    @PostMapping("/entries/{id}/unhide")
    public EntryDto unhide(Authentication a, @PathVariable Long id) { return svc.setHidden(me(a), id, false); }
    @PutMapping("/entries/{id}/decision")
    public EntryDto decide(Authentication a, @PathVariable Long id, @Valid @RequestBody DecisionRequest r) { return svc.decide(me(a), id, r.status()); }

    @PostMapping("/entries/{id}/comments") @ResponseStatus(HttpStatus.CREATED)
    public CommentDto addComment(Authentication a, @PathVariable Long id, @Valid @RequestBody CommentRequest r) { return svc.addComment(me(a), id, r); }
    @PostMapping("/comments/{id}/hide")
    public CommentDto hideComment(Authentication a, @PathVariable Long id) { return svc.setCommentHidden(me(a), id, true); }
    @PostMapping("/comments/{id}/unhide")
    public CommentDto unhideComment(Authentication a, @PathVariable Long id) { return svc.setCommentHidden(me(a), id, false); }
    @DeleteMapping("/comments/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(Authentication a, @PathVariable Long id) { svc.deleteComment(me(a), id); }

    @PutMapping("/entries/{id}/vote")
    public Tally vote(Authentication a, @PathVariable Long id, @Valid @RequestBody VoteRequest r) { return svc.vote(me(a), id, r.value()); }

    @PostMapping("/entries/{id}/sources") @ResponseStatus(HttpStatus.CREATED)
    public SourceDto addSource(Authentication a, @PathVariable Long id, @Valid @RequestBody SourceRequest r) { return svc.addSource(me(a), id, r); }
    @DeleteMapping("/sources/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSource(Authentication a, @PathVariable Long id) { svc.deleteSource(me(a), id); }

    @PostMapping("/entries/{id}/report") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reportEntry(Authentication a, @PathVariable Long id, @Valid @RequestBody ReportRequest r) { return svc.reportEntry(me(a), id, r); }
    @PostMapping("/comments/{id}/report") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reportComment(Authentication a, @PathVariable Long id, @Valid @RequestBody ReportRequest r) { return svc.reportComment(me(a), id, r); }

    @GetMapping("/spaces/{id}/summary")
    public GeneratedSummary summary(Authentication a, @PathVariable Long id) { return svc.summary(me(a), id); }
    @GetMapping("/search")
    public Map<String, Object> search(Authentication a, @RequestParam String q, @RequestParam(defaultValue = "20") int size) { return svc.search(me(a), q, size); }
    @GetMapping("/dashboard")
    public Dashboard dashboard(Authentication a) { return svc.dashboard(me(a)); }
}
