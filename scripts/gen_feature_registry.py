#!/usr/bin/env python3
"""Generates docs/feature-registry.json and docs/FEATURE_REGISTRY.md (230 features) and validates them.

Usage:  python3 scripts/gen_feature_registry.py          # write files
        python3 scripts/gen_feature_registry.py --check  # validate only (exit 1 on problems)

Statuses are evidence-based. Only edit the EVIDENCE table below when real work exists, and never set TESTED/DEPLOYED
without the recorded test run / external deployment check required by docs/TESTING.md.
"""
import json, sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from criteria_core import CORE as CRIT_CORE
from criteria_exp1 import EXP1 as CRIT_EXP1
from criteria_exp2 import EXP2 as CRIT_EXP2

CRITERIA = {**CRIT_CORE, **CRIT_EXP1, **CRIT_EXP2}  # specific acceptance criteria (a criterion is NOT evidence of implementation)

STATUSES = ["PLANNED", "IN_PROGRESS", "IMPLEMENTED", "TESTED", "DEPLOYED"]

CORE = [
 ("A","Reality and Possibility Engineering","possibility",["Reality Branching Engine","Counterfactual Reality Compiler","Civilization State Machine","Temporal Consequence Explorer","Possibility Space Navigator"]),
 ("B","Collective Human Intelligence","knowledge",["Humanity Knowledge Organism","Unsolved Problem Genome","Distributed Mind Protocol","Knowledge Collision Engine","Expertise Constellation Network"]),
 ("C","Idea-to-Reality Technology","experiments",["Possibility-to-Reality Compiler","Experiment Orchestration Fabric","Evidence Execution Engine","Failure-to-Discovery Network","Reality Feedback Compiler"]),
 ("D","Human Identity and Potential","identity",["Human Potential Operating System","Life Path Simulation Engine","Experience Knowledge Encoder","Capability Discovery Instrument","Personal Data Autonomy Machine"]),
 ("E","Trust and Evidence Infrastructure","provenance",["Truth Provenance Infrastructure","Uncertainty Navigation System","Contextual Trust Protocol","Decision Lineage Machine","Knowledge Integrity Immune System"]),
 ("F","Planetary Systems","planetary",["Planetary Feedback Network","Ecosystem Repair Compiler","Resource Interdependency Mapper","Community Resilience Twin","Matter Circulation Intelligence"]),
 ("G","Society and Governance","missions",["Governance Simulation Protocol","Future Generations Impact Engine","Global Mission Coordination Fabric","Invisible Needs Radar","Impact Accountability Network"]),
 ("H","Learning and Human Capability","learning",["Career Reality Simulator","Knowledge Evolution Detector","Peer Intelligence Exchange","Meaning Preservation Translator","Skill Transfer Simulator"]),
 ("I","AI and Machine Intelligence","ai",["Interoperable Intelligence Protocol","Model Disagreement Intelligence","Persistent Knowledge Continuity Layer","Scientific Agent Accountability Layer","Human Authority Preservation System"]),
 ("J","Creativity and Invention","inventions",["Invention Combination Engine","Shared Possibility Universe","Cultural Memory Reconstruction Engine","Unbuilt Technology Atlas","Humanity Possibility Infrastructure"]),
]

