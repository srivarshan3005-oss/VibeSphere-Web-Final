# Life Branch API (base path `/api/life`, JWT required; writes need CONTRIBUTOR role)

Hidden or missing journeys answer 404; insufficient rights on a visible journey answer 403. Status: written, NOT yet run against a live server.

| Method | Path | Purpose | Access |
|---|---|---|---|
| GET | /journeys?page&size | Own + shared journeys | signed in |
| POST | /journeys | Create | signed in |
| GET/PUT/DELETE | /journeys/{id} | Detail / update / soft-delete | view / edit (visibility: owner) / owner |
| PUT | /journeys/{id}/members/{username} | Share (`{role: VIEWER|EDITOR}`) | owner |
| DELETE | /journeys/{id}/members/{userId} | Remove (or leave) | owner / self |
| POST | /journeys/{id}/branches, goals, milestones, decisions, habits, reflections | Add child | editor |
| PUT/DELETE | /branches/{id}, /goals/{id}, /milestones/{id}, /decisions/{id} | Edit/delete | editor |
| DELETE | /habits/{id} | Delete habit | editor |
| POST/DELETE | /habits/{id}/checkins | Idempotent check-in / undo | editor |
| GET | /journeys/{id}/reflections | Entries the caller may read (private JOURNAL entries are author-only) | viewer |
| DELETE | /reflections/{id} | Delete own entry | author only |
| GET | /journeys/{id}/timeline, /activity, /compare?a=&b= | Views | viewer |
| GET | /dashboard, /search?q=&includePublic= | Dashboard / title search | signed in |
