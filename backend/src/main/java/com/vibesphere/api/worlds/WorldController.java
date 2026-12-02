package com.vibesphere.api.worlds;

import com.vibesphere.api.user.AppUser;
import com.vibesphere.api.user.UserRepository;
import com.vibesphere.api.worlds.WorldDtos.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Possibility Worlds API under /api/worlds.
 * Hidden or missing worlds answer 404 so their existence is not revealed.
 * Every mutation writes a version snapshot and a user-visible history row.
 */
@RestController
@RequestMapping("/worlds")
public class WorldController {

    static final int MAX_PAGE = 50;

    private final WorldRepository worlds;
    private final WorldMemberRepository members;
    private final WorldItemRepository items;
    private final ScenarioRepository scenarios;
    private final WorldVersionRepository versions;
    private final WorldEvidenceRepository evidence;
    private final WorldAccess access;
    private final UserRepository users;

    public WorldController(WorldRepository worlds, WorldMemberRepository members, WorldItemRepository items,
                           ScenarioRepository scenarios, WorldVersionRepository versions,
                           WorldEvidenceRepository evidence, WorldAccess access, UserRepository users) {
        this.worlds = worlds;
        this.members = members;
        this.items = items;
        this.scenarios = scenarios;
        this.versions = versions;
        this.evidence = evidence;
        this.access = access;
        this.users = users;
    }

    // ---------- helpers ----------

