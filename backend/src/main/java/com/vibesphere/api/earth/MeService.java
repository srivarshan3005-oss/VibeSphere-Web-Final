package com.vibesphere.api.earth;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.earth.MeDtos.*;
import com.vibesphere.api.notify.NotificationService;
import com.vibesphere.api.safety.Report;
import com.vibesphere.api.safety.ReportRepository;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Mission Earth business logic. Every rule is enforced here on every call, never only in the UI.
 * A mission the caller may not see answers 404; insufficient rights on a visible mission answer 403.
 * Impact figures keep three separate states (reported, estimated, verified) and are never merged.
 */
@Service
@Transactional
public class MeService {
    static final int MAX_PAGE = 50;
    static final String INTEGRITY_NOTE = "Figures marked Reported are claims by participants and are not independently verified. "
            + "Estimates are not measurements. Only figures marked Verified were checked by a mission reviewer who did not report them.";

    private final MeRepositories.Missions missions;
    private final MeRepositories.Members members;
    private final MeRepositories.Milestones milestones;
    private final MeRepositories.Updates updates;
    private final MeRepositories.Evidence evidence;
    private final MeRepositories.Impacts impacts;
    private final MeRepositories.ImpactEvidenceLinks links;
    private final MeRepositories.Reviews reviews;
    private final MeAccess access;
    private final UserRepository users;
    private final ReportRepository reports;
    private final AuditService audit;
    private final NotificationService notifications;

    public MeService(MeRepositories.Missions missions, MeRepositories.Members members, MeRepositories.Milestones milestones,
                     MeRepositories.Updates updates, MeRepositories.Evidence evidence, MeRepositories.Impacts impacts,
                     MeRepositories.ImpactEvidenceLinks links, MeRepositories.Reviews reviews, MeAccess access,
                     UserRepository users, ReportRepository reports, AuditService audit, NotificationService notifications) {
        this.missions = missions; this.members = members; this.milestones = milestones; this.updates = updates;
        this.evidence = evidence; this.impacts = impacts; this.links = links; this.reviews = reviews;
        this.access = access; this.users = users; this.reports = reports; this.audit = audit; this.notifications = notifications;
    }