# (code, family name, owning module, depends-on modules, [15 features])
EXPANSION = [
 ("GCN","Global Collaboration Network","collaboration",["identity","audit"],["Live collaborative workspaces","Shared research notebooks","Collaborative documents","Collaborative scenario editing","Community voting","Team formation","Project rooms","Open collaboration calls","Shared task boards","Milestone management","Progress tracking","Evidence discussions","Moderation workflows","Contribution attribution history","Contributor reputation with transparent criteria"]),
 ("AKD","Advanced Knowledge Discovery","knowledge",["provenance"],["Semantic search","Cross-disciplinary discovery","Knowledge graph visualization","Claim-to-source navigation","Duplicate detection","Contradiction detection","Research gap discovery","Open question tracking","Knowledge timeline","Version comparison","Citation management","Collection folders","Exportable research reports","Related-work discovery","Searchable knowledge provenance"]),
 ("ASS","Advanced Simulation Studio","scenarios",["provenance","history"],["Visual scenario builder","Parameter-based simulations","Alternative future comparison","Sensitivity analysis","Risk visualization","Dependency graphs","Monte Carlo simulation where appropriate","Reproducible configurations","User-defined constraints","Simulation templates","Data exports","Simulation version comparison","Collaborative simulations","Scenario assumptions management","Simulation result history"]),
 ("PPI","Personal Productivity and Intelligence","identity",["identity"],["Personal dashboard","Research library","Goal planning","Skill roadmap","Learning tracking","Portfolio management","Private notes","Personal journals","Idea inbox","Decision journal","Personal knowledge graph","Calendar integration or built-in calendar","Habit tracking","Privacy controls","Personal data export"]),
 ("GLE","Global Learning Ecosystem","learning",["identity","skills"],["Learning paths","Courses","Practical challenges","Peer mentoring","Skill portfolios","Learning communities","Resource libraries","Assessments","Recommendation engine","Educational content versioning","Participation certificates","Progress dashboards","Collaborative study rooms","Practical project submissions","Learning outcome verification"]),
 ("IIE","Innovation and Invention Ecosystem","inventions",["experiments","evidence"],["Invention workspace","Mechanism library","Prototype planning","Open hardware projects","Feasibility assessment","Cost estimation","Prior-art workspace","Dependency mapping","Technical reviews","Failure analysis","Experiment linkage","Prototype version history","Design documentation","Open collaboration requests","Invention evidence records"]),
 ("PCI","Planet and Community Intelligence","planetary",["missions","evidence"],["Community reporting","Sustainability initiatives","Volunteer coordination","Restoration projects","Resilience assessments","Accountability dashboards","Local issue mapping","Resource availability tracking","Community knowledge collections","Environmental observation records","Public project milestones","Impact measurement","Community consultation","Risk and dependency mapping","Verified outcome reporting"]),
 ("TST","Trust, Safety and Transparency","moderation",["identity","audit"],["Content reporting","Appeals","Credibility indicators with transparent explanations","AI-generated content labels","Audit history","Revision tracking","Privacy dashboards","Security dashboard","Consent management","Permission history","Moderation case tracking","Evidence review history","Data retention controls","Abuse prevention","Account and data transparency reports"]),
 ("ODE","Open Developer Ecosystem","developer",["identity","audit"],["Public APIs","Webhooks","Developer sandbox","Extension interfaces","Reusable templates","Themes","Plugin permissions","Compatibility testing","API documentation","Developer registration","API usage limits","Extension versioning","Extension lifecycle management","Community contributions","Integration examples"]),
 ("AIW","AI and Automation Workspace","ai",["audit","privacy"],["Provider-independent AI gateway","Local model support","Self-hosted model support","Optional free providers","AI-assisted research","AI scenario generation","AI summaries","Model comparison","Verification workflows","Usage dashboard","Human approval","Offline fallback","Prompt and model version history","AI action audit trail","Configurable privacy boundaries"]),
 ("AWU","Accessibility and Worldwide Usability","frontend",[],["Mobile-first design","Keyboard navigation","Screen-reader support","Dark and light themes","Localization","Translation workflow","Progressive Web App support","Low-bandwidth mode","Offline read-only mode","Accessible forms","Adjustable text size","Clear language options","Accessible charts and visualizations","Reduced-motion support","Responsive desktop, tablet and mobile layouts"]),
 ("APC","Advanced Platform Capabilities","platform",["identity","audit"],["Universal search","Activity feed","Saved collections","QR sharing","Notifications","Public roadmap","Feature voting","Changelog","System status","Account migration","Import and export","Public sharing controls","User-configurable dashboards","Data portability","Platform-wide audit and health reporting"]),
]

