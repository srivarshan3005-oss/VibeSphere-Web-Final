package com.vibesphere.api.earth;

import com.vibesphere.api.earth.MeDtos.*;
import com.vibesphere.api.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/** Mission Earth API under /api/earth. Thin: identity here, every rule in {@link MeService}. */
@RestController
@RequestMapping("/earth")
public class MeController {
    private final MeService svc;
    private final UserRepository users;

    public MeController(MeService svc, UserRepository users) { this.svc = svc; this.users = users; }

    private Long me(Authentication a) {
        if (a == null || !a.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }

    // ----- missions -----
    @GetMapping("/missions")
    public List<MissionSummary> missions(Authentication a, @RequestParam(defaultValue = "") String topic, @RequestParam(defaultValue = "") String q,
                                         @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return svc.discover(me(a), topic, q, page, size);
    }
    @PostMapping("/missions") @ResponseStatus(HttpStatus.CREATED)
    public MissionSummary create(Authentication a, @Valid @RequestBody MissionRequest r) { return svc.createMission(me(a), r); }
    @GetMapping("/missions/{id}")
    public MissionDetail detail(Authentication a, @PathVariable Long id) { return svc.detail(me(a), id); }
    @PutMapping("/missions/{id}")
    public MissionSummary update(Authentication a, @PathVariable Long id, @Valid @RequestBody MissionRequest r) { return svc.updateMission(me(a), id, r); }
    @PutMapping("/missions/{id}/status")
    public MissionSummary status(Authentication a, @PathVariable Long id, @Valid @RequestBody StatusRequest r) { return svc.changeStatus(me(a), id, r.status()); }
    @DeleteMapping("/missions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication a, @PathVariable Long id) { svc.deleteMission(me(a), id); }
    @PostMapping("/missions/{id}/report") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reportMission(Authentication a, @PathVariable Long id, @Valid @RequestBody ReportRequest r) { return svc.reportMission(me(a), id, r); }

    // ----- members -----
    @GetMapping("/missions/{id}/members")
    public List<MemberDto> members(Authentication a, @PathVariable Long id) { return svc.listMembers(me(a), id); }
    @PostMapping("/missions/{id}/join") @ResponseStatus(HttpStatus.CREATED)
    public MemberDto join(Authentication a, @PathVariable Long id) { return svc.join(me(a), id); }
    @DeleteMapping("/missions/{id}/membership") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(Authentication a, @PathVariable Long id) { svc.leave(me(a), id); }
    @PutMapping("/missions/{id}/members/{username}")
    public MemberDto setMember(Authentication a, @PathVariable Long id, @PathVariable String username, @Valid @RequestBody MemberRequest r) { return svc.setMember(me(a), id, username, r.role()); }
    @DeleteMapping("/missions/{id}/members/{userId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(Authentication a, @PathVariable Long id, @PathVariable Long userId) { svc.removeMember(me(a), id, userId); }

    // ----- milestones -----
    @PostMapping("/missions/{id}/milestones") @ResponseStatus(HttpStatus.CREATED)
    public MilestoneDto addMilestone(Authentication a, @PathVariable Long id, @Valid @RequestBody MilestoneRequest r) { return svc.addMilestone(me(a), id, r); }
    @PostMapping("/missions/{id}/milestones/{mid}/complete")
    public MilestoneDto complete(Authentication a, @PathVariable Long id, @PathVariable Long mid) { return svc.setMilestoneDone(me(a), id, mid, true); }
    @PostMapping("/missions/{id}/milestones/{mid}/reopen")
    public MilestoneDto reopen(Authentication a, @PathVariable Long id, @PathVariable Long mid) { return svc.setMilestoneDone(me(a), id, mid, false); }
    @DeleteMapping("/missions/{id}/milestones/{mid}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMilestone(Authentication a, @PathVariable Long id, @PathVariable Long mid) { svc.deleteMilestone(me(a), id, mid); }

    // ----- updates / discussion -----
    @GetMapping("/missions/{id}/updates")
    public List<UpdateDto> updates(Authentication a, @PathVariable Long id, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) { return svc.listUpdates(me(a), id, page, size); }
    @PostMapping("/missions/{id}/updates") @ResponseStatus(HttpStatus.CREATED)
    public UpdateDto postUpdate(Authentication a, @PathVariable Long id, @Valid @RequestBody UpdateRequest r) { return svc.postUpdate(me(a), id, r); }
    @PostMapping("/missions/{id}/updates/{uid}/hide")
    public UpdateDto hide(Authentication a, @PathVariable Long id, @PathVariable Long uid) { return svc.setUpdateHidden(me(a), id, uid, true); }
    @PostMapping("/missions/{id}/updates/{uid}/unhide")
    public UpdateDto unhide(Authentication a, @PathVariable Long id, @PathVariable Long uid) { return svc.setUpdateHidden(me(a), id, uid, false); }
    @PostMapping("/missions/{id}/updates/{uid}/report") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reportUpdate(Authentication a, @PathVariable Long id, @PathVariable Long uid, @Valid @RequestBody ReportRequest r) { return svc.reportUpdate(me(a), id, uid, r); }

    // ----- evidence -----
    @GetMapping("/missions/{id}/evidence")
    public List<EvidenceDto> evidence(Authentication a, @PathVariable Long id) { return svc.listEvidence(me(a), id); }
    @PostMapping("/missions/{id}/evidence") @ResponseStatus(HttpStatus.CREATED)
    public EvidenceDto addEvidence(Authentication a, @PathVariable Long id, @Valid @RequestBody EvidenceRequest r) { return svc.addEvidence(me(a), id, r); }
    @DeleteMapping("/missions/{id}/evidence/{eid}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeEvidence(Authentication a, @PathVariable Long id, @PathVariable Long eid) { svc.removeEvidence(me(a), id, eid); }

    // ----- impact -----
    @GetMapping("/missions/{id}/impacts")
    public List<ImpactDto> impacts(Authentication a, @PathVariable Long id) { return svc.listImpacts(me(a), id); }
    @PostMapping("/missions/{id}/impacts") @ResponseStatus(HttpStatus.CREATED)
    public ImpactDto reportImpact(Authentication a, @PathVariable Long id, @Valid @RequestBody ImpactRequest r) { return svc.reportImpact(me(a), id, r); }
    @PutMapping("/missions/{id}/impacts/{iid}")
    public ImpactDto editImpact(Authentication a, @PathVariable Long id, @PathVariable Long iid, @Valid @RequestBody ImpactRequest r) { return svc.editImpact(me(a), id, iid, r); }
    @PostMapping("/missions/{id}/impacts/{iid}/review")
    public ImpactDto review(Authentication a, @PathVariable Long id, @PathVariable Long iid, @Valid @RequestBody ReviewRequest r) { return svc.review(me(a), id, iid, r); }
    @GetMapping("/missions/{id}/impacts/{iid}/reviews")
    public List<ReviewDto> reviews(Authentication a, @PathVariable Long id, @PathVariable Long iid) { return svc.listReviews(me(a), id, iid); }
    @PostMapping("/missions/{id}/impacts/{iid}/report") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reportImpactContent(Authentication a, @PathVariable Long id, @PathVariable Long iid, @Valid @RequestBody ReportRequest r) { return svc.reportImpact(me(a), id, iid, r); }
}