    // ---------- guards ----------
    private static ResponseStatusException notFound(String what) { return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found"); }
    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
    private static ResponseStatusException forbidden(String m) { return new ResponseStatusException(HttpStatus.FORBIDDEN, m); }
    private static ResponseStatusException conflict(String m) { return new ResponseStatusException(HttpStatus.CONFLICT, m); }
    private static int size(int s) { return Math.max(1, Math.min(MAX_PAGE, s)); }

    MeMission visible(Long id, Long uid) {
        MeMission m = missions.findLive(id).orElseThrow(() -> notFound("Mission"));
        if (!MeRules.canView(access.levelFor(m, uid))) throw notFound("Mission");
        return m;
    }
    private MeMission contributable(Long id, Long uid) {
        MeMission m = visible(id, uid);
        if (!MeRules.canContribute(access.levelFor(m, uid))) throw forbidden("Join this mission to contribute");
        return m;
    }
    private MeMission managed(Long id, Long uid) {
        MeMission m = visible(id, uid);
        if (!MeRules.canManage(access.levelFor(m, uid))) throw forbidden("Only the owner or a coordinator can do this");
        return m;
    }
    private MeMission owned(Long id, Long uid) {
        MeMission m = visible(id, uid);
        if (!MeRules.canDelete(access.levelFor(m, uid))) throw forbidden("Only the mission owner can do this");
        return m;
    }
    private String username(Long userId) { return users.findById(userId).map(AppUser::getUsername).orElse("unknown"); }

    // ---------- missions ----------
    private MissionSummary summary(MeMission m, Long uid) {
        return new MissionSummary(m.id, m.title, m.summary, m.kind, m.topic, m.regionText, m.status, m.visibility, m.ownerId,
                username(m.ownerId), m.createdAt, m.updatedAt, access.levelFor(m, uid).name(), m.version);
    }

    @Transactional(readOnly = true)
    public List<MissionSummary> discover(Long uid, String topic, String q, int page, int size) {
        String t = topic == null ? "" : topic.trim();
        String term = q == null || q.isBlank() ? "" : MeRules.escapeLike(q.trim());
        return missions.findDiscoverable(uid, t, term, PageRequest.of(Math.max(0, page), size(size))).stream().map(m -> summary(m, uid)).toList();
    }

    public MissionSummary createMission(Long uid, MissionRequest r) {
        MeMission m = new MeMission();
        m.ownerId = uid;
        apply(m, r);
        m = missions.save(m);
        audit.record(uid, "ME_MISSION_CREATED", "ME_MISSION", m.id, m.visibility);
        return summary(m, uid);
    }

    private void apply(MeMission m, MissionRequest r) {
        m.title = r.title().trim();
        m.summary = MeRules.blankToNull(r.summary());
        if (r.kind() != null) m.kind = r.kind();
        m.topic = MeRules.blankToNull(r.topic());
        m.regionText = MeRules.blankToNull(r.regionText());
        if (r.visibility() != null) {
            if (!MeRules.isValidVisibility(r.visibility())) throw bad("Unknown visibility");
            m.visibility = r.visibility();
        }
        m.updatedAt = Instant.now();
    }

    public MissionSummary updateMission(Long uid, Long id, MissionRequest r) {
        MeMission m = managed(id, uid);
        if (r.version() != null && !r.version().equals(m.version)) throw conflict("This mission was changed by someone else. Reload and try again.");
        if (r.visibility() != null && !r.visibility().equals(m.visibility) && !MeRules.canDelete(access.levelFor(m, uid)))
            throw forbidden("Only the owner can change visibility");
        apply(m, r);
        m = missions.save(m);
        audit.record(uid, "ME_MISSION_UPDATED", "ME_MISSION", m.id, m.visibility);
        return summary(m, uid);
    }

    public MissionSummary changeStatus(Long uid, Long id, String status) {
        MeMission m = managed(id, uid);
        if (!MeRules.MISSION_STATUSES.contains(status)) throw bad("Unknown status");
        if (!MeRules.canTransition(m.status, status)) throw conflict("A mission cannot change from " + m.status + " to " + status);
        String from = m.status;
        m.status = status;
        m.updatedAt = Instant.now();
        missions.save(m);
        audit.record(uid, "ME_MISSION_STATUS", "ME_MISSION", m.id, from + "->" + status);
        return summary(m, uid);
    }

    public void deleteMission(Long uid, Long id) {
        MeMission m = owned(id, uid);
        m.deletedAt = Instant.now();
        missions.save(m);
        audit.record(uid, "ME_MISSION_DELETED", "ME_MISSION", m.id, null);
    }

    @Transactional(readOnly = true)
    public MissionDetail detail(Long uid, Long id) {
        MeMission m = visible(id, uid);
        List<MilestoneDto> ms = milestoneDtos(m);
        int done = (int) ms.stream().filter(x -> "DONE".equals(x.status())).count();
        MeRules.Progress p = MeRules.progress(done, ms.size());
        return new MissionDetail(summary(m, uid), memberDtos(m), ms, new ProgressDto(p.done(), p.total(), p.hasData(), p.percent()),
                totals(m.id), INTEGRITY_NOTE);
    }

    private List<TotalLine> totals(Long missionId) {
        List<MeImpact> all = impacts.findByMissionIdOrderByCreatedAtDesc(missionId);
        Map<String, BigDecimal> sums = MeRules.totals(all.stream().map(i -> new MeRules.Figure(i.category, i.unit, i.status, i.value)).toList());
        List<TotalLine> out = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : sums.entrySet()) {
            String[] k = e.getKey().split(" \\| ");
            out.add(new TotalLine(k[0], k[1], k[2], MeRules.statusLabel(k[2]), e.getValue()));
        }
        return out;
    }

    // ---------- membership ----------
    private List<MemberDto> memberDtos(MeMission m) {
        List<MemberDto> out = new ArrayList<>();
        users.findById(m.ownerId).ifPresent(u -> out.add(new MemberDto(u.getId(), u.getUsername(), u.getDisplayName(), "OWNER")));
        for (MeMember mm : members.findByMissionId(m.id))
            users.findById(mm.getUserId()).ifPresent(u -> out.add(new MemberDto(u.getId(), u.getUsername(), u.getDisplayName(), mm.getRole())));
        return out;
    }

    @Transactional(readOnly = true)
    public List<MemberDto> listMembers(Long uid, Long id) { return memberDtos(visible(id, uid)); }

