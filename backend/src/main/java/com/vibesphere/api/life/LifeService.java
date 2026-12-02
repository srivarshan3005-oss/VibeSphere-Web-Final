package com.vibesphere.api.life;

import com.vibesphere.api.audit.AuditService;
import com.vibesphere.api.life.LifeDtos.*;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Life Branch business logic. Every method takes the acting user's id and enforces ownership and privacy here, not
 * in the UI. Hidden or missing journeys answer 404; insufficient rights on a visible journey answer 403.
 */
@Service
@Transactional
public class LifeService {
    static final int MAX_PAGE = 50;

    private final LifeRepositories.Journeys journeys;
    private final LifeRepositories.Members members;
    private final LifeRepositories.Branches branches;
    private final LifeRepositories.Goals goals;
    private final LifeRepositories.Milestones milestones;
    private final LifeRepositories.Decisions decisions;
    private final LifeRepositories.Habits habits;
    private final LifeRepositories.Checkins checkins;
    private final LifeRepositories.Reflections reflections;
    private final LifeRepositories.Activities activities;
    private final LifeAccess access;
    private final UserRepository users;
    private final AuditService audit;

    public LifeService(LifeRepositories.Journeys journeys, LifeRepositories.Members members, LifeRepositories.Branches branches,
                       LifeRepositories.Goals goals, LifeRepositories.Milestones milestones, LifeRepositories.Decisions decisions,
                       LifeRepositories.Habits habits, LifeRepositories.Checkins checkins, LifeRepositories.Reflections reflections,
                       LifeRepositories.Activities activities, LifeAccess access, UserRepository users, AuditService audit) {
        this.journeys = journeys; this.members = members; this.branches = branches; this.goals = goals;
        this.milestones = milestones; this.decisions = decisions; this.habits = habits; this.checkins = checkins;
        this.reflections = reflections; this.activities = activities; this.access = access; this.users = users; this.audit = audit;
    }

