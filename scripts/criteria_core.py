"""Specific, testable acceptance criteria for the 50 CORE capabilities.

Writing a criterion does NOT change a feature's status. Status changes only with evidence (see EVIDENCE in
gen_feature_registry.py). Each criterion states observable behaviour, who may do it, and what must never happen.
"""

CORE = {
# A. Reality and Possibility Engineering
"CORE-01": "A world editor can fork any scenario into a child branch that records parent, author and timestamp; the branch tree shows every fork; editing a child never changes its parent; viewers cannot fork (403).",
"CORE-02": "A user states an assumption change (variable, old value, new value) and the system produces a new scenario whose model differs from the base only in those values, and shows the diff; invalid variables or non-numeric values are rejected with field errors.",
"CORE-03": "A world has a state model of named variables and allowed transitions; applying a transition updates only its declared variables, illegal transitions are rejected, and every applied transition is stored in history with actor and time.",
"CORE-04": "For a scenario the user sees computed outcomes at chosen future steps (e.g. 1, 5, 10) from the stored model; the same model and seed always give identical numbers; assumptions are listed next to every result.",
"CORE-05": "A user can search and filter worlds and scenarios they may read by title, tag, visibility and owner, and open any result; results never include worlds the user cannot read, verified through direct API calls.",
# B. Collective Human Intelligence
"CORE-06": "Humanity Mind spaces hold linked entries (idea, proposal, discussion, contribution); each entry shows its space, author, sources, votes and comments; a reader can navigate from any entry to related entries in the same space.",
"CORE-07": "A user records an unsolved problem with description, domain and status (OPEN, IN_PROGRESS, RESOLVED); others can attach contributions and sources; only the author or a moderator can change status; resolved problems stay visible with history.",
"CORE-08": "Members of a space can contribute to the same problem as separate attributed contributions; contributions are listed with author and time, cannot be edited by others, and can be hidden by a moderator with the reason recorded.",
"CORE-09": "Search shows entries that share topics or sources across different spaces the user can read, labelled as 'related by shared topic/source' (not as verified agreement); entries from unreadable spaces never appear.",
"CORE-10": "A directory lists contributors by the topics they have contributed to, using only public contribution counts per topic; it never exposes private spaces, and a user can opt out of being listed.",
# C. Idea-to-Reality Technology
"CORE-11": "A user converts an idea or scenario into a plan with steps, owner, due date and success criteria; the plan keeps a link to its source; steps can be reordered, completed or deleted by users with edit rights only.",
"CORE-12": "An experiment has hypothesis, method, status, results and attached evidence; status moves only forward through allowed states; results can be entered only by experiment members; each change is audited.",
"CORE-13": "Evidence items (link, file reference, note) attach to a claim or experiment with a type and collection date; files follow upload safety rules; nothing is labelled verified unless a reviewer recorded a verification.",
"CORE-14": "A user logs a failed attempt with what was tried, what happened and what was learned; failures are searchable and linkable to the originating plan, and are not shown as successes or hidden by default.",
"CORE-15": "A user records real-world results against a plan or prediction; the system shows predicted versus recorded values side by side and flags the difference without altering the original prediction.",
# D. Human Identity and Potential
"CORE-16": "A signed-in user sees a personal dashboard of their own goals, habits, journeys and notifications; nothing from other users' private data appears; every tile links to its source screen.",
"CORE-17": "A user compares two or more life paths (branches) side by side on user-entered criteria and weights; the score is computed transparently from those inputs and the formula is displayed; no result is presented as a prediction.",
"CORE-18": "A user records an experience with lessons and skills used; entries are tagged, searchable by the owner, private by default, and can be shared per entry with chosen people.",
"CORE-19": "A user maintains a self-assessed skill list with level and evidence notes and can view activity-derived suggestions labelled as suggestions; no ability score is computed or shown as a measured fact.",
"CORE-20": "A privacy centre lets a user see every category of personal data held, export it as JSON, change sharing per category, and delete their account with data removal that is verified against the database.",
# E. Trust and Evidence Infrastructure
"CORE-21": "Every claim in Humanity Mind and Mission Earth shows its origin (author, time, sources) and its edit history; the origin record cannot be altered by the author after publishing, only appended to.",
"CORE-22": "A claim can carry a confidence level and the reason chosen by its author or reviewers; the UI shows 'unknown' when none was given and never derives a confidence number automatically.",
"CORE-23": "Credibility indicators for an item list their inputs (source count, review state, age, reports) with a plain-language explanation; the indicator is hidden if inputs are insufficient rather than guessed.",
"CORE-24": "A decision shows the chain of inputs that led to it (entries, evidence, votes) with links; deleted or hidden inputs are shown as 'removed' placeholders, so the lineage is never silently rewritten.",
"CORE-25": "Moderators can flag items as duplicated, contradicted or unsupported and attach a reason; flags are visible to readers, reversible by moderators, and every flag change is audited.",
# F. Planetary Systems
"CORE-26": "Users submit observations (location text, date, category, note, optional evidence) to Mission Earth; each is stored as REPORTED with the submitter and time, and is never shown as verified until a reviewer verifies it.",
"CORE-27": "A restoration mission lists tasks, participants, milestones and recorded outcomes; the plan, the reported outcome and the verified outcome are separate fields with their own status.",
"CORE-28": "A mission can declare resources and dependencies between tasks and between missions; circular dependencies are rejected and blocked tasks show what they are waiting on.",
"CORE-29": "A community profile records local assets, risks and contacts entered by members; every entry has an author and date; the page makes no claim of measured resilience unless a recorded assessment exists.",
"CORE-30": "Mission resources (materials, reuse, loops) are tracked as user-entered quantities with unit and source; totals are sums of entered values only and are labelled with their verification state.",
# G. Society and Governance
"CORE-31": "A governance proposal can be run through a rule set (e.g. majority, quorum) over recorded votes; the result shows the rule, the counts and the eligible voters at the time, with no hidden weighting.",
"CORE-32": "A proposal has a 'future generations' review section filled by authors and reviewers with horizon and affected groups as text; the section is required before a proposal can be marked decided in spaces that enable it.",
"CORE-33": "Missions are listed and filterable by status, region text, topic and participation; a user can join or leave a mission; the owner sees participants; private missions are invisible to non-members.",
"CORE-34": "Anyone signed in can submit a need (text, location text, topic) that is visible only to moderators until published; published needs can be supported by others and linked to missions.",
"CORE-35": "Each mission has an accountability page with commitments, milestones, reported updates and verification status; late milestones are flagged from dates alone; edits to commitments are kept in history.",
# H. Learning and Human Capability
"CORE-36": "A career scenario is a user-entered set of steps, durations and trade-offs compared on user criteria; the page states it is a planning aid and shows no salary or outcome figure unless the user entered it.",
"CORE-37": "The system shows which tags and topics are gaining or losing entries over a chosen period using actual counts from stored data; with fewer than a minimum number of entries it says 'not enough data'.",
"CORE-38": "Members of a learning space can post questions and answers, mark an accepted answer (asker only), and see answerers' public contribution counts; moderators can hide abusive posts.",
"CORE-39": "A user can save a translation of an entry into another language as a separate version linked to the original, labelled with who wrote it (human or AI) and showing the original for comparison.",
"CORE-40": "A user maps two skills (from, to) with the transferable sub-skills they list and a gap list; saved maps are private by default and shareable; no percentage match is shown unless computed from the entered lists with the formula displayed.",
# I. AI and Machine Intelligence
"CORE-41": "An AI gateway interface lets a configured provider be called through one internal API; with no provider configured, every AI endpoint returns a clear 'AI unavailable' response and the non-AI feature still works.",
"CORE-42": "When more than one provider is configured, a user can request the same prompt from two providers and see outputs side by side with provider, model and version; differences are shown as text only, with no automatic winner.",
"CORE-43": "Saved AI interactions form a per-user history with prompt, provider, model, time and output labelled AI-generated; users can delete entries and reuse earlier context explicitly, never implicitly.",
"CORE-44": "Every AI action is recorded with actor, provider, model, input reference and result; the log is visible to the actor and to administrators, and shows when output was edited or accepted by a human.",
"CORE-45": "AI output can only be saved to a record after an explicit human approval step; unapproved AI output is stored as a draft, labelled AI-generated and is never published or counted as evidence.",
# J. Creativity and Invention
"CORE-46": "A user can select two or more inventions or mechanisms from the library and record a combination idea with notes; the app lists the components and never claims feasibility.",
"CORE-47": "Possibility Worlds can be set to PUBLIC so any signed-in user can browse and fork a copy into their own account; the copy records its source and has independent permissions.",
"CORE-48": "A user submits a cultural memory item (story, practice, source) with provenance text and consent flag; items without consent are not published; items show contributor and sources.",
"CORE-49": "An atlas page lists proposed but unbuilt technologies with status, blockers and linked experiments; entries come only from user submissions and are labelled by who proposed them.",
"CORE-50": "A navigation view links worlds, missions, spaces and inventions by explicit links created by users; the view shows only links to items the viewer may read and updates when visibility changes.",
}