# Evidence-based overrides. Everything not listed here is PLANNED.
EVIDENCE = {
 "APC-05": ("IN_PROGRESS","Notifications from real events only (mission join, member added, update reply, impact review, content hidden): migration 006 (run on PG16, 11/11 constraint tests), notify/* with per-scope access re-check on every read (MeNotificationAccess), NotificationRules (executed), web NotificationsPage + unread badge (vitest passing). Humanity Mind events (HM_REPLY, HM_DECISION) are allowed by the schema but NOT yet emitted. Backend NOT built with Maven (javac type-check against stubs; pure rules executed under a JUnit shim); service tests written, not executed.","2.0 session 8"),
 "PCI-02": ("IN_PROGRESS","Initiatives are missions of kind INITIATIVE: earth/MeService create/update/status/delete, migration 005 (run on PG16, 27/27 constraint tests), web EarthPage + EarthMissionPage (vitest passing). Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "PCI-04": ("IN_PROGRESS","Restoration projects are missions of kind RESTORATION with milestones and separate reported/estimated/verified impact: earth/*, migration 005, web pages. Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "PCI-11": ("IN_PROGRESS","Milestones with due date and derived overdue: MeRules.isOverdue/progress (26+ pure tests executed), MeService milestones, web MissionOverview. Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "PCI-12": ("IN_PROGRESS","Impact figures with REPORTED/ESTIMATED/VERIFIED, verifier != reporter, method required, never merged in totals: MeRules (executed under shim), migration 005 CHECK constraints (executed on PG16), MeService, web MissionImpact (vitest passing). Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "PCI-15": ("IN_PROGRESS","Verified outcome requires evidence + reviewer + method; removing last evidence or editing the figure reverts to REPORTED with append-only me_impact_reviews: MeRules.verificationBlocker/statusAfterEvidenceRemoval (executed), MeService.review/removeEvidence. Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "CORE-27": ("IN_PROGRESS","Mission outcome fields kept separate (reported / estimated / verified): earth/*, migration 005, web MissionImpact. Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "CORE-33": ("IN_PROGRESS","Mission discovery with topic/title filter and join/leave; private missions invisible to non-members: MeRepositories.findDiscoverable (JPQL NOT executed), MeRules.levelFor (executed), MeService.join/leave, web EarthPage. Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "CORE-35": ("IN_PROGRESS","Mission accountability view: milestones, progress (no percentage without milestones), updates, impact status labels: web EarthMissionPage. Backend NOT built with Maven (javac type-check against stubs and pure-rule tests under a JUnit shim only); service tests written, not executed.","2.0 session 8"),
 "GCN-05": ("IN_PROGRESS","Humanity Mind voting: humanity/HmService.vote, HmRules.nextVote, migration 004 (run on PG16), web HumanitySpacePage. Backend NOT built with Maven; frontend tests run.","2.0 session 7"),
 "GCN-12": ("IN_PROGRESS","Humanity Mind comments and sources on entries: HmService, web HumanityEntryPage. Backend NOT built with Maven.","2.0 session 7"),
 "AKD-11": ("IN_PROGRESS","Human-entered source references with https-only rule: HmRules.isValidSourceUrl, hm_sources CHECK (run on PG16). Backend NOT built with Maven.","2.0 session 7"),
 "TST-04": ("IN_PROGRESS","AI-generated flag + banner and labelled built-in extractive summary: HmRules.summarize (logic run via javac), web pages. No AI provider integrated. Backend NOT built with Maven.","2.0 session 7"),
 "PPI-01": ("IN_PROGRESS","Life Branch dashboard: backend life/LifeService.dashboard + LifeController, web LifePage. Backend NOT compiled with Maven (javac type-check against stubs only); web typecheck/lint/tests run.","2.0 session 5"),
 "PPI-03": ("IN_PROGRESS","Life Branch goals: life/LifeService goals methods, migration 003 (run on PostgreSQL 16), web LifeJourneyPage. Backend NOT built with Maven.","2.0 session 5"),
 "PPI-08": ("IN_PROGRESS","Life Branch journals/reflections with author-only privacy enforced in LifeService + Reflections.findReadable. Backend NOT built with Maven; privacy tests written, not run.","2.0 session 5"),
 "PPI-10": ("IN_PROGRESS","Life Branch decision tracking + timeline: LifeService decisions/timeline. Backend NOT built with Maven.","2.0 session 5"),
 "PPI-13": ("IN_PROGRESS","Life Branch habits with idempotent check-ins and streaks: LifeRules.currentStreak (logic executed via javac harness), LifeService, migration 003 (run). Backend NOT built with Maven.","2.0 session 5"),
 "GCN-13": ("IN_PROGRESS","Platform REMOVE_CONTENT now works for HM_ENTRY/HM_COMMENT/ME_MISSION/ME_UPDATE via the ContentHider SPI (safety/ContentHider, HmContentHider, MeContentHider; type-checked against stubs, NOT executed). Moderator queue + resolve workflow (backend only, no admin UI); Humanity Mind adds space-level moderators who hide entries/comments and decide proposals (HmService; web UI exists): backend/.../safety/ModerationController.java, ModerationService.java; unit tests written but not executed (docs/TESTING.md).","Milestone 1"),
 "TST-01": ("IN_PROGRESS","Reports now validate the target, reject self/duplicate reports: safety/SafetyController.java. Humanity Mind entries/comments can be reported (HM_ENTRY/HM_COMMENT into the shared reports table; Report button in web UI); tests not executed.","Milestone 1"),
 "TST-05": ("IN_PROGRESS","audit_log table + AuditService + GET /admin/audit (backend only, no UI): audit/*, safety/AdminController.java. Not executed.","Milestone 1"),
 "TST-11": ("IN_PROGRESS","Reports carry status/reviewer/resolution fields and an ADMIN/MODERATOR queue (backend only): safety/Report.java, ModerationController.java. Not executed.","Milestone 1"),
 "TST-14": ("IN_PROGRESS","Login/register/refresh rate limits (in-memory, per instance) and block filtering: security/RateLimiter.java (unit tests EXECUTED via local shim), safety/BlockService.java.","Milestone 1"),
}

# Feature-specific details. Any feature listed here must also be in EVIDENCE. Unlisted features keep TEMPLATE_ONLY.
DETAILS = {
 "GCN-05": dict(acceptance="A signed-in user who can contribute to a Humanity Mind space casts +1 or -1 on an idea or proposal; repeating the same vote removes it, the other value replaces it; authors cannot vote on their own entries; discussions and contributions cannot be voted on; hidden entries cannot be voted on; tallies are per entry.",
                api=["PUT /api/hm/entries/{id}/vote"], entities=["hm_votes"], routes=["/humanity/:spaceId"],
                tests=["backend HmServicePrivacyTest + HmRulesTest (written, not run; HmRules logic run via javac harness)","web/src/humanity.test.tsx (run)","migration 004 vote constraints (run on PostgreSQL 16)"],
                permissions="Space contributors; PUBLIC spaces are open to signed-in users.", limits="No weighting or reputation; one-person-one-vote relies on accounts, no sybil protection."),
 "GCN-12": dict(acceptance="Readers of a space comment on an entry and attach human-entered sources (label, optional https link, note); only the entry author or a moderator adds sources; comments can be reported, hidden by moderators, and deleted by their author.",
                api=["POST /api/hm/entries/{id}/comments","POST /api/hm/entries/{id}/sources","DELETE /api/hm/comments/{id}","DELETE /api/hm/sources/{id}"], entities=["hm_comments","hm_sources"], routes=["/humanity/entries/:entryId"],
                tests=["backend HmServicePrivacyTest (written, not run)","web/src/humanity.test.tsx (run)"], permissions="Contributors comment; author/moderator add sources.",
                limits="Flat comments, no threading; no claim-level linking."),
 "AKD-11": dict(acceptance="Each Humanity Mind entry holds a list of source references entered by people; links must be https; no source is ever generated or auto-filled; the entry list shows the source count.",
                api=["POST /api/hm/entries/{id}/sources","DELETE /api/hm/sources/{id}"], entities=["hm_sources"], routes=["/humanity/entries/:entryId"],
                tests=["HmRulesTest source URL cases (logic run via javac harness)","web/src/lib/humanity/rules.test.ts (run)","migration 004 https CHECK (run on PostgreSQL 16)"],
                permissions="Author or moderator.", limits="Manual entry only: no DOI lookup, no BibTeX/export, no duplicate detection, no cross-entry source library."),
 "TST-04": dict(acceptance="Entries carry an ai_generated flag shown as an 'AI-generated, not verified' banner; the space summary is returned with generated=true and provider name and contains only counts and titles of existing entries.",
                api=["GET /api/hm/spaces/{id}/summary"], entities=["hm_entries.ai_generated"], routes=["/humanity/:spaceId","/humanity/entries/:entryId"],
                tests=["HmRulesTest summary cases (logic run via javac harness)","web/src/humanity.test.tsx (run)"], permissions="Space readers.",
                limits="Label plumbing only: no feature creates AI entries yet and no external AI provider is integrated."),

 "PPI-01": dict(acceptance="A signed-in user opens the Life Branch dashboard and sees counts of their journeys, open and achieved goals, and milestones due in the next 30 days, computed only from journeys they own or were added to.",
                api=["GET /api/life/dashboard"], entities=["lb_journeys","lb_goals","lb_milestones"], routes=["/life"],
                tests=["backend LifeServicePrivacyTest (written, not run)","web/src/lib/life/rules.test.ts (run)"],
                permissions="Authenticated; results limited to own and shared journeys.",
                limits="Dashboard covers Life Branch only; no cross-system widgets yet."),
 "PPI-03": dict(acceptance="A user with edit rights creates, edits and deletes goals with category, status, target date and 0-100 progress; ACHIEVED forces progress to 100; a goal can only reference a branch of the same journey; viewers get 403.",
                api=["POST /api/life/journeys/{id}/goals","PUT /api/life/goals/{id}","DELETE /api/life/goals/{id}"], entities=["lb_goals"], routes=["/life/:journeyId"],
                tests=["backend LifeServicePrivacyTest (written, not run)","LifeRulesTest (logic run via javac harness)"],
                permissions="OWNER/EDITOR write; VIEWER read; others 404.", limits="No goal templates or recurring goals."),
 "PPI-08": dict(acceptance="Journal entries are visible only to their author unless the author shares them with members; the journey owner cannot read or delete another member's private entry; attachments must be /uploads/ paths or https URLs.",
                api=["GET|POST /api/life/journeys/{id}/reflections","DELETE /api/life/reflections/{id}"], entities=["lb_reflections"], routes=["/life/:journeyId"],
                tests=["backend LifeServicePrivacyTest (written, not run)","LifeRulesTest attachment checks (logic run via javac harness)"],
                permissions="Author-only for private JOURNAL entries; EDITOR+ may write.", limits="Entries are not encrypted at rest; no edit-after-save yet."),
 "PPI-10": dict(acceptance="A user with edit rights records a decision with context, chosen option, date and an optional branch of the same journey, and can edit or delete it; decisions appear on the journey timeline.",
                api=["POST /api/life/journeys/{id}/decisions","PUT|DELETE /api/life/decisions/{id}","GET /api/life/journeys/{id}/timeline"], entities=["lb_decisions"], routes=["/life/:journeyId"],
                tests=["backend LifeServicePrivacyTest (written, not run)"], permissions="OWNER/EDITOR write; VIEWER read.",
                limits="No outcome review or reminders yet."),
 "PPI-13": dict(acceptance="A user with edit rights adds daily or weekly habits and checks in for today or a past day; repeating a check-in is idempotent; future days are rejected; current streak and last-30-day count are returned.",
                api=["POST /api/life/journeys/{id}/habits","POST|DELETE /api/life/habits/{id}/checkins"], entities=["lb_habits","lb_habit_checkins"], routes=["/life/:journeyId"],
                tests=["LifeRulesTest streak cases (logic run via javac harness)","backend LifeServicePrivacyTest (written, not run)","backend/db/postgres/003 constraint checks (run on PostgreSQL 16)"],
                permissions="OWNER/EDITOR write.", limits="Streaks use UTC days; WEEKLY cadence is stored but streak logic is daily only."),
}

def build():
    feats = []
    n = 0
    for letter, group, module, names in CORE:
        for name in names:
            n += 1
            feats.append(dict(id=f"CORE-{n:02d}", name=name, kind="core", group=f"{letter}. {group}", module=module))
    for code, family, module, deps, names in EXPANSION:
        for i, name in enumerate(names, 1):
            feats.append(dict(id=f"{code}-{i:02d}", name=name, kind="expansion", group=family, module=module, depends_on_modules=deps))
    for f in feats:
        st, ev, rel = EVIDENCE.get(f["id"], ("PLANNED", "", ""))
        f.update(status=st, implementation_evidence=ev, release=rel,
                 acceptance_criteria="TEMPLATE_ONLY: feature-specific criteria must be written before IN_PROGRESS (see template in docs/FEATURE_REGISTRY.md)",
                 api_endpoints=[], entities=[], permissions="", ui_routes=[], tests=[], known_limitations="")
        if f["id"] in CRITERIA:
            f["acceptance_criteria"] = CRITERIA[f["id"]]
        d = DETAILS.get(f["id"])
        if d:
            f.update(acceptance_criteria=d["acceptance"], api_endpoints=d["api"], entities=d["entities"], ui_routes=d["routes"],
                     tests=d["tests"], permissions=d["permissions"], known_limitations=d["limits"])
    return feats

def validate(feats):
    errs = []
    ids = [f["id"] for f in feats]
    if len(feats) != 230: errs.append(f"expected 230 features, got {len(feats)}")
    if len(set(ids)) != len(ids): errs.append("duplicate ids")
    if sum(f["kind"] == "core" for f in feats) != 50: errs.append("core count != 50")
    if sum(f["kind"] == "expansion" for f in feats) != 180: errs.append("expansion count != 180")
    extra = set(CRITERIA) - set(ids)
    if extra: errs.append(f"criteria for unknown ids: {sorted(extra)}")
    for f in feats:
        ac = f["acceptance_criteria"]
        if ac.startswith("TEMPLATE_ONLY") or len(ac) < 60: errs.append(f"{f['id']}: acceptance criteria missing or template-only")
        if f["status"] not in STATUSES: errs.append(f"{f['id']}: bad status {f['status']}")
        if f["status"] in ("IMPLEMENTED", "TESTED", "DEPLOYED") and not f["implementation_evidence"]: errs.append(f"{f['id']}: {f['status']} without evidence")
        if f["status"] != "PLANNED" and not f["implementation_evidence"]: errs.append(f"{f['id']}: non-PLANNED without evidence")
    return errs

TEMPLATE = """Every feature must meet these before it can leave PLANNED (checked per feature when criteria are written):
1. **User behaviour:** the primary user journey works end to end in the UI.
2. **API behaviour:** documented endpoints with correct status codes and a consistent error shape.
3. **Persistence:** data survives restart; migrations are additive and reversible.
4. **Authorization:** enforced by the backend for each role and visibility level; tested directly against the API.
5. **Validation:** bad input is rejected with clear messages; limits are enforced.
6. **Failure handling:** loading, empty, error and permission-denied states exist.
7. **Accessibility:** keyboard operable, labelled, sufficient contrast, reduced-motion respected.
8. **Tests:** automated tests cover the above; results recorded in docs/TESTING.md.
9. **Security/privacy:** no private data leaks through search, feeds, exports, shares or AI prompts."""

def write(feats):
    root = pathlib.Path(__file__).resolve().parent.parent / "docs"
    (root / "feature-registry.json").write_text(json.dumps(dict(statuses=STATUSES, count=len(feats), features=feats), indent=2) + "\n")
    counts = {s: sum(f["status"] == s for f in feats) for s in STATUSES}
    lines = ["# Feature registry (230 features)", "",
             "Generated by `scripts/gen_feature_registry.py` from the single source in that script. Machine-readable copy: `docs/feature-registry.json`.", "",
             "**Status values:** PLANNED, IN_PROGRESS, IMPLEMENTED, TESTED, DEPLOYED. A status needs evidence. A menu item or placeholder page is never IMPLEMENTED.", "",
             "| Status | Count |", "|---|---|"] + [f"| {s} | {counts[s]} |" for s in STATUSES] + ["",
             "## Standard acceptance-criteria template", "", TEMPLATE, "",
             "> **Honest note:** every one of the 230 features now has specific acceptance criteria (see `docs/feature-registry.json`, field `acceptance_criteria`). A written criterion is NOT evidence of implementation: status stays PLANNED until code exists, IN_PROGRESS while it is unverified, and IMPLEMENTED/TESTED only with recorded evidence.", ""]
    cur = None
    for f in feats:
        if f["group"] != cur:
            cur = f["group"]
            lines += [f"## {'Core: ' if f['kind']=='core' else ''}{cur}", "", "| ID | Feature | Module | Status | Evidence |", "|---|---|---|---|---|"]
        ev = f["implementation_evidence"].replace("|", "/") or "—"
        lines.append(f"| {f['id']} | {f['name']} | {f['module']} | {f['status']} | {ev} |")
        nxt = feats[feats.index(f) + 1] if feats.index(f) + 1 < len(feats) else None
        if nxt is None or nxt["group"] != cur: lines.append("")
    (root / "FEATURE_REGISTRY.md").write_text("\n".join(lines))

if __name__ == "__main__":
    feats = build()
    errs = validate(feats)
    if errs:
        print("\n".join(errs)); sys.exit(1)
    if "--check" not in sys.argv: write(feats)
    print(f"OK: {len(feats)} features;", {s: sum(f['status'] == s for f in feats) for s in STATUSES})