    private AppUser requireMe(Authentication a) {
        if (a == null || !a.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(a.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private World loadVisible(Long id, AppUser me) {
        World w = worlds.findLive(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "World not found"));
        if (!access.canView(w, me)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "World not found");
        return w;
    }

    private World loadEditable(Long id, AppUser me) {
        World w = loadVisible(id, me);
        if (!access.canEdit(w, me)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to change this world");
        return w;
    }

    private World loadOwned(Long id, AppUser me) {
        World w = loadVisible(id, me);
        if (!access.isOwner(w, me)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can do this");
        return w;
    }

    private WorldSummary summary(World w, AppUser me) {
        return new WorldSummary(w.getId(), w.getTitle(), w.getDescription(), w.getVisibility(), w.getVersion(),
                w.getOwner().getId(), w.getOwner().getDisplayName(), w.getCreatedAt(), w.getUpdatedAt(),
                access.levelFor(w, me).name());
    }

    private static String defaultVisibility(String v) { return v == null ? "PRIVATE" : v; }

    private void snapshot(World w, Long scenarioId, Long actorId, String json) {
        versions.save(new WorldVersion(w.getId(), scenarioId, w.getVersion(), json, actorId));
    }

    private static Double riskScore(WorldItem i) {
        if (i.getProbability() == null || i.getImpact() == null) return null;
        return Math.round(i.getProbability() * i.getImpact() * 100.0) / 100.0;
    }

    private ItemDto itemDto(WorldItem i) {
        return new ItemDto(i.getId(), i.getWorldId(), i.getKind(), i.getTitle(), i.getDetail(),
                i.getProbability(), i.getImpact(), riskScore(i), i.getCreatedBy(), i.getCreatedAt());
    }

    private ScenarioDto scenarioDto(Scenario s) {
        return new ScenarioDto(s.getId(), s.getWorldId(), s.getParentId(), s.getName(), s.getDescription(),
                s.getModelJson(), s.getVersion(), s.getCreatedBy(), s.getCreatedAt(), s.getUpdatedAt());
    }

    private EvidenceDto evidenceDto(WorldEvidence e) {
        return new EvidenceDto(e.getId(), e.getWorldId(), e.getItemId(), e.getScenarioId(), e.getLabel(),
                e.getSourceUrl(), e.getNote(), e.getCreatedBy(), e.getCreatedAt());
    }

    // ---------- worlds ----------

    @GetMapping
    @Transactional(readOnly = true)
    public List<WorldSummary> list(Authentication a, @RequestParam(defaultValue = "0") int page) {
        AppUser me = requireMe(a);
        var pageable = PageRequest.of(Math.max(0, page), MAX_PAGE, Sort.by(Sort.Direction.DESC, "updatedAt"));
        return worlds.findAccessible(me.getId(), pageable).map(w -> summary(w, me)).toList();
    }

    @GetMapping("/public")
    @Transactional(readOnly = true)
    public List<WorldSummary> publicWorlds(Authentication a, @RequestParam(defaultValue = "0") int page) {
        AppUser me = requireMe(a);
        return worlds.findPublic(PageRequest.of(Math.max(0, page), MAX_PAGE)).map(w -> summary(w, me)).toList();
    }

    @PostMapping
    @Transactional
    public WorldSummary create(Authentication a, @Valid @RequestBody WorldRequest r) {
        AppUser me = requireMe(a);
        World w = worlds.save(new World(me, r.title().trim(), blankToNull(r.description()), defaultVisibility(r.visibility())));
        snapshot(w, null, me.getId(), "{\"event\":\"created\",\"title\":" + jsonString(w.getTitle()) + "}");
        return summary(w, me);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public WorldDetail detail(Authentication a, @PathVariable Long id) {
        AppUser me = requireMe(a);
        World w = loadVisible(id, me);
        return new WorldDetail(summary(w, me),
                scenarios.findByWorldIdOrderByCreatedAtAsc(id).stream().map(this::scenarioDto).toList(),
                items.findByWorldIdOrderByCreatedAtDesc(id).stream().map(this::itemDto).toList(),
                evidence.findByWorldIdOrderByCreatedAtDesc(id).stream().map(this::evidenceDto).toList(),
                members.findByWorldId(id).stream().map(m -> {
                    AppUser u = users.findById(m.getUserId()).orElse(null);
                    return new MemberDto(m.getUserId(), u == null ? null : u.getUsername(),
                            u == null ? null : u.getDisplayName(), m.getRole());
                }).toList());
    }

    @PutMapping("/{id}")
    @Transactional
    public WorldSummary update(Authentication a, @PathVariable Long id, @Valid @RequestBody WorldRequest r) {
        AppUser me = requireMe(a);
        World w = loadEditable(id, me);
        w.setTitle(r.title().trim());
        w.setDescription(blankToNull(r.description()));
        if (r.visibility() != null) {
            if (!access.isOwner(w, me)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can change visibility");
            w.setVisibility(r.visibility());
        }
        w.bumpVersion();
        snapshot(w, null, me.getId(), "{\"event\":\"updated\",\"title\":" + jsonString(w.getTitle()) + "}");
        return summary(w, me);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, Object> delete(Authentication a, @PathVariable Long id) {
        AppUser me = requireMe(a);
        World w = loadOwned(id, me);
        w.softDelete();
        snapshot(w, null, me.getId(), "{\"event\":\"deleted\"}");
        return Map.of("deleted", true, "id", id);
    }

    // ---------- members ----------

    @PostMapping("/{id}/members")
    @Transactional
    public MemberDto addMember(Authentication a, @PathVariable Long id, @Valid @RequestBody MemberRequest r) {
        AppUser me = requireMe(a);
        World w = loadOwned(id, me);
        AppUser target = users.findById(r.userId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (target.getId().equals(w.getOwner().getId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The owner is already a member");
        WorldMember m = members.findByWorldIdAndUserId(id, target.getId()).orElseGet(() -> new WorldMember(id, target.getId(), r.role()));
        m.setRole(r.role());
        members.save(m);
        snapshot(w, null, me.getId(), "{\"event\":\"member\",\"userId\":" + target.getId() + ",\"role\":\"" + r.role() + "\"}");
        return new MemberDto(target.getId(), target.getUsername(), target.getDisplayName(), r.role());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @Transactional
    public Map<String, Object> removeMember(Authentication a, @PathVariable Long id, @PathVariable Long userId) {
        AppUser me = requireMe(a);
        World w = loadOwned(id, me);
        members.deleteByWorldIdAndUserId(id, userId);
        snapshot(w, null, me.getId(), "{\"event\":\"member_removed\",\"userId\":" + userId + "}");
        return Map.of("removed", true);
    }

    // ---------- items ----------

    @PostMapping("/{id}/items")
    @Transactional
    public ItemDto addItem(Authentication a, @PathVariable Long id, @Valid @RequestBody ItemRequest r) {
        AppUser me = requireMe(a);
        loadEditable(id, me);
        WorldItem i = items.save(new WorldItem(id, r.kind(), r.title().trim(), blankToNull(r.detail()),
                r.probability(), r.impact(), me.getId()));
        return itemDto(i);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @Transactional
    public Map<String, Object> deleteItem(Authentication a, @PathVariable Long id, @PathVariable Long itemId) {
        AppUser me = requireMe(a);
        loadEditable(id, me);
        WorldItem i = items.findByIdAndWorldId(itemId, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
        items.delete(i);
        return Map.of("deleted", true);
    }

    // ---------- scenarios ----------

    @PostMapping("/{id}/scenarios")
    @Transactional
    public ScenarioDto createScenario(Authentication a, @PathVariable Long id, @Valid @RequestBody ScenarioRequest r) {
        AppUser me = requireMe(a);
        World w = loadEditable(id, me);
        if (r.parentId() != null && scenarios.findByIdAndWorldId(r.parentId(), id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "parentId must be a scenario in this world");
        }
        ScenarioModelValidator.validate(r.modelJson());
        Scenario s = scenarios.save(new Scenario(id, r.parentId(), r.name().trim(), blankToNull(r.description()), r.modelJson(), me.getId()));
        w.bumpVersion();
        snapshot(w, s.getId(), me.getId(), "{\"event\":\"scenario_created\",\"name\":" + jsonString(s.getName()) + "}");
        return scenarioDto(s);
    }

    @PutMapping("/{id}/scenarios/{scenarioId}")
    @Transactional
    public ScenarioDto updateScenario(Authentication a, @PathVariable Long id, @PathVariable Long scenarioId,
                                      @Valid @RequestBody ScenarioRequest r) {
        AppUser me = requireMe(a);
        World w = loadEditable(id, me);
        Scenario s = scenarios.findByIdAndWorldId(scenarioId, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Scenario not found"));
        ScenarioModelValidator.validate(r.modelJson());
        s.setName(r.name().trim());
        s.setDescription(blankToNull(r.description()));
        s.setModelJson(r.modelJson());
        s.bumpVersion();
        w.bumpVersion();
        snapshot(w, s.getId(), me.getId(), "{\"event\":\"scenario_updated\",\"scenarioVersion\":" + s.getVersion() + "}");
        return scenarioDto(s);
    }

    @DeleteMapping("/{id}/scenarios/{scenarioId}")
    @Transactional
    public Map<String, Object> deleteScenario(Authentication a, @PathVariable Long id, @PathVariable Long scenarioId) {
        AppUser me = requireMe(a);
        World w = loadEditable(id, me);
        Scenario s = scenarios.findByIdAndWorldId(scenarioId, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Scenario not found"));
        scenarios.delete(s);
        w.bumpVersion();
        snapshot(w, null, me.getId(), "{\"event\":\"scenario_deleted\",\"scenarioId\":" + scenarioId + "}");
        return Map.of("deleted", true);
    }

    /** Compare scenarios of one world by their stored model outcome. Evaluation runs in the browser. */
    @GetMapping("/{id}/compare")
    @Transactional(readOnly = true)
    public CompareResult compare(Authentication a, @PathVariable Long id, @RequestParam List<Long> scenarioIds) {
        AppUser me = requireMe(a);
        loadVisible(id, me);
        if (scenarioIds.isEmpty() || scenarioIds.size() > 10) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Compare 1 to 10 scenarios");
        List<ScenarioDto> out = scenarioIds.stream()
                .map(sid -> scenarios.findByIdAndWorldId(sid, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Scenario not found")))
                .map(this::scenarioDto).toList();
        return new CompareResult(out, "Outcomes are computed from each scenario model; they are simulations, not predictions.");
    }

    // ---------- evidence ----------

    @PostMapping("/{id}/evidence")
    @Transactional
    public EvidenceDto addEvidence(Authentication a, @PathVariable Long id, @Valid @RequestBody EvidenceRequest r) {
        AppUser me = requireMe(a);
        loadEditable(id, me);
        if (r.itemId() != null && items.findByIdAndWorldId(r.itemId(), id).isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "itemId must be an item in this world");
        if (r.scenarioId() != null && scenarios.findByIdAndWorldId(r.scenarioId(), id).isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scenarioId must be a scenario in this world");
        return evidenceDto(evidence.save(new WorldEvidence(id, r.itemId(), r.scenarioId(), r.label().trim(),
                blankToNull(r.sourceUrl()), blankToNull(r.note()), me.getId())));
    }

    @DeleteMapping("/{id}/evidence/{evidenceId}")
    @Transactional
    public Map<String, Object> deleteEvidence(Authentication a, @PathVariable Long id, @PathVariable Long evidenceId) {
        AppUser me = requireMe(a);
        loadEditable(id, me);
        WorldEvidence e = evidence.findByIdAndWorldId(evidenceId, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evidence not found"));
        evidence.delete(e);
        return Map.of("deleted", true);
    }

    // ---------- version history ----------

    @GetMapping("/{id}/versions")
    @Transactional(readOnly = true)
    public List<VersionDto> versions(Authentication a, @PathVariable Long id) {
        AppUser me = requireMe(a);
        loadVisible(id, me);
        return versions.findByWorldIdAndScenarioIdIsNullOrderByVersionDesc(id).stream()
                .map(v -> new VersionDto(v.getVersion(), v.getScenarioId(), v.getActorId(), v.getCreatedAt(), v.getSnapshot()))
                .toList();
    }

    // ---------- helpers ----------

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String jsonString(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
    }
}