    /** Any signed-in user may join a PUBLIC mission as a MEMBER. SHARED and PRIVATE missions need an invitation by the owner. */
    public MemberDto join(Long uid, Long id) {
        MeMission m = visible(id, uid);
        if (!"PUBLIC".equals(m.visibility) && access.levelFor(m, uid) == MeRules.Level.NONE) throw notFound("Mission");
        if (access.levelFor(m, uid) != MeRules.Level.READER) throw conflict("You are already part of this mission");
        members.save(new MeMember(m.id, uid, "MEMBER"));
        audit.record(uid, "ME_JOINED", "ME_MISSION", m.id, null);
        notifications.notify(m.ownerId, uid, "ME_JOINED", "ME_MISSION", m.id, null, null);
        AppUser u = users.findById(uid).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return new MemberDto(u.getId(), u.getUsername(), u.getDisplayName(), "MEMBER");
    }

    public void leave(Long uid, Long id) {
        MeMission m = visible(id, uid);
        if (m.ownerId.equals(uid)) throw bad("The owner cannot leave. Delete the mission or hand it over first.");
        members.deleteByMissionIdAndUserId(m.id, uid);
        audit.record(uid, "ME_LEFT", "ME_MISSION", m.id, null);
    }

    public MemberDto setMember(Long uid, Long id, String username, String role) {
        MeMission m = visible(id, uid);
        if (!MeRules.canManageMembers(access.levelFor(m, uid))) throw forbidden("Only the mission owner can manage members");
        if (!MeRules.isValidMemberRole(role)) throw bad("Unknown role");
        AppUser target = users.findByUsernameIgnoreCase(username).orElseThrow(() -> notFound("User"));
        if (target.getId().equals(m.ownerId)) throw bad("The owner already has full rights");
        MeMember mm = members.findByMissionIdAndUserId(m.id, target.getId()).orElse(null);
        boolean isNew = mm == null;
        if (isNew) mm = new MeMember(m.id, target.getId(), role); else mm.role = role;
        members.save(mm);
        if (isNew) notifications.notify(target.getId(), uid, "ME_MEMBER_ADDED", "ME_MISSION", m.id, null, null);
        audit.record(uid, "ME_MEMBER_SET", "ME_MISSION", m.id, target.getId() + ":" + role);
        return new MemberDto(target.getId(), target.getUsername(), target.getDisplayName(), role);
    }

    public void removeMember(Long uid, Long id, Long userId) {
        MeMission m = visible(id, uid);
        boolean self = uid.equals(userId);
        if (!self && !MeRules.canManageMembers(access.levelFor(m, uid))) throw forbidden("Only the mission owner can remove members");
        if (m.ownerId.equals(userId)) throw bad("The owner cannot be removed");
        members.deleteByMissionIdAndUserId(m.id, userId);
        audit.record(uid, "ME_MEMBER_REMOVED", "ME_MISSION", m.id, String.valueOf(userId));
    }

    // ---------- milestones ----------
    private List<MilestoneDto> milestoneDtos(MeMission m) {
        LocalDate today = LocalDate.now();
        return milestones.findByMissionIdOrderByDueDateAscIdAsc(m.id).stream()
                .map(x -> new MilestoneDto(x.id, x.title, x.dueDate, x.status, x.completedAt, MeRules.isOverdue(x.dueDate, x.status, today))).toList();
    }

    public MilestoneDto addMilestone(Long uid, Long id, MilestoneRequest r) {
        MeMission m = managed(id, uid);
        MeMilestone x = new MeMilestone();
        x.missionId = m.id; x.createdBy = uid; x.title = r.title().trim(); x.dueDate = r.dueDate();
        x = milestones.save(x);
        return new MilestoneDto(x.id, x.title, x.dueDate, x.status, x.completedAt, MeRules.isOverdue(x.dueDate, x.status, LocalDate.now()));
    }

    private MeMilestone milestoneOf(MeMission m, Long milestoneId) {
        MeMilestone x = milestones.findById(milestoneId).orElseThrow(() -> notFound("Milestone"));
        if (!x.missionId.equals(m.id)) throw notFound("Milestone");
        return x;
    }

    public MilestoneDto setMilestoneDone(Long uid, Long id, Long milestoneId, boolean done) {
        MeMission m = managed(id, uid);
        MeMilestone x = milestoneOf(m, milestoneId);
        x.status = done ? "DONE" : "PENDING";
        x.completedAt = done ? Instant.now() : null;
        milestones.save(x);
        audit.record(uid, done ? "ME_MILESTONE_DONE" : "ME_MILESTONE_REOPENED", "ME_MISSION", m.id, String.valueOf(x.id));
        return new MilestoneDto(x.id, x.title, x.dueDate, x.status, x.completedAt, MeRules.isOverdue(x.dueDate, x.status, LocalDate.now()));
    }

