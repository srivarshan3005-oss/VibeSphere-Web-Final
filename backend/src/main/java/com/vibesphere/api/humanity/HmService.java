package com.vibesphere.api.humanity;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.humanity.HmDtos.*;
import com.vibesphere.api.safety.Report;
import com.vibesphere.api.safety.ReportRepository;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Humanity Mind business logic. Ownership, membership and moderation rules are enforced here on every call.
 * Hidden or missing spaces answer 404; insufficient rights on a visible space answer 403.
 */
@Service
@Transactional
public class HmService {
    static final int MAX_PAGE = 50;

    private final HmRepositories.Spaces spaces;
    private final HmRepositories.Members members;
    private final HmRepositories.Entries entries;
    private final HmRepositories.Comments comments;
    private final HmRepositories.Votes votes;
    private final HmRepositories.Sources sources;
    private final HmAccess access;
    private final UserRepository users;
    private final ReportRepository reports;
    private final AuditService audit;

    public HmService(HmRepositories.Spaces spaces, HmRepositories.Members members, HmRepositories.Entries entries,
                     HmRepositories.Comments comments, HmRepositories.Votes votes, HmRepositories.Sources sources,
                     HmAccess access, UserRepository users, ReportRepository reports, AuditService audit) {
        this.spaces = spaces; this.members = members; this.entries = entries; this.comments = comments;
        this.votes = votes; this.sources = sources; this.access = access; this.users = users; this.reports = reports; this.audit = audit;
    }

