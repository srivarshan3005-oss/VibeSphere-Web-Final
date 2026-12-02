# Humanity Mind API (base path `/api/hm`, JWT required; writes need CONTRIBUTOR role)

Status: written, NOT yet run against a live server. Hidden or missing spaces answer 404; insufficient rights on a visible space answer 403.

Access levels: OWNER (everything), MODERATOR (hide/unhide, decide proposals), MEMBER (contribute). PUBLIC spaces are open to any signed-in user for reading and contributing; SHARED and PRIVATE spaces need explicit membership.

| Method | Path | Purpose | Access |
|---|---|---|---|
| GET/POST | /spaces | Discover (public + yours, `?topic=`) / create | signed in |
| GET/PUT/DELETE | /spaces/{id} | Detail / update / soft-delete | reader / owner / owner |
| PUT/DELETE | /spaces/{id}/members/{username or userId} | Add or change member (MEMBER, MODERATOR) / remove (or leave) | owner / owner or self |
| GET/POST | /spaces/{id}/entries | List (`?kind=`) / create IDEA, PROPOSAL, CONTRIBUTION, DISCUSSION | reader / contributor |
| GET/PUT/DELETE | /entries/{id} | Detail with comments and sources / edit (author only) / delete (author or moderator) | reader |
| POST | /entries/{id}/hide, /unhide | Moderation | moderator |
| PUT | /entries/{id}/decision | ACCEPTED / REJECTED / OPEN (proposals only) | moderator |
| PUT | /entries/{id}/vote | `{value: -1\|1}`; same value again removes it; ideas and proposals only; not your own | contributor |
| POST | /entries/{id}/comments, DELETE /comments/{id} | Comment / delete (author or moderator) | contributor |
| POST | /comments/{id}/hide, /unhide | Moderation | moderator |
| POST/DELETE | /entries/{id}/sources, /sources/{id} | Human-entered references (https only) | author or moderator |
| POST | /entries/{id}/report, /comments/{id}/report | Report into the shared `reports` queue (HM_ENTRY / HM_COMMENT) | any reader, not own content |
| GET | /spaces/{id}/summary | Built-in extractive summary, labelled `generated: true` | reader |
| GET | /search?q=, /dashboard | Title/body search over visible content / counts | signed in |

AI: no external provider is integrated. The only generated output is the extractive summary, which lists existing titles and counts and contains no new claims or citations. The `ai_generated` entry flag and banner exist for future provider output.
Known limitation: platform moderators can DISMISS HM reports in the shared queue, but REMOVE_CONTENT does not apply to HM targets yet (space moderators hide content instead).