    // ---------- guards ----------
    private static ResponseStatusException notFound(String what) { return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found"); }
    private static ResponseStatusException bad(String msg) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg); }

    LifeJourney visible(Long id, Long uid) {
        LifeJourney j = journeys.findLive(id).orElseThrow(() -> notFound("Journey"));
        if (!access.canView(j, uid)) throw notFound("Journey");
        return j;
    }
    LifeJourney editable(Long id, Long uid) {
        LifeJourney j = visible(id, uid);
        if (!access.canEdit(j, uid)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to change this journey");
        return j;
    }
    LifeJourney owned(Long id, Long uid) {
        LifeJourney j = visible(id, uid);
        if (!access.isOwner(j, uid)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can do this");
        return j;
    }
    private void requireBranchIn(Long journeyId, Long branchId) {
        if (branchId == null) return;
        LifeBranch b = branches.findById(branchId).orElseThrow(() -> bad("Branch does not exist"));
        if (!b.journeyId.equals(journeyId)) throw bad("Branch belongs to a different journey");
    }
    private void requireGoalIn(Long journeyId, Long goalId) {
        if (goalId == null) return;
        LifeGoal g = goals.findById(goalId).orElseThrow(() -> bad("Goal does not exist"));
        if (!g.journeyId.equals(journeyId)) throw bad("Goal belongs to a different journey");
    }
    private void log(Long journeyId, Long uid, String action, String detail) {
        LifeActivity a = new LifeActivity();
        a.journeyId = journeyId; a.actorId = uid; a.action = action;
        a.detail = detail == null ? null : detail.substring(0, Math.min(300, detail.length()));
        activities.save(a);
    }
    private void touch(LifeJourney j) { j.updatedAt = Instant.now(); journeys.save(j); }

    // ---------- journeys ----------
    private JourneySummary summary(LifeJourney j, Long uid) {
        return new JourneySummary(j.id, j.title, j.description, j.visibility, j.status, j.ownerId,
                access.levelFor(j, uid).name(), j.createdAt, j.updatedAt);
    }

    @Transactional(readOnly = true)
    public List<JourneySummary> listMine(Long uid, int page, int size) {
        int s = Math.max(1, Math.min(MAX_PAGE, size));
        return journeys.findVisibleTo(uid, PageRequest.of(Math.max(0, page), s)).stream().map(j -> summary(j, uid)).toList();
    }

    public JourneySummary create(Long uid, JourneyRequest r) {
        LifeJourney j = new LifeJourney();
        j.ownerId = uid; j.title = r.title().trim(); j.description = LifeRules.blankToNull(r.description());
        if (r.visibility() != null) j.visibility = r.visibility();
        journeys.save(j);
        log(j.id, uid, "JOURNEY_CREATED", j.title);
        return summary(j, uid);
    }

    public JourneySummary update(Long uid, Long id, JourneyRequest r) {
        LifeJourney j = editable(id, uid);
        boolean visibilityChange = r.visibility() != null && !r.visibility().equals(j.visibility);
        if (visibilityChange && !access.isOwner(j, uid)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can change visibility");
        j.title = r.title().trim(); j.description = LifeRules.blankToNull(r.description());
        if (r.visibility() != null) j.visibility = r.visibility();
        if (r.status() != null) j.status = r.status();
        touch(j);
        log(id, uid, "JOURNEY_UPDATED", j.title);
        if (visibilityChange) audit.record(uid, "LIFE_VISIBILITY_CHANGED", "LIFE_JOURNEY", id, j.visibility);
        return summary(j, uid);
    }

    public void delete(Long uid, Long id) {
        LifeJourney j = owned(id, uid);
        j.deletedAt = Instant.now();
        journeys.save(j);
        audit.record(uid, "LIFE_JOURNEY_DELETED", "LIFE_JOURNEY", id, null);
    }

    public JourneyDetail detail(Long uid, Long id) {
        LifeJourney j = visible(id, uid);
        List<LifeGoal> gs = goals.findByJourneyIdOrderByCreatedAtAsc(id);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<HabitDto> hs = habits.findByJourneyIdOrderByCreatedAtAsc(id).stream().map(h -> habitDto(h, today)).toList();
        return new JourneyDetail(summary(j, uid), LifeRules.averageProgress(gs),
                branches.findByJourneyIdOrderByCreatedAtAsc(id).stream().map(LifeService::dto).toList(),
                gs.stream().map(LifeService::dto).toList(),
                milestones.findByJourneyIdOrderByCreatedAtAsc(id).stream().map(LifeService::dto).toList(),
                decisions.findByJourneyIdOrderByCreatedAtAsc(id).stream().map(LifeService::dto).toList(),
                hs, readableReflections(id, uid),
                members.findByJourneyId(id).stream().map(m -> new MemberDto(m.getUserId(), m.getRole())).toList());
    }

    // ---------- members (owner only) ----------
    public MemberDto setMember(Long uid, Long id, String username, String role) {
        LifeJourney j = owned(id, uid);
        AppUser target = users.findByUsernameIgnoreCase(username).filter(AppUser::isActive).orElseThrow(() -> notFound("User"));
        if (target.getId().equals(j.ownerId)) throw bad("The owner already has full access");
        LifeMember m = members.findByJourneyIdAndUserId(id, target.getId()).orElse(null);
        if (m == null) m = new LifeMember(id, target.getId(), role); else m.role = role;
        members.save(m);
        log(id, uid, "MEMBER_SET", target.getUsername() + " as " + role);
        audit.record(uid, "LIFE_MEMBER_SET", "LIFE_JOURNEY", id, target.getId() + ":" + role);
        return new MemberDto(target.getId(), role);
    }

    /** The owner can remove anyone; a member can remove themselves (leave). */
    public void removeMember(Long uid, Long id, Long memberUserId) {
        LifeJourney j = visible(id, uid);
        if (!access.isOwner(j, uid) && !uid.equals(memberUserId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can remove other members");
        members.findByJourneyIdAndUserId(id, memberUserId).ifPresent(members::delete);
        log(id, uid, "MEMBER_REMOVED", String.valueOf(memberUserId));
        audit.record(uid, "LIFE_MEMBER_REMOVED", "LIFE_JOURNEY", id, String.valueOf(memberUserId));
    }

    // ---------- branches ----------
    private static BranchDto dto(LifeBranch b) { return new BranchDto(b.id, b.parentId, b.kind, b.title, b.description); }

    public BranchDto addBranch(Long uid, Long jid, BranchRequest r) {
        LifeJourney j = editable(jid, uid);
        requireBranchIn(jid, r.parentId());
        LifeBranch b = new LifeBranch();
        b.journeyId = jid; b.parentId = r.parentId(); b.title = r.title().trim(); b.description = LifeRules.blankToNull(r.description());
        if (r.kind() != null) b.kind = r.kind();
        branches.save(b); touch(j); log(jid, uid, "BRANCH_ADDED", b.title);
        return dto(b);
    }

    public BranchDto updateBranch(Long uid, Long id, BranchRequest r) {
        LifeBranch b = branches.findById(id).orElseThrow(() -> notFound("Branch"));
        LifeJourney j = editable(b.journeyId, uid);
        if (r.parentId() != null && r.parentId().equals(id)) throw bad("A branch cannot be its own parent");
        requireBranchIn(b.journeyId, r.parentId());
        b.parentId = r.parentId(); b.title = r.title().trim(); b.description = LifeRules.blankToNull(r.description());
        if (r.kind() != null) b.kind = r.kind();
        b.updatedAt = Instant.now(); branches.save(b); touch(j); log(j.id, uid, "BRANCH_UPDATED", b.title);
        return dto(b);
    }

    public void deleteBranch(Long uid, Long id) {
        LifeBranch b = branches.findById(id).orElseThrow(() -> notFound("Branch"));
        LifeJourney j = editable(b.journeyId, uid);
        branches.delete(b); touch(j); log(j.id, uid, "BRANCH_DELETED", b.title);
    }

    // ---------- goals ----------
    private static GoalDto dto(LifeGoal g) { return new GoalDto(g.id, g.branchId, g.category, g.title, g.description, g.status, g.progress, g.targetDate); }

    public GoalDto addGoal(Long uid, Long jid, GoalRequest r) {
        LifeJourney j = editable(jid, uid);
        requireBranchIn(jid, r.branchId());
        LifeGoal g = new LifeGoal();
        g.journeyId = jid;
        applyGoal(g, r);
        goals.save(g); touch(j); log(jid, uid, "GOAL_ADDED", g.title);
        return dto(g);
    }

    public GoalDto updateGoal(Long uid, Long id, GoalRequest r) {
        LifeGoal g = goals.findById(id).orElseThrow(() -> notFound("Goal"));
        LifeJourney j = editable(g.journeyId, uid);
        requireBranchIn(g.journeyId, r.branchId());
        applyGoal(g, r);
        g.updatedAt = Instant.now(); goals.save(g); touch(j); log(j.id, uid, "GOAL_UPDATED", g.title);
        return dto(g);
    }

    private void applyGoal(LifeGoal g, GoalRequest r) {
        g.branchId = r.branchId(); g.title = r.title().trim(); g.description = LifeRules.blankToNull(r.description());
        g.targetDate = r.targetDate();
        if (r.category() != null) g.category = r.category();
        if (r.status() != null) g.status = r.status();
        if (r.progress() != null) g.progress = LifeRules.clampProgress(r.progress());
        if ("ACHIEVED".equals(g.status)) g.progress = 100;
    }

    public void deleteGoal(Long uid, Long id) {
        LifeGoal g = goals.findById(id).orElseThrow(() -> notFound("Goal"));
        LifeJourney j = editable(g.journeyId, uid);
        goals.delete(g); touch(j); log(j.id, uid, "GOAL_DELETED", g.title);
    }

    // ---------- milestones ----------
    private static MilestoneDto dto(LifeMilestone m) { return new MilestoneDto(m.id, m.goalId, m.branchId, m.title, m.dueDate, m.completedAt != null); }

    public MilestoneDto addMilestone(Long uid, Long jid, MilestoneRequest r) {
        LifeJourney j = editable(jid, uid);
        requireGoalIn(jid, r.goalId()); requireBranchIn(jid, r.branchId());
        LifeMilestone m = new LifeMilestone();
        m.journeyId = jid; applyMilestone(m, r);
        milestones.save(m); touch(j); log(jid, uid, "MILESTONE_ADDED", m.title);
        return dto(m);
    }

    public MilestoneDto updateMilestone(Long uid, Long id, MilestoneRequest r) {
        LifeMilestone m = milestones.findById(id).orElseThrow(() -> notFound("Milestone"));
        LifeJourney j = editable(m.journeyId, uid);
        requireGoalIn(m.journeyId, r.goalId()); requireBranchIn(m.journeyId, r.branchId());
        applyMilestone(m, r);
        milestones.save(m); touch(j); log(j.id, uid, "MILESTONE_UPDATED", m.title);
        return dto(m);
    }

    private void applyMilestone(LifeMilestone m, MilestoneRequest r) {
        m.goalId = r.goalId(); m.branchId = r.branchId(); m.title = r.title().trim(); m.dueDate = r.dueDate();
        if (r.completed() != null) {
            if (r.completed() && m.completedAt == null) m.completedAt = Instant.now();
            if (!r.completed()) m.completedAt = null;
        }
    }

    public void deleteMilestone(Long uid, Long id) {
        LifeMilestone m = milestones.findById(id).orElseThrow(() -> notFound("Milestone"));
        LifeJourney j = editable(m.journeyId, uid);
        milestones.delete(m); touch(j); log(j.id, uid, "MILESTONE_DELETED", m.title);
    }

    // ---------- decisions ----------
    private static DecisionDto dto(LifeDecision d) { return new DecisionDto(d.id, d.branchId, d.title, d.context, d.chosenOption, d.decidedOn); }

    public DecisionDto addDecision(Long uid, Long jid, DecisionRequest r) {
        LifeJourney j = editable(jid, uid);
        requireBranchIn(jid, r.branchId());
        LifeDecision d = new LifeDecision();
        d.journeyId = jid; applyDecision(d, r);
        decisions.save(d); touch(j); log(jid, uid, "DECISION_ADDED", d.title);
        return dto(d);
    }

    public DecisionDto updateDecision(Long uid, Long id, DecisionRequest r) {
        LifeDecision d = decisions.findById(id).orElseThrow(() -> notFound("Decision"));
        LifeJourney j = editable(d.journeyId, uid);
        requireBranchIn(d.journeyId, r.branchId());
        applyDecision(d, r);
        decisions.save(d); touch(j); log(j.id, uid, "DECISION_UPDATED", d.title);
        return dto(d);
    }

    private void applyDecision(LifeDecision d, DecisionRequest r) {
        d.branchId = r.branchId(); d.title = r.title().trim(); d.context = LifeRules.blankToNull(r.context());
        d.chosenOption = LifeRules.blankToNull(r.chosenOption()); d.decidedOn = r.decidedOn();
    }

    public void deleteDecision(Long uid, Long id) {
        LifeDecision d = decisions.findById(id).orElseThrow(() -> notFound("Decision"));
        LifeJourney j = editable(d.journeyId, uid);
        decisions.delete(d); touch(j); log(j.id, uid, "DECISION_DELETED", d.title);
    }

    // ---------- habits ----------
    private HabitDto habitDto(LifeHabit h, LocalDate today) {
        Set<LocalDate> days = checkins.findByHabitId(h.id).stream().map(LifeHabitCheckin::getDay).collect(Collectors.toSet());
        LocalDate from = today.minusDays(29);
        int last30 = (int) days.stream().filter(d -> !d.isBefore(from) && !d.isAfter(today)).count();
        return new HabitDto(h.id, h.title, h.cadence, LifeRules.currentStreak(days, today), last30);
    }

    public HabitDto addHabit(Long uid, Long jid, HabitRequest r) {
        LifeJourney j = editable(jid, uid);
        LifeHabit h = new LifeHabit();
        h.journeyId = jid; h.title = r.title().trim();
        if (r.cadence() != null) h.cadence = r.cadence();
        habits.save(h); touch(j); log(jid, uid, "HABIT_ADDED", h.title);
        return habitDto(h, LocalDate.now(ZoneOffset.UTC));
    }

    public void deleteHabit(Long uid, Long id) {
        LifeHabit h = habits.findById(id).orElseThrow(() -> notFound("Habit"));
        LifeJourney j = editable(h.journeyId, uid);
        habits.delete(h); touch(j); log(j.id, uid, "HABIT_DELETED", h.title);
    }

    /** Idempotent: checking in twice for the same day keeps one row. Future days are rejected. */
    public HabitDto checkin(Long uid, Long id, LocalDate day) {
        LifeHabit h = habits.findById(id).orElseThrow(() -> notFound("Habit"));
        LifeJourney j = editable(h.journeyId, uid);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate d = day == null ? today : day;
        if (d.isAfter(today)) throw bad("Cannot check in for a future day");
        if (d.isBefore(today.minusDays(366))) throw bad("That day is too far in the past");
        if (!checkins.existsById(new LifeHabitCheckin.Key(id, d))) checkins.save(new LifeHabitCheckin(id, d));
        touch(j); log(j.id, uid, "HABIT_CHECKIN", h.title);
        return habitDto(h, today);
    }

    public HabitDto undoCheckin(Long uid, Long id, LocalDate day) {
        LifeHabit h = habits.findById(id).orElseThrow(() -> notFound("Habit"));
        editable(h.journeyId, uid);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LifeHabitCheckin.Key key = new LifeHabitCheckin.Key(id, day == null ? today : day);
        if (checkins.existsById(key)) checkins.deleteById(key);
        return habitDto(h, today);
    }

    // ---------- reflections and journals ----------
    private static ReflectionDto dto(LifeReflection r) {
        return new ReflectionDto(r.id, r.authorId, r.kind, r.body, r.attachmentUrl, r.sharedWithMembers, r.createdAt);
    }

    private List<ReflectionDto> readableReflections(Long jid, Long uid) {
        return reflections.findReadable(jid, uid).stream().map(LifeService::dto).toList();
    }

    @Transactional(readOnly = true)
    public List<ReflectionDto> listReflections(Long uid, Long jid) { visible(jid, uid); return readableReflections(jid, uid); }

    public ReflectionDto addReflection(Long uid, Long jid, ReflectionRequest r) {
        LifeJourney j = editable(jid, uid);
        if (!LifeRules.isSafeAttachment(r.attachmentUrl())) throw bad("Attachment must be an uploaded file or an https link");
        LifeReflection x = new LifeReflection();
        x.journeyId = jid; x.authorId = uid; x.body = r.body().trim(); x.attachmentUrl = LifeRules.blankToNull(r.attachmentUrl());
        if (r.kind() != null) x.kind = r.kind();
        x.sharedWithMembers = Boolean.TRUE.equals(r.sharedWithMembers());
        reflections.save(x); touch(j);
        log(jid, uid, "JOURNAL".equals(x.kind) && !x.sharedWithMembers ? "JOURNAL_ENTRY_ADDED" : "REFLECTION_ADDED", null);
        return dto(x);
    }

    /** Only the author can delete their own entry (the owner cannot read or remove another person's private journal). */
    public void deleteReflection(Long uid, Long id) {
        LifeReflection x = reflections.findById(id).orElseThrow(() -> notFound("Entry"));
        visible(x.journeyId, uid);
        if (!x.authorId.equals(uid)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the author can delete this entry");
        reflections.delete(x);
    }

    // ---------- views ----------
    @Transactional(readOnly = true)
    public List<TimelineEvent> timeline(Long uid, Long jid) {
        visible(jid, uid);
        List<TimelineEvent> out = new ArrayList<>();
        for (LifeGoal g : goals.findByJourneyIdOrderByCreatedAtAsc(jid))
            if (g.targetDate != null) out.add(new TimelineEvent("GOAL_TARGET", g.id, g.title, g.targetDate));
        for (LifeMilestone m : milestones.findByJourneyIdOrderByCreatedAtAsc(jid))
            out.add(new TimelineEvent(m.completedAt != null ? "MILESTONE_DONE" : "MILESTONE", m.id, m.title,
                    m.dueDate != null ? m.dueDate : m.createdAt.atZone(ZoneOffset.UTC).toLocalDate()));
        for (LifeDecision d : decisions.findByJourneyIdOrderByCreatedAtAsc(jid))
            out.add(new TimelineEvent("DECISION", d.id, d.title, d.decidedOn != null ? d.decidedOn : d.createdAt.atZone(ZoneOffset.UTC).toLocalDate()));
        for (LifeReflection r : reflections.findReadable(jid, uid))
            out.add(new TimelineEvent(r.kind, r.id, r.body.substring(0, Math.min(80, r.body.length())), r.createdAt.atZone(ZoneOffset.UTC).toLocalDate()));
        out.sort(Comparator.comparing(TimelineEvent::date).thenComparing(TimelineEvent::type).thenComparing(TimelineEvent::id));
        return out;
    }

    @Transactional(readOnly = true)
    public BranchComparison compare(Long uid, Long jid, Long aId, Long bId) {
        visible(jid, uid);
        return new BranchComparison(stats(jid, aId), stats(jid, bId));
    }

    private BranchStats stats(Long jid, Long branchId) {
        LifeBranch b = branches.findById(branchId).orElseThrow(() -> notFound("Branch"));
        if (!b.journeyId.equals(jid)) throw notFound("Branch");
        List<LifeGoal> gs = goals.findByJourneyIdOrderByCreatedAtAsc(jid).stream().filter(g -> branchId.equals(g.branchId)).toList();
        List<LifeMilestone> ms = milestones.findByJourneyIdOrderByCreatedAtAsc(jid).stream().filter(m -> branchId.equals(m.branchId)).toList();
        int ds = (int) decisions.findByJourneyIdOrderByCreatedAtAsc(jid).stream().filter(d -> branchId.equals(d.branchId)).count();
        return new BranchStats(b.id, b.title, b.kind, gs.size(), (int) gs.stream().filter(g -> "ACHIEVED".equals(g.status)).count(),
                LifeRules.averageProgress(gs), ms.size(), (int) ms.stream().filter(m -> m.completedAt != null).count(), ds);
    }

    @Transactional(readOnly = true)
    public List<ActivityDto> activity(Long uid, Long jid, int size) {
        visible(jid, uid);
        int s = Math.max(1, Math.min(MAX_PAGE, size));
        return activities.findByJourneyIdOrderByCreatedAtDesc(jid, PageRequest.of(0, s)).stream()
                .map(a -> new ActivityDto(a.id, a.actorId, a.action, a.detail, a.createdAt)).toList();
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long uid) {
        List<LifeJourney> mine = journeys.findVisibleTo(uid, PageRequest.of(0, 200));
        int open = 0, achieved = 0;
        List<MilestoneDto> upcoming = new ArrayList<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC), horizon = today.plusDays(30);
        for (LifeJourney j : mine) {
            for (LifeGoal g : goals.findByJourneyIdOrderByCreatedAtAsc(j.id)) {
                if ("OPEN".equals(g.status)) open++; else if ("ACHIEVED".equals(g.status)) achieved++;
            }
            for (LifeMilestone m : milestones.findByJourneyIdOrderByCreatedAtAsc(j.id))
                if (m.completedAt == null && m.dueDate != null && !m.dueDate.isBefore(today) && !m.dueDate.isAfter(horizon)) upcoming.add(dto(m));
        }
        upcoming.sort(Comparator.comparing(MilestoneDto::dueDate));
        return new Dashboard(mine.size(), open, achieved, upcoming.stream().limit(10).toList());
    }

    /** Searches the user's own and shared journeys by title; with includePublic also public journeys. */
    @Transactional(readOnly = true)
    public List<JourneySummary> search(Long uid, String q, boolean includePublic, int size) {
        String term = LifeRules.escapeLike(q.trim());
        if (term.isEmpty()) return List.of();
        int s = Math.max(1, Math.min(MAX_PAGE, size));
        Map<Long, LifeJourney> out = new LinkedHashMap<>();
        journeys.searchMine(uid, term, PageRequest.of(0, s)).forEach(j -> out.put(j.id, j));
        if (includePublic) journeys.searchPublic(term, PageRequest.of(0, s)).forEach(j -> out.putIfAbsent(j.id, j));
        return out.values().stream().limit(s).map(j -> summary(j, uid)).toList();
    }
}