    public void deleteMilestone(Long uid, Long id, Long milestoneId) {
        MeMission m = managed(id, uid);
        milestones.delete(milestoneOf(m, milestoneId));
    }

    // ---------- updates / discussion ----------
    private UpdateDto dto(MeUpdate u) { return new UpdateDto(u.id, u.authorId, username(u.authorId), u.parentId, u.body, u.hidden, u.createdAt); }

    @Transactional(readOnly = true)
    public List<UpdateDto> listUpdates(Long uid, Long id, int page, int size) {
        MeMission m = visible(id, uid);
        boolean includeHidden = MeRules.canManage(access.levelFor(m, uid));
        return updates.findForMission(m.id, includeHidden, PageRequest.of(Math.max(0, page), size(size))).stream().map(this::dto).toList();
    }

    public UpdateDto postUpdate(Long uid, Long id, UpdateRequest r) {
        MeMission m = visible(id, uid);
        if (!MeRules.canDiscuss(access.levelFor(m, uid))) throw forbidden("You cannot post here");
        MeUpdate u = new MeUpdate();
        u.missionId = m.id; u.authorId = uid; u.body = r.body().trim();
        if (r.parentId() != null) {
            MeUpdate parent = updates.findById(r.parentId()).orElseThrow(() -> bad("The post you reply to does not exist"));
            if (!parent.missionId.equals(m.id) || parent.hidden) throw bad("The post you reply to does not exist");
            u.parentId = parent.id;
        }
        MeUpdate saved = updates.save(u);
        if (saved.parentId != null) {
            Long parentAuthor = updates.findById(saved.parentId).map(p -> p.authorId).orElse(null);
            notifications.notify(parentAuthor, uid, "ME_UPDATE_REPLY", "ME_MISSION", m.id, "ME_UPDATE", saved.id);
        }
        return dto(saved);
    }

    public UpdateDto setUpdateHidden(Long uid, Long id, Long updateId, boolean hidden) {
        MeMission m = managed(id, uid);
        MeUpdate u = updates.findById(updateId).orElseThrow(() -> notFound("Update"));
        if (!u.missionId.equals(m.id)) throw notFound("Update");
        u.hidden = hidden;
        updates.save(u);
        audit.record(uid, hidden ? "ME_UPDATE_HIDDEN" : "ME_UPDATE_UNHIDDEN", "ME_UPDATE", u.id, null);
        if (hidden) notifications.notify(u.authorId, uid, "ME_CONTENT_REMOVED", "ME_MISSION", m.id, "ME_UPDATE", u.id);
        return dto(u);
    }

    // ---------- evidence ----------
    private EvidenceDto dto(MeEvidence e) {
        return new EvidenceDto(e.id, e.label, e.url, e.note, e.collectedOn, e.submittedBy, username(e.submittedBy), e.createdAt);
    }

    @Transactional(readOnly = true)
    public List<EvidenceDto> listEvidence(Long uid, Long id) {
        return evidence.findByMissionIdOrderByCreatedAtDesc(visible(id, uid).id).stream().map(this::dto).toList();
    }

    public EvidenceDto addEvidence(Long uid, Long id, EvidenceRequest r) {
        MeMission m = contributable(id, uid);
        String url = MeRules.blankToNull(r.url());
        String note = MeRules.blankToNull(r.note());
        if (!MeRules.isValidEvidenceUrl(url)) throw bad("Evidence links must start with https://");
        if (url == null && note == null) throw bad("Give a link or a note");
        MeEvidence e = new MeEvidence();
        e.missionId = m.id; e.submittedBy = uid; e.label = r.label().trim(); e.url = url; e.note = note; e.collectedOn = r.collectedOn();
        return dto(evidence.save(e));
    }

    /** Removing evidence can invalidate a verification: a verified figure left with no evidence goes back to Reported. */
    public void removeEvidence(Long uid, Long id, Long evidenceId) {
        MeMission m = visible(id, uid);
        MeEvidence e = evidence.findById(evidenceId).orElseThrow(() -> notFound("Evidence"));
        if (!e.missionId.equals(m.id)) throw notFound("Evidence");
        if (!e.submittedBy.equals(uid) && !MeRules.canManage(access.levelFor(m, uid))) throw forbidden("Only the person who added it, or a coordinator, can remove evidence");
        List<Long> affected = links.findByEvidenceId(e.id).stream().map(l -> l.impactId).toList();
        links.deleteByEvidenceId(e.id);
        evidence.delete(e);
        for (Long impactId : affected) {
            impacts.findById(impactId).ifPresent(i -> revertIfUnsupported(i, uid, "evidence removed"));
        }
        audit.record(uid, "ME_EVIDENCE_REMOVED", "ME_MISSION", m.id, String.valueOf(evidenceId));
    }

