# Dev Standup Bot API mapping

This mapping was inspected from the supplied `dev-standup-bot.7z` backend source. It records implemented controller routes and DTOs only; it does not infer endpoints from the product plan.

## Implemented endpoints

| Feature | HTTP method | Endpoint | Request body / parameters | Response | Purpose |
|---|---|---|---|---|---|
| Teams | POST | `/api/teams` | `name`, `timezone`, `deadline`, `webhookUrl`, `slackBotToken` | `TeamResponse` (`id`, `name`, `timezone`, `deadline`), 201 | Create a team |
| Teams | GET | `/api/teams` | — | `TeamResponse[]` | List teams |
| Teams | GET | `/api/teams/{teamId}` | — | `TeamResponse` | Read one team |
| Teams | PUT | `/api/teams/{teamId}` | `name`, `timezone`, `deadline`, `webhookUrl` | `TeamResponse` | Update a team |
| Teams | DELETE | `/api/teams/{teamId}` | — | 204 | Delete a team |
| Members | POST | `/api/teams/{teamId}/members` | `name`, `email`, optional `slackUserId` | `MemberResponse` (`id`, `teamId`, `name`, `email`, `slackUserId`), 201 | Add a member |
| Members | GET | `/api/teams/{teamId}/members` | — | `MemberResponse[]` | List team members |
| Members | GET | `/api/teams/{teamId}/members/{memberId}` | — | `MemberResponse` | Read one member |
| Members | PUT | `/api/teams/{teamId}/members/{memberId}` | `name`, `email`, optional `slackUserId` | `MemberResponse` | Update a member |
| Members | DELETE | `/api/teams/{teamId}/members/{memberId}` | — | 204 | Remove a member |
| Standups | POST | `/api/teams/{teamId}/standups` | `memberId`, `yesterday`, `today`, optional `blockers` | `StandupResponse` (`id`, `teamId`, `memberId`, `standupDate`, `yesterday`, `today`, `blockers`, `submittedAt`, `status`), 201 | Submit one daily standup |
| Standups | GET | `/api/teams/{teamId}/members/{memberId}/standups` | — | `StandupResponse[]` | Read a member's standup history |
| Standups | GET | `/api/teams/{teamId}/standups?from={date}&to={date}` | ISO `LocalDate` query params `from`, `to` | `StandupResponse[]` | Read standups for a date range |
| Standups | GET | `/api/teams/{teamId}/standups/today` | — | `StandupResponse[]` | Read today's team standups |
| Blockers | GET | `/api/teams/{teamId}/blockers` | — | `BlockerResponse[]` (`id`, `memberId`, `standupId`, `description`, `firstReportedAt`, `lastReportedAt`, `consecutiveDays`, `status`) | Read team blocker records |
| Blockers | GET | `/api/teams/{teamId}/members/{memberId}/blockers` | — | `BlockerResponse[]` | Read a member's blocker records |
| Slack OAuth | GET | `/api/teams/{teamId}/slack/connect` | — | 302 redirect to Slack | Begin Slack OAuth and generate stored state |
| Slack OAuth | GET | `/api/slack/oauth/callback?code={code}&state={state}` | Query params `code`, `state`, optional Slack `error` | Plain text result | Complete Slack OAuth and persist workspace credentials |
| Slack channels | GET | `/api/teams/{teamId}/slack/channels` | — | Slack `channels` JSON | List channels for a connected workspace |
| Slack channels | PUT | `/api/teams/{teamId}/slack/channel?channelId={channelId}` | `channelId` query param | Plain text result | Save a team's Slack channel |
| Slack test | POST | `/api/teams/{teamId}/slack/test-message` | `{ "message": "…" }` | `{ "message": "Slack test message sent successfully" }` | Send a test message |

### DTO and validation details

