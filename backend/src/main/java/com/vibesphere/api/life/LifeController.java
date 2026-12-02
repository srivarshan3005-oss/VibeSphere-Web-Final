package com.vibesphere.api.life;

import com.vibesphere.api.life.LifeDtos.*;
import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/** Life Branch API under /api/life. Thin: identity resolution here, all rules in {@link LifeService}. */
@RestController
@RequestMapping("/life")
public class LifeController {
    private final LifeService svc;
    private final UserRepository users;

    public LifeController(LifeService svc, UserRepository users) { this.svc = svc; this.users = users; }

    private Long me(Authentication a) {
        if (a == null || !a.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        AppUser u = users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return u.getId();
    }

    @GetMapping("/journeys")
    public List<JourneySummary> list(Authentication a, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return svc.listMine(me(a), page, size);
    }
    @PostMapping("/journeys") @ResponseStatus(HttpStatus.CREATED)
    public JourneySummary create(Authentication a, @Valid @RequestBody JourneyRequest r) { return svc.create(me(a), r); }
    @GetMapping("/journeys/{id}")
    public JourneyDetail detail(Authentication a, @PathVariable Long id) { return svc.detail(me(a), id); }
    @PutMapping("/journeys/{id}")
    public JourneySummary update(Authentication a, @PathVariable Long id, @Valid @RequestBody JourneyRequest r) { return svc.update(me(a), id, r); }
    @DeleteMapping("/journeys/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication a, @PathVariable Long id) { svc.delete(me(a), id); }

    @PutMapping("/journeys/{id}/members/{username}")
    public MemberDto setMember(Authentication a, @PathVariable Long id, @PathVariable String username, @Valid @RequestBody MemberRequest r) {
        return svc.setMember(me(a), id, username, r.role());
    }
    @DeleteMapping("/journeys/{id}/members/{userId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(Authentication a, @PathVariable Long id, @PathVariable Long userId) { svc.removeMember(me(a), id, userId); }

    @PostMapping("/journeys/{id}/branches") @ResponseStatus(HttpStatus.CREATED)
    public BranchDto addBranch(Authentication a, @PathVariable Long id, @Valid @RequestBody BranchRequest r) { return svc.addBranch(me(a), id, r); }
    @PutMapping("/branches/{id}")
    public BranchDto updateBranch(Authentication a, @PathVariable Long id, @Valid @RequestBody BranchRequest r) { return svc.updateBranch(me(a), id, r); }
    @DeleteMapping("/branches/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBranch(Authentication a, @PathVariable Long id) { svc.deleteBranch(me(a), id); }

    @PostMapping("/journeys/{id}/goals") @ResponseStatus(HttpStatus.CREATED)
    public GoalDto addGoal(Authentication a, @PathVariable Long id, @Valid @RequestBody GoalRequest r) { return svc.addGoal(me(a), id, r); }
    @PutMapping("/goals/{id}")
    public GoalDto updateGoal(Authentication a, @PathVariable Long id, @Valid @RequestBody GoalRequest r) { return svc.updateGoal(me(a), id, r); }
    @DeleteMapping("/goals/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGoal(Authentication a, @PathVariable Long id) { svc.deleteGoal(me(a), id); }

    @PostMapping("/journeys/{id}/milestones") @ResponseStatus(HttpStatus.CREATED)
    public MilestoneDto addMilestone(Authentication a, @PathVariable Long id, @Valid @RequestBody MilestoneRequest r) { return svc.addMilestone(me(a), id, r); }
    @PutMapping("/milestones/{id}")
    public MilestoneDto updateMilestone(Authentication a, @PathVariable Long id, @Valid @RequestBody MilestoneRequest r) { return svc.updateMilestone(me(a), id, r); }
    @DeleteMapping("/milestones/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMilestone(Authentication a, @PathVariable Long id) { svc.deleteMilestone(me(a), id); }

    @PostMapping("/journeys/{id}/decisions") @ResponseStatus(HttpStatus.CREATED)
    public DecisionDto addDecision(Authentication a, @PathVariable Long id, @Valid @RequestBody DecisionRequest r) { return svc.addDecision(me(a), id, r); }
    @PutMapping("/decisions/{id}")
    public DecisionDto updateDecision(Authentication a, @PathVariable Long id, @Valid @RequestBody DecisionRequest r) { return svc.updateDecision(me(a), id, r); }
    @DeleteMapping("/decisions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDecision(Authentication a, @PathVariable Long id) { svc.deleteDecision(me(a), id); }

    @PostMapping("/journeys/{id}/habits") @ResponseStatus(HttpStatus.CREATED)
    public HabitDto addHabit(Authentication a, @PathVariable Long id, @Valid @RequestBody HabitRequest r) { return svc.addHabit(me(a), id, r); }
    @DeleteMapping("/habits/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteHabit(Authentication a, @PathVariable Long id) { svc.deleteHabit(me(a), id); }
    @PostMapping("/habits/{id}/checkins")
    public HabitDto checkin(Authentication a, @PathVariable Long id, @RequestBody(required = false) CheckinRequest r) {
        return svc.checkin(me(a), id, r == null ? null : r.day());
    }
    @DeleteMapping("/habits/{id}/checkins")
    public HabitDto undoCheckin(Authentication a, @PathVariable Long id, @RequestParam(required = false) LocalDate day) {
        return svc.undoCheckin(me(a), id, day);
    }

    @GetMapping("/journeys/{id}/reflections")
    public List<ReflectionDto> reflections(Authentication a, @PathVariable Long id) { return svc.listReflections(me(a), id); }
    @PostMapping("/journeys/{id}/reflections") @ResponseStatus(HttpStatus.CREATED)
    public ReflectionDto addReflection(Authentication a, @PathVariable Long id, @Valid @RequestBody ReflectionRequest r) { return svc.addReflection(me(a), id, r); }
    @DeleteMapping("/reflections/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReflection(Authentication a, @PathVariable Long id) { svc.deleteReflection(me(a), id); }

    @GetMapping("/journeys/{id}/timeline")
    public List<TimelineEvent> timeline(Authentication a, @PathVariable Long id) { return svc.timeline(me(a), id); }
    @GetMapping("/journeys/{id}/compare")
    public BranchComparison compare(Authentication a, @PathVariable Long id, @RequestParam("a") Long branchA, @RequestParam("b") Long branchB) {
        return svc.compare(me(a), id, branchA, branchB);
    }
    @GetMapping("/journeys/{id}/activity")
    public List<ActivityDto> activity(Authentication a, @PathVariable Long id, @RequestParam(defaultValue = "30") int size) { return svc.activity(me(a), id, size); }
    @GetMapping("/dashboard")
    public Dashboard dashboard(Authentication a) { return svc.dashboard(me(a)); }
    @GetMapping("/search")
    public List<JourneySummary> search(Authentication a, @RequestParam String q, @RequestParam(defaultValue = "false") boolean includePublic,
                                       @RequestParam(defaultValue = "20") int size) {
        return svc.search(me(a), q, includePublic, size);
    }
}
