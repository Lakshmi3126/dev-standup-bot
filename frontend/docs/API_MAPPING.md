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
| Blockers | GET | `/api/teams/{teamId}/blockers` | — | `BlockerResponse[]` (legacy fields plus current lifecycle fields below) | Read team blocker records |
| Blockers | GET | `/api/teams/{teamId}/members/{memberId}/blockers` | — | `BlockerResponse[]` (legacy fields plus current lifecycle fields below) | Read a member's blocker records |
| Blocker lifecycle | POST | `/api/teams/{teamId}/blockers/{blockerId}/assign` | `assigneeMemberId`, optional ISO `deadline` | `LifecycleResponse` | Assign or reassign a team blocker; actor is derived from JWT |
| Blocker lifecycle | PUT | `/api/blockers/{blockerId}/status` | `status` | `LifecycleResponse` | Move an assigned blocker through valid lifecycle transitions; actor is derived from JWT |
| Blocker lifecycle | POST | `/api/blockers/{blockerId}/comments` | `text` | `CommentResponse` | Add a comment (assigned developer only); actor is derived from JWT |
| Blocker lifecycle | GET | `/api/blockers/{blockerId}/comments` | — | `CommentResponse[]` | Read comments |
| Blocker lifecycle | PUT | `/api/blockers/{blockerId}/deadline` | ISO `deadline` | `LifecycleResponse` | Change the deadline (ADMIN only, not by the assigned developer); actor is derived from JWT |
| Blocker lifecycle | GET | `/api/blockers/{blockerId}/history` | — | `HistoryResponse[]` | Read assignment, deadline, status, comment, and resolution events |
| Blocker lifecycle | POST | `/api/blockers/{blockerId}/resolve` | `description`, optional `notes` | `LifecycleResponse` | Resolve an assigned blocker with details; actor is derived from JWT |
| Blocker lifecycle | GET | `/api/teams/{teamId}/blockers/assigned/{memberId}` | — | `BlockerResponse[]` | List blockers assigned to a member |
| Blocker lifecycle | GET | `/api/teams/{teamId}/blockers/overdue` | — | `BlockerResponse[]` | List blockers whose deadlines have passed |
| Tasks | POST | `/api/teams/{teamId}/tasks` | `title`, optional `description`, `assignedMemberId`, optional `priority`, optional `dueDate` | `TaskResponse`, 201 | Create and assign a task (ADMIN) |
| Tasks | GET | `/api/teams/{teamId}/tasks` | — | `TaskResponse[]` | List team tasks |
| Tasks | GET | `/api/teams/{teamId}/tasks/{taskId}` | — | `TaskResponse` | Read one team task |
| Tasks | PUT | `/api/teams/{teamId}/tasks/{taskId}` | `title`, `description`, `assignedMemberId`, `priority`, `status`, `dueDate` | `TaskResponse` | Update or reassign a task (ADMIN) |
| Tasks | DELETE | `/api/teams/{teamId}/tasks/{taskId}` | — | 204 | Delete a task (ADMIN) |
| Tasks | GET | `/api/teams/{teamId}/members/{memberId}/tasks` | — | `TaskResponse[]` | List tasks assigned to a member |
| Blocker AI | POST | `/api/blockers/{blockerId}/analyze` | — | `AnalysisResponse` | Run AI analysis |
| Blocker AI | GET | `/api/blockers/{blockerId}/analysis` | — | `AnalysisResponse[]` | Read analysis history |
| Blocker AI | GET | `/api/teams/{teamId}/blockers/{blockerId}/recommendations` | — | `DeveloperRecommendation[]` | Recommend developers for a blocker |
| Blocker AI | GET | `/api/blockers/{blockerId}/similar` | — | `SimilarBlocker[]` | Find similar blockers |
| Blocker AI | GET | `/api/blockers/{blockerId}/troubleshooting` | — | `AnalysisResponse` | Read troubleshooting analysis |
| Blocker AI | GET | `/api/teams/{teamId}/blockers/escalations` | — | `EscalationRecommendation[]` | Read escalation recommendations |
| GitHub | POST | `/api/teams/{teamId}/github/repositories` | `installationId`, `githubRepoId` | `GitHubRepositoryResponse`, 201 | Connect a repository |
| GitHub | GET | `/api/teams/{teamId}/github/repositories` | — | `GitHubRepositoryResponse[]` | List connected repositories |
| GitHub | DELETE | `/api/teams/{teamId}/github/repositories/{repoId}` | — | 204 | Disconnect a repository |
| GitHub | PUT | `/api/teams/{teamId}/members/{memberId}/github` | `githubUserId`, `githubUsername` | 204 | Map a team member to a GitHub account |
| GitHub | GET | `/api/teams/{teamId}/github/activity` | required `from`, `to`; optional member/repository filters and pageable params | `Page<GitHubActivityResponse>` | Read commit activity |
| GitHub | GET | `/api/teams/{teamId}/github/pull-requests` | required `from`, `to`; optional filters/pageable params | `Page<GitHubPullRequestResponse>` | Read pull requests |
| GitHub | GET | `/api/teams/{teamId}/github/reviews` | required `from`, `to`; optional filters/pageable params | `Page<GitHubReviewResponse>` | Read review activity |
| GitHub | POST | `/api/teams/{teamId}/github/sync` | — | Sync result | Sync commits |
| GitHub | POST | `/api/teams/{teamId}/github/pull-requests/sync` | — | Sync result | Sync pull requests and reviews |
| Authentication | POST | `/api/auth/login` | `email`, `password` | `{ token }` JWT | Sign in; JWT contains subject email and role claim |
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
- Legacy blocker status enum in `BlockerResponse` is `ACTIVE`, `RESOLVED`, `UNRESOLVED`. Lifecycle status is `OPEN`, `ASSIGNED`, `IN_PROGRESS`, `BLOCKED`, `RESOLVED`, `CLOSED`.
- `BlockerResponse` keeps all legacy fields and adds `lifecycleStatus`, `assignedMemberId`, `assignedByMemberId`, `assignedAt`, `deadline`, `resolutionDescription`, `resolutionNotes`, `resolvedByMemberId`, and `resolvedAt`. These are mapped directly from the persisted `Blocker` row; empty history does not hide current state. Legacy `status` retains its existing enum and meaning.
- Standup status values are `ON_TIME` and `LATE`.
- Error DTO: `timestamp`, `status`, `error`, `message`, `path`. Validation and malformed requests return 400, missing resources 404, duplicate submissions/conflicts 409, and Slack delivery errors 502.
- Authentication uses `/api/auth/login`; the token has `sub` (email) and `role` (`ADMIN` or `EMPLOYEE`) claims. The existing `Member.userAccount` relationship is used to map the authenticated account to the member in the target team. ADMIN-only member creation/update links an account only when the member email matches an existing account; public registration does not attach itself to a member.
- Lifecycle request DTOs no longer have an `actorMemberId` property. The service reads the authenticated name from Spring Security's `SecurityContext`, reloads the `UserAccount`, and resolves the linked team `Member`. Any legacy extra `actorMemberId` JSON property is ignored and never used.
- The backend enforces endpoint role restrictions and lifecycle ownership. ADMIN accounts can assign blockers and update deadlines; status changes, comments, and resolution require the authenticated member to be the blocker assignee. Employees can only view their own assigned blockers, comments, and history. Audit fields use the resolved member ID.