    private void revertIfUnsupported(MeImpact i, Long actorId, String why) {
        String next = MeRules.statusAfterEvidenceRemoval(i.status, (int) links.countByImpactId(i.id));
        if (!next.equals(i.status)) revert(i, actorId, why);
    }

    private void revert(MeImpact i, Long actorId, String why) {
        i.status = "REPORTED"; i.verifiedBy = null; i.verifiedAt = null; i.updatedAt = Instant.now();
        impacts.save(i);
        reviews.save(new MeImpactReview(i.id, actorId, "REVERTED", "Verification removed: " + why));
    }

    // ---------- impact ----------
    private ImpactDto dto(MeImpact i) {
        List<Long> ev = links.findByImpactId(i.id).stream().map(l -> l.evidenceId).sorted().toList();
        return new ImpactDto(i.id, i.category, i.value, i.unit, i.method, i.source, i.measuredOn, i.status, MeRules.statusLabel(i.status),
                i.explanation, i.reportedBy, username(i.reportedBy), i.verifiedBy, i.verifiedAt, ev, i.createdAt);
    }

    @Transactional(readOnly = true)
    public List<ImpactDto> listImpacts(Long uid, Long id) {
        return impacts.findByMissionIdOrderByCreatedAtDesc(visible(id, uid).id).stream().map(this::dto).toList();
    }

    private void checkEvidenceIds(MeMission m, List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        Set<Long> unique = new HashSet<>(ids);
        if (evidence.findByIdInAndMissionId(unique, m.id).size() != unique.size()) throw bad("Evidence must belong to this mission");
    }

    private void replaceLinks(MeImpact i, List<Long> ids) {
        for (MeImpactEvidence l : links.findByImpactId(i.id)) links.delete(l);
        if (ids != null) for (Long evId : new LinkedHashSet<>(ids)) links.save(new MeImpactEvidence(i.id, evId));
    }

    public ImpactDto reportImpact(Long uid, Long id, ImpactRequest r) {
        MeMission m = contributable(id, uid);
        List<String> errs = MeRules.validateImpactReport(r.category(), r.value(), r.unit(), r.explanation(), r.estimated(), r.method());
        if (!errs.isEmpty()) throw bad(String.join("; ", errs));
        if (r.source() != null && !r.source().isBlank() && r.source().length() > 500) throw bad("source is too long");
        checkEvidenceIds(m, r.evidenceIds());
        MeImpact i = new MeImpact();
        i.missionId = m.id; i.reportedBy = uid; i.category = r.category().trim(); i.value = r.value(); i.unit = r.unit().trim();
        i.method = MeRules.blankToNull(r.method()); i.source = MeRules.blankToNull(r.source()); i.measuredOn = r.measuredOn();
        i.explanation = r.explanation().trim(); i.status = MeRules.initialImpactStatus(r.estimated());
        i = impacts.save(i);
        replaceLinks(i, r.evidenceIds());
        audit.record(uid, "ME_IMPACT_REPORTED", "ME_IMPACT", i.id, i.status);
        return dto(i);
    }

    /** Only the person who reported a figure can change it. Changing a verified figure's content removes its verification. */
    public ImpactDto editImpact(Long uid, Long id, Long impactId, ImpactRequest r) {
        MeMission m = contributable(id, uid);
        MeImpact i = impactOf(m, impactId);
        if (!i.reportedBy.equals(uid)) throw forbidden("Only the person who reported this figure can change it");
        List<String> errs = MeRules.validateImpactReport(r.category(), r.value(), r.unit(), r.explanation(), r.estimated(), r.method());
        if (!errs.isEmpty()) throw bad(String.join("; ", errs));
        checkEvidenceIds(m, r.evidenceIds());
        boolean material = i.value.compareTo(r.value()) != 0 || !i.unit.equals(r.unit().trim()) || !i.category.equals(r.category().trim())
                || !Objects.equals(i.method, MeRules.blankToNull(r.method()));
        boolean wasVerified = "VERIFIED".equals(i.status);
        i.category = r.category().trim(); i.value = r.value(); i.unit = r.unit().trim(); i.method = MeRules.blankToNull(r.method());
        i.source = MeRules.blankToNull(r.source()); i.measuredOn = r.measuredOn(); i.explanation = r.explanation().trim();
        i.updatedAt = Instant.now();
        if (r.evidenceIds() != null) replaceLinks(i, r.evidenceIds());
        if (MeRules.editInvalidatesVerification(i.status, material)) revert(i, uid, "figure was edited");
        else if (!wasVerified) i.status = MeRules.initialImpactStatus(r.estimated());
        else revertIfUnsupported(i, uid, "evidence changed");
        impacts.save(i);
        audit.record(uid, "ME_IMPACT_EDITED", "ME_IMPACT", i.id, i.status);
        return dto(i);
    }