- `CreateTeamRequest`: `name` and `timezone` are nonblank; `deadline` is required; `webhookUrl` and `slackBotToken` are nonblank.
- `UpdateTeamRequest`: `name` and `timezone` are nonblank; `deadline` is required; `webhookUrl` is nonblank. `TeamResponse` does not return the webhook URL, so the existing value cannot be prefilled from a read response.
- `CreateMemberRequest` / `UpdateMemberRequest`: `name` and `email` are required; email must be valid; `slackUserId` is optional.
- `SubmitStandupRequest`: `memberId` is required; `yesterday` and `today` are nonblank; `blockers` is optional. A member can submit only once per team-local date.
- Blocker status enum in this backend is `ACTIVE`, `RESOLVED`, `UNRESOLVED`.
- Standup status values are `ON_TIME` and `LATE`.
- Error DTO: `timestamp`, `status`, `error`, `message`, `path`. Validation and malformed requests return 400, missing resources 404, duplicate submissions/conflicts 409, and Slack delivery errors 502.
- Team and member CRUD currently returns/list teams and members globally or by team path. No backend role/team authorization was found in the supplied source. The frontend's chosen view is not authentication or access control.

## Requested capabilities not found in the backend

| Area | Backend support found? | Consequence |
|---|---|---|
| Authentication, role lookup, user identity, team-level authorization | No | Role views cannot be secured or linked to a logged-in user. |
| Member role assignment | No | Member records have no role field or role mutation endpoint. |
| Task assignment, reassignment, priority, deadline | No | Cannot assign blockers as tasks or calculate overdue/in-progress tasks. |
| Task status / progress updates, resolution details | No | Blocker responses are read-only; no `OPEN → IN_PROGRESS → RESOLVED` workflow API. Existing blocker enum also differs (`ACTIVE`, `UNRESOLVED`, `RESOLVED`). |
| AI classification, severity, required skills, suggestions, similar-blocker search, recommendations | No | No AI analysis or recommendation result to display. |
| Comments, help/escalation requests | No | No collaboration or escalation endpoints. |
| Analytics or notification feed | No | Frontend may derive simple aggregates from loaded records; it cannot show backend task analytics or notifications. |
| Slack notification on task assignment | No assignment API | Backend standup processing includes blocker/Slack handling, but the supplied API has no assignment-triggered notification operation. |

## New feature plan: isolated demo screens

The additional feature notes supplied after the original backend archive are proposed extensions, not current backend contracts. `src/mock/proposedDemoData.ts` contains fictional sample records for these five screens. It is separate from API response types and is not used as a fallback for live v1 data. Demo labels are visible in the UI; write actions for these proposed features remain disabled:

| Proposed feature | Frontend location | API gap shown |
|---|---|---|
| Work distribution and task assignment | Team Lead **Task assignments**, Developer **My assigned tasks** | The task board and details use demo records. Create, filters, status updates, and delete actions remain disabled. |
| Blocker assignment and resolution tracking | **Blocker workspace** | Current blocker reads stay live and separate from demo blocker records. Assignment, status changes, comments, and history actions remain disabled. |
| Team work reports and analytics | Team Lead **Analytics** | Existing charts use real standup/blocker responses; a labeled sample report preview shows proposed task metrics, comparisons, and export. |
| GitHub integration and activity | Team Lead **Integrations** | Repository and activity examples are demo-only. Connect and member-mapping actions are disabled; no GitHub requests are made. |
| Team member leave management | Team Management ? **Leave** | Fictional leave examples are shown separately. Leave actions remain disabled; no leave-aware reminder behavior is inferred. The proposed plan does not prescribe exact route names. |

The suggested task and blocker paths displayed in the UI come from the new feature plan and are explicitly not treated as implemented APIs. Demo data is for layout/workflow review only; it is not persisted and does not make those features operational.

## Frontend implementation plan

1. Keep API communication in a shared Axios client configured with `VITE_API_BASE_URL`.
2. Use two consistent dashboard shells, with role views chosen in the frontend. Clearly mark that the view switch is not a secure role check because no auth API exists.
3. Implement team/member CRUD, today's and date-range standup monitoring, developer standup submit/history, team/member blocker read views, Slack OAuth/channel/test-message integration where applicable, and derived charts using returned records only.
4. Mark task assignment, AI, status editing, comments, escalations, analytics beyond returned records, authentication, and notifications as backend gaps. Only the five proposed feature previews use the isolated, visibly labeled demo dataset.
5. Show loading, empty, validation, and backend error states. Refresh affected live data after successful mutations.