    // ---------- guards ----------
    private static ResponseStatusException notFound(String what) { return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found"); }
    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
    private static ResponseStatusException forbidden(String m) { return new ResponseStatusException(HttpStatus.FORBIDDEN, m); }

    HmSpace visible(Long id, Long uid) {
        HmSpace s = spaces.findLive(id).orElseThrow(() -> notFound("Space"));
        if (!access.canView(s, uid)) throw notFound("Space");
        return s;
    }
    HmSpace contributable(Long id, Long uid) {
        HmSpace s = visible(id, uid);
        if (!access.canContribute(s, uid)) throw forbidden("You cannot contribute to this space");
        return s;
    }
    HmSpace owned(Long id, Long uid) {
        HmSpace s = visible(id, uid);
        if (!access.isOwner(s, uid)) throw forbidden("Only the space owner can do this");
        return s;
    }
    HmSpace moderated(Long id, Long uid) {
        HmSpace s = visible(id, uid);
        if (!access.canModerate(s, uid)) throw forbidden("Only moderators can do this");
        return s;
    }
    /** Loads an entry the caller may see. A hidden entry is visible only to its author and moderators; others get 404. */
    private HmEntry entryFor(Long entryId, Long uid) {
        HmEntry e = entries.findById(entryId).orElseThrow(() -> notFound("Entry"));
        HmSpace s = visible(e.spaceId, uid);
        if (e.hidden && !e.authorId.equals(uid) && !access.canModerate(s, uid)) throw notFound("Entry");
        return e;
    }
    private HmSpace spaceOf(HmEntry e) { return spaces.findLive(e.spaceId).orElseThrow(() -> notFound("Space")); }
    private static int page(int size) { return Math.max(1, Math.min(MAX_PAGE, size)); }

    // ---------- spaces ----------
    private SpaceSummary summary(HmSpace s, Long uid) {
        return new SpaceSummary(s.id, s.title, s.description, s.topic, s.visibility, s.ownerId,
                access.levelFor(s, uid).name(), s.createdAt, s.updatedAt);
    }

    @Transactional(readOnly = true)
    public List<SpaceSummary> discover(Long uid, String topic, int page, int size) {
        String t = topic == null ? "" : topic.trim();
        return spaces.findDiscoverable(uid, t, PageRequest.of(Math.max(0, page), page(size))).stream().map(s -> summary(s, uid)).toList();
    }

    public SpaceSummary createSpace(Long uid, SpaceRequest r) {
        HmSpace s = new HmSpace();
        s.ownerId = uid; s.title = r.title().trim(); s.description = HmRules.blankToNull(r.description()); s.topic = HmRules.blankToNull(r.topic());
        if (r.visibility() != null) s.visibility = r.visibility();
        spaces.save(s);
        return summary(s, uid);
    }

    @Transactional(readOnly = true)
    public SpaceDetail spaceDetail(Long uid, Long id) {
        HmSpace s = visible(id, uid);
        return new SpaceDetail(summary(s, uid), members.findBySpaceId(id).stream().map(m -> new MemberDto(m.getUserId(), m.getRole())).toList(),
                entries.countOpenProposals(id));
    }

    public SpaceSummary updateSpace(Long uid, Long id, SpaceRequest r) {
        HmSpace s = owned(id, uid);
        boolean visibilityChange = r.visibility() != null && !r.visibility().equals(s.visibility);
        s.title = r.title().trim(); s.description = HmRules.blankToNull(r.description()); s.topic = HmRules.blankToNull(r.topic());
        if (r.visibility() != null) s.visibility = r.visibility();
        s.updatedAt = Instant.now(); spaces.save(s);
        if (visibilityChange) audit.record(uid, "HM_VISIBILITY_CHANGED", "HM_SPACE", id, s.visibility);
        return summary(s, uid);
    }

    public void deleteSpace(Long uid, Long id) {
        HmSpace s = owned(id, uid);
        s.deletedAt = Instant.now(); spaces.save(s);
        audit.record(uid, "HM_SPACE_DELETED", "HM_SPACE", id, null);
    }

    public MemberDto setMember(Long uid, Long id, String username, String role) {
        HmSpace s = owned(id, uid);
        AppUser target = users.findByUsernameIgnoreCase(username).filter(AppUser::isActive).orElseThrow(() -> notFound("User"));
        if (target.getId().equals(s.ownerId)) throw bad("The owner already has full access");
        HmMember m = members.findBySpaceIdAndUserId(id, target.getId()).orElse(null);
        if (m == null) m = new HmMember(id, target.getId(), role); else m.role = role;
        members.save(m);
        audit.record(uid, "HM_MEMBER_SET", "HM_SPACE", id, target.getId() + ":" + role);
        return new MemberDto(target.getId(), role);
    }

    public void removeMember(Long uid, Long id, Long memberUserId) {
        HmSpace s = visible(id, uid);
        if (!access.isOwner(s, uid) && !uid.equals(memberUserId)) throw forbidden("Only the owner can remove other members");
        members.findBySpaceIdAndUserId(id, memberUserId).ifPresent(members::delete);
        audit.record(uid, "HM_MEMBER_REMOVED", "HM_SPACE", id, String.valueOf(memberUserId));
    }

    // ---------- entries ----------
    private List<EntryDto> toDtos(List<HmEntry> list, Long uid) {
        if (list.isEmpty()) return List.of();
        List<Long> ids = list.stream().map(e -> e.id).toList();
        Map<Long, Tally> tallies = new HashMap<>();
        Map<Long, Integer> mine = new HashMap<>();
        for (HmVote v : votes.findMine(uid, ids)) mine.put(v.entryId, (int) v.value);
        for (Object[] row : votes.tally(ids)) {
            Long eid = ((Number) row[0]).longValue();
            tallies.put(eid, new Tally(((Number) row[1]).intValue(), ((Number) row[2]).intValue(), ((Number) row[3]).intValue(), mine.getOrDefault(eid, 0)));
        }
        return list.stream().map(e -> new EntryDto(e.id, e.spaceId, e.authorId, e.kind, e.title, e.body, e.status, e.hidden, e.aiGenerated,
                e.createdAt, tallies.getOrDefault(e.id, new Tally(0, 0, 0, mine.getOrDefault(e.id, 0))), (int) sources.countByEntryId(e.id))).toList();
    }

    @Transactional(readOnly = true)
    public List<EntryDto> listEntries(Long uid, Long spaceId, String kind, int page, int size) {
        HmSpace s = visible(spaceId, uid);
        return toDtos(entries.findInSpace(spaceId, access.canModerate(s, uid), kind == null ? "" : kind,
                PageRequest.of(Math.max(0, page), page(size))), uid);
    }

    public EntryDto createEntry(Long uid, Long spaceId, EntryRequest r) {
        contributable(spaceId, uid);
        HmEntry e = new HmEntry();
        e.spaceId = spaceId; e.authorId = uid; e.kind = r.kind(); e.title = r.title().trim(); e.body = r.body().trim();
        entries.save(e);
        return toDtos(List.of(e), uid).get(0);
    }

    @Transactional(readOnly = true)
    public EntryDetail entryDetail(Long uid, Long id) {
        HmEntry e = entryFor(id, uid);
        boolean mod = access.canModerate(spaceOf(e), uid);
        return new EntryDetail(toDtos(List.of(e), uid).get(0),
                comments.findForEntry(id, mod).stream().map(HmService::dto).toList(),
                sources.findByEntryIdOrderByCreatedAtAsc(id).stream().map(x -> new SourceDto(x.id, x.label, x.url, x.note, x.addedBy)).toList());
    }

    /** Only the author edits content; moderators moderate (hide) instead of rewriting other people's words. */
    public EntryDto updateEntry(Long uid, Long id, EntryUpdate r) {
        HmEntry e = entryFor(id, uid);
        if (!e.authorId.equals(uid)) throw forbidden("Only the author can edit this entry");
        e.title = r.title().trim(); e.body = r.body().trim(); e.updatedAt = Instant.now();
        entries.save(e);
        return toDtos(List.of(e), uid).get(0);
    }

    public void deleteEntry(Long uid, Long id) {
        HmEntry e = entryFor(id, uid);
        if (!e.authorId.equals(uid) && !access.canModerate(spaceOf(e), uid)) throw forbidden("Only the author or a moderator can delete this entry");
        entries.delete(e);
        if (!e.authorId.equals(uid)) audit.record(uid, "HM_ENTRY_DELETED", "HM_ENTRY", id, null);
    }

    public EntryDto setHidden(Long uid, Long id, boolean hidden) {
        HmEntry e = entries.findById(id).orElseThrow(() -> notFound("Entry"));
        moderated(e.spaceId, uid);
        e.hidden = hidden; e.updatedAt = Instant.now(); entries.save(e);
        audit.record(uid, hidden ? "HM_ENTRY_HIDDEN" : "HM_ENTRY_UNHIDDEN", "HM_ENTRY", id, null);
        return toDtos(List.of(e), uid).get(0);
    }

    public EntryDto decide(Long uid, Long id, String status) {
        HmEntry e = entries.findById(id).orElseThrow(() -> notFound("Entry"));
        moderated(e.spaceId, uid);
        if (!HmRules.isValidStatusFor(e.kind, status)) throw bad("Only proposals can be accepted or rejected");
        e.status = status; e.updatedAt = Instant.now(); entries.save(e);
        audit.record(uid, "HM_PROPOSAL_" + status, "HM_ENTRY", id, null);
        return toDtos(List.of(e), uid).get(0);
    }

    // ---------- comments ----------
    private static CommentDto dto(HmComment c) { return new CommentDto(c.id, c.entryId, c.authorId, c.body, c.hidden, c.createdAt); }

    public CommentDto addComment(Long uid, Long entryId, CommentRequest r) {
        HmEntry e = entryFor(entryId, uid);
        contributable(e.spaceId, uid);
        if (e.hidden) throw bad("This entry is hidden");
        HmComment c = new HmComment();
        c.entryId = entryId; c.authorId = uid; c.body = r.body().trim();
        comments.save(c);
        return dto(c);
    }

    public CommentDto setCommentHidden(Long uid, Long commentId, boolean hidden) {
        HmComment c = comments.findById(commentId).orElseThrow(() -> notFound("Comment"));
        HmEntry e = entries.findById(c.entryId).orElseThrow(() -> notFound("Entry"));
        moderated(e.spaceId, uid);
        c.hidden = hidden; comments.save(c);
        audit.record(uid, hidden ? "HM_COMMENT_HIDDEN" : "HM_COMMENT_UNHIDDEN", "HM_COMMENT", commentId, null);
        return dto(c);
    }

    public void deleteComment(Long uid, Long commentId) {
        HmComment c = comments.findById(commentId).orElseThrow(() -> notFound("Comment"));
        HmEntry e = entries.findById(c.entryId).orElseThrow(() -> notFound("Entry"));
        HmSpace s = visible(e.spaceId, uid);
        if (!c.authorId.equals(uid) && !access.canModerate(s, uid)) throw forbidden("Only the author or a moderator can delete this comment");
        comments.delete(c);
    }

    // ---------- voting ----------
    public Tally vote(Long uid, Long entryId, int value) {
        HmEntry e = entryFor(entryId, uid);
        contributable(e.spaceId, uid);
        if (e.hidden) throw bad("This entry is hidden");
        if (!HmRules.isVotable(e.kind)) throw bad("Only ideas and proposals can be voted on");
        if (e.authorId.equals(uid)) throw bad("You cannot vote on your own entry");
        HmVote.Key key = new HmVote.Key(entryId, uid);
        int current = votes.findById(key).map(v -> (int) v.getValue()).orElse(0);
        int next = HmRules.nextVote(current, value);
        if (next == 0) { if (current != 0) votes.deleteById(key); }
        else votes.save(new HmVote(entryId, uid, (short) next));
        return toDtos(List.of(e), uid).get(0).votes();
    }

    // ---------- sources (human-entered references only) ----------
    public SourceDto addSource(Long uid, Long entryId, SourceRequest r) {
        HmEntry e = entryFor(entryId, uid);
        HmSpace s = contributable(e.spaceId, uid);
        if (!e.authorId.equals(uid) && !access.canModerate(s, uid)) throw forbidden("Only the author or a moderator can add sources");
        if (!HmRules.isValidSourceUrl(r.url())) throw bad("A source link must be an https URL");
        HmSource x = new HmSource();
        x.entryId = entryId; x.addedBy = uid; x.label = r.label().trim(); x.url = HmRules.blankToNull(r.url()); x.note = HmRules.blankToNull(r.note());
        sources.save(x);
        return new SourceDto(x.id, x.label, x.url, x.note, x.addedBy);
    }

    public void deleteSource(Long uid, Long sourceId) {
        HmSource x = sources.findById(sourceId).orElseThrow(() -> notFound("Source"));
        HmEntry e = entryFor(x.entryId, uid);
        if (!x.addedBy.equals(uid) && !access.canModerate(spaceOf(e), uid)) throw forbidden("Only the person who added it or a moderator can remove a source");
        sources.delete(x);
    }

    // ---------- reporting (shared moderation queue) ----------
    /** Anyone who can see the item can report it. Reports land in the platform-wide `reports` table for moderators. */
    public Map<String, Object> reportEntry(Long uid, Long entryId, ReportRequest r) { return report(uid, "HM_ENTRY", entryId, entryFor(entryId, uid).authorId, r); }

    public Map<String, Object> reportComment(Long uid, Long commentId, ReportRequest r) {
        HmComment c = comments.findById(commentId).orElseThrow(() -> notFound("Comment"));
        entryFor(c.entryId, uid);
        if (c.hidden) throw notFound("Comment");
        return report(uid, "HM_COMMENT", commentId, c.authorId, r);
    }

    private Map<String, Object> report(Long uid, String type, Long targetId, Long authorId, ReportRequest r) {
        if (authorId.equals(uid)) throw bad("You cannot report your own content");
        if (reports.existsByReporter_IdAndTargetTypeAndTargetIdAndStatus(uid, type, targetId, "OPEN"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already reported this and it is still being reviewed");
        AppUser me = users.findById(uid).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Report saved = reports.save(new Report(me, type, targetId, r.reason().trim(), HmRules.blankToNull(r.details())));
        return Map.of("id", saved.getId(), "status", saved.getStatus());
    }

    // ---------- discovery, summary, dashboard ----------
    @Transactional(readOnly = true)
    public GeneratedSummary summary(Long uid, Long spaceId) {
        visible(spaceId, uid);
        List<HmEntry> list = entries.findInSpace(spaceId, false, "", PageRequest.of(0, 500));
        Map<Long, Integer> scores = new HashMap<>();
        if (!list.isEmpty()) for (Object[] row : votes.tally(list.stream().map(e -> e.id).toList())) scores.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        return HmRules.summarize(list.stream().map(e -> new HmRules.Scored(e.kind, e.title, e.status, scores.getOrDefault(e.id, 0))).toList());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> search(Long uid, String q, int size) {
        String term = HmRules.escapeLike(q.trim());
        if (term.isEmpty()) return Map.of("spaces", List.of(), "entries", List.of());
        int s = page(size);
        List<SpaceSummary> sp = spaces.searchSpaces(uid, term, PageRequest.of(0, s)).stream().map(x -> summary(x, uid)).toList();
        return Map.of("spaces", sp, "entries", toDtos(entries.searchVisible(uid, term, PageRequest.of(0, s)), uid));
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long uid) {
        List<HmSpace> mine = spaces.findDiscoverable(uid, "", PageRequest.of(0, 200)).stream()
                .filter(s -> s.ownerId.equals(uid) || members.findBySpaceIdAndUserId(s.id, uid).isPresent()).toList();
        long open = mine.stream().mapToLong(s -> entries.countOpenProposals(s.id)).sum();
        return new Dashboard(mine.size(), entries.countByAuthorId(uid), open);
    }
}