    private MeImpact impactOf(MeMission m, Long impactId) {
        MeImpact i = impacts.findById(impactId).orElseThrow(() -> notFound("Impact"));
        if (!i.missionId.equals(m.id)) throw notFound("Impact");
        return i;
    }

    public ImpactDto review(Long uid, Long id, Long impactId, ReviewRequest r) {
        MeMission m = visible(id, uid);
        if (!MeRules.canReview(access.levelFor(m, uid), access.isPlatformModerator(uid))) throw forbidden("Only a mission reviewer or a platform moderator can review impact figures");
        MeImpact i = impactOf(m, impactId);
        if (i.reportedBy.equals(uid)) throw bad("You cannot review a figure you reported yourself");
        String note = r.note().trim();
        switch (r.decision()) {
            case "VERIFIED" -> {
                String method = MeRules.blankToNull(r.method()) != null ? MeRules.blankToNull(r.method()) : i.method;
                Optional<String> blocker = MeRules.verificationBlocker(i.reportedBy, uid, true, (int) links.countByImpactId(i.id), method, i.status);
                if (blocker.isPresent()) throw conflict(blocker.get());
                i.method = method; i.status = "VERIFIED"; i.verifiedBy = uid; i.verifiedAt = Instant.now(); i.updatedAt = Instant.now();
                impacts.save(i);
            }
            case "REJECTED", "CORRECTION_REQUESTED" -> {
                if ("VERIFIED".equals(i.status)) revert(i, uid, "reviewer decision: " + r.decision());
            }
            default -> throw bad("Unknown decision");
        }
        reviews.save(new MeImpactReview(i.id, uid, r.decision(), note));
        audit.record(uid, "ME_IMPACT_" + r.decision(), "ME_IMPACT", i.id, i.status);
        notifications.notify(i.reportedBy, uid, "ME_IMPACT_REVIEWED", "ME_MISSION", m.id, "ME_IMPACT", i.id);
        return dto(i);
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> listReviews(Long uid, Long id, Long impactId) {
        MeMission m = visible(id, uid);
        impactOf(m, impactId);
        return reviews.findByImpactIdOrderByCreatedAtAsc(impactId).stream()
                .map(x -> new ReviewDto(x.id, x.reviewerId, username(x.reviewerId), x.decision, x.note, x.createdAt)).toList();
    }

    // ---------- reporting (shared moderation queue) ----------
    public Map<String, Object> reportMission(Long uid, Long id, ReportRequest r) {
        MeMission m = visible(id, uid);
        return report(uid, "ME_MISSION", m.id, m.ownerId, r);
    }

    public Map<String, Object> reportUpdate(Long uid, Long id, Long updateId, ReportRequest r) {
        MeMission m = visible(id, uid);
        MeUpdate u = updates.findById(updateId).orElseThrow(() -> notFound("Update"));
        if (!u.missionId.equals(m.id) || u.hidden) throw notFound("Update");
        return report(uid, "ME_UPDATE", u.id, u.authorId, r);
    }

    public Map<String, Object> reportImpact(Long uid, Long id, Long impactId, ReportRequest r) {
        MeMission m = visible(id, uid);
        MeImpact i = impactOf(m, impactId);
        return report(uid, "ME_IMPACT", i.id, i.reportedBy, r);
    }

    private Map<String, Object> report(Long uid, String type, Long targetId, Long authorId, ReportRequest r) {
        if (authorId.equals(uid)) throw bad("You cannot report your own content");
        if (reports.existsByReporter_IdAndTargetTypeAndTargetIdAndStatus(uid, type, targetId, "OPEN"))
            throw conflict("You already reported this and it is still being reviewed");
        AppUser me = users.findById(uid).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Report saved = reports.save(new Report(me, type, targetId, r.reason().trim(), MeRules.blankToNull(r.details())));
        return Map.of("id", saved.getId(), "status", saved.getStatus());
    }
}