## Requested capabilities not found in the backend

| Area | Backend support found? | Consequence |
|---|---|---|
| Member role assignment | No | Member records have no role field or role mutation endpoint. |
| Leave records and leave-aware reminders | No | No leave API or leave-aware notification behavior exists. The UI shows the gap without fictional records. |
| Dedicated analytics/export or notification feed | No | Analytics is derived from actual standup, blocker, and task API records; no report export or notification feed endpoint exists. |
| GitHub repository connection form | API exists | Integration data views call live GitHub endpoints; repository connection requires a GitHub installation ID and repository ID. |
| Slack notification on task assignment | No assignment hook found | The supplied API has no assignment-triggered Slack notification operation. |

## Frontend integration status

Task assignment pages and lists use the live task endpoints above. ADMIN users can create, update/reassign, and delete tasks. Employee task pages read their assigned tasks; task mutations are ADMIN-only in Spring Security. Analytics derives task counts from live task responses and standup/blocker data from their respective APIs. The GitHub integration uses live repository, commit, pull request, and review endpoints, including connect, member mapping, and sync actions. The blocker workspace calls the AI analysis, history, developer recommendation, similar blocker, troubleshooting, and escalation routes. Leave management is the only listed proposed screen with no corresponding backend API; it displays that limitation and no sample leave records.

## Frontend implementation plan

1. Keep API communication in a shared Axios client configured with `VITE_API_BASE_URL`.
2. Sign in through `/api/auth/login`, attach the JWT as a bearer token, and derive ADMIN/EMPLOYEE UI permissions from its role claim. The Spring backend remains the authority for access decisions.
3. Implement team/member CRUD, today's and date-range standup monitoring, developer standup submit/history, team/member blocker read views, Slack OAuth/channel/test-message integration where applicable, and derived charts using returned records only.
4. Connect the implemented blocker lifecycle, task, blocker-intelligence, and GitHub routes. Derive analytics from returned records; show leave management as unavailable until a backend contract is added.
5. Show loading, empty, validation, and backend error states. Refresh affected live data after successful mutations.
