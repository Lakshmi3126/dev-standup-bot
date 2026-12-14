# Dev Standup Automation Bot — API Contract

## 1. API Principles

Base URL:

/api

All APIs should:

- Return JSON.
- Use meaningful HTTP status codes.
- Validate request data.
- Return consistent error responses.

## Security Note

No authentication is implemented in v1. All endpoints are open to any caller with network access to the API. Do not deploy this publicly without adding auth (see PROJECT_SPEC.md §5, Non-Goals). This must be explicitly acknowledged by all four contributors before AWS deployment.

---

# 2. TEAM APIs

## Create Team

POST /api/teams

Request:

{
  "name": "Backend Team",
  "timezone": "Asia/Kolkata",
  "deadline": "10:00",
  "webhookUrl": "https://example.com/webhook",
  "slackBotToken": "xoxb-..."
}

Response:

{
  "id": 1,
  "name": "Backend Team",
  "timezone": "Asia/Kolkata",
  "deadline": "10:00"
}

Note: `slackBotToken` and `webhookUrl` are write-only — neither must ever be echoed back in any response, including this one. Omit both entirely from response DTOs. (An earlier version of this example incorrectly included `webhookUrl` in the response — this was a documentation bug, not an intended exception. See SECURITY.md §2.4.)

---

## Get All Teams

GET /api/teams

---

## Get Team

GET /api/teams/{teamId}

---

## Update Team

PUT /api/teams/{teamId}

Request:

{
  "name": "Backend Team",
  "timezone": "Asia/Kolkata",
  "deadline": "10:30",
  "webhookUrl": "https://example.com/webhook"
}

---

### Team API Decisions

- `deadline` is required when creating a team.
- `webhookUrl` is required when creating a team.
- `slackBotToken` is required when creating a team.
- `slackBotToken` is accepted during team creation only and cannot be updated through PUT.
- Team responses contain only:
  - `id`
  - `name`
  - `timezone`
  - `deadline`
- `webhookUrl` and `slackBotToken` must never appear in team responses.
- `slack_workspace_id` is stored internally but is not exposed through the API.

### Member API Decisions

- `slackUserId` is optional.
- Member responses contain:
  - `id`
  - `teamId`
  - `name`
  - `email`
  - `slackUserId`
    
## Delete Team

DELETE /api/teams/{teamId}

---

# 3. MEMBER APIs

## Add Member

POST /api/teams/{teamId}/members

Request:

{
  "name": "Lavanya",
  "email": "lavanya@example.com",
  "slackUserId": "U123456"
}

---

## Get Team Members

GET /api/teams/{teamId}/members

---

## Get Member

GET /api/teams/{teamId}/members/{memberId}

---

## Update Member

PUT /api/teams/{teamId}/members/{memberId}

---

## Remove Member

DELETE /api/teams/{teamId}/members/{memberId}

---

# 4. STANDUP APIs

## Submit Standup

POST /api/teams/{teamId}/standups

`standupDate` is never accepted in the request — it is always derived server-side from the team's local calendar date at submission time (see ARCHITECTURE.md §12a). This is intentional, not an omission; do not add a `standupDate` field to the request DTO.

Request:

{
  "memberId": 1,
  "yesterday": "Completed login API",
  "today": "Working on JWT authentication",
  "blockers": "Waiting for database credentials"
}

Response:

{
  "id": 101,
  "teamId": 1,
  "memberId": 1,
  "standupDate": "2026-08-25",
  "yesterday": "Completed login API",
  "today": "Working on JWT authentication",
  "blockers": "Waiting for database credentials",
  "submittedAt": "2026-08-25T09:40:00+05:30",
  "status": "ON_TIME"
}

---

# 5. STANDUP HISTORY

## Get Member Standups

GET /api/teams/{teamId}/members/{memberId}/standups

---

## Get Standups by Date Range

GET /api/teams/{teamId}/standups?from=2026-08-01&to=2026-08-25

---

## Get Today's Standups

GET /api/teams/{teamId}/standups/today

---

# 6. STANDUP CLAIM VERIFICATION

## Verify Yesterday's Work

GET /api/teams/{teamId}/standups/{standupId}/verification

Compares the member's yesterday claim with GitHub commits
associated with their mapped GitHub account.

Example response:

{
  "standupId": 101,
  "teamId": 1,
  "memberId": 1,
  "standupDate": "2026-12-05",
  "claim": "Completed login API",
  "status": "SUPPORTED",
  "evidenceCount": 2,
  "matchingTerms": ["login", "API"],
  "explanation": "GitHub commit messages contain matching terms.",
  "evidence": [
    {
      "commitSha": "abc123",
      "message": "Implement login API endpoint",
      "commitUrl": "https://github.com/example/repo/commit/abc123",
      "committedAt": "2026-12-04T10:30:00Z"
    }
  ]
}

Possible statuses:

- SUPPORTED
- PARTIALLY_SUPPORTED
- NO_MATCHING_EVIDENCE
- NEEDS_REVIEW

Note: GitHub activity is supporting evidence only. No matching
commits does not prove that the reported work was not completed.

# 6. DIGEST API

## Get Today's Digest

GET /api/teams/{teamId}/digest/today

Example response:

{
  "teamName": "Backend Team",
  "date": "2026-08-25",
  "submitted": 3,
  "missing": 2,
  "late": 0,
  "standups": [],
  "missingMembers": [],
  "digestSentAt": "2026-08-25T10:00:05+05:30",
  "digestUpdateCount": 0
}

`digestSentAt` and `digestUpdateCount` are sourced from DIGEST_LOG (see DATABASE_SCHEMA.md §7).

---

# 7. BLOCKER APIs

## Get Active Blockers

GET /api/teams/{teamId}/blockers

---

## Get Member Blockers

GET /api/teams/{teamId}/members/{memberId}/blockers

Both blocker list responses retain the original fields (`id`, `memberId`, `standupId`, `description`, `firstReportedAt`, `lastReportedAt`, `consecutiveDays`, `status`) and now include the persisted lifecycle snapshot:

- `lifecycleStatus` (`OPEN`, `ASSIGNED`, `IN_PROGRESS`, `BLOCKED`, `RESOLVED`, `CLOSED`)
- `assignedMemberId`, `assignedByMemberId`, `assignedAt`, `deadline`
- `resolutionDescription`, `resolutionNotes`, `resolvedByMemberId`, `resolvedAt`

These fields are read from the blocker row, not reconstructed from history; they are present for existing blockers with no history events.

## Blocker lifecycle write request bodies

Lifecycle routes keep their existing paths. Write bodies contain no actor identity; the backend derives the actor from the authenticated JWT and the persisted account-to-member relationship:

- `POST /api/teams/{teamId}/blockers/{blockerId}/assign`: `{ "assigneeMemberId": 42, "deadline": "2026-12-20T09:00:00Z" }` (`deadline` optional)
- `PUT /api/blockers/{blockerId}/status`: `{ "status": "IN_PROGRESS" }`
- `POST /api/blockers/{blockerId}/comments`: `{ "text": "…" }`
- `PUT /api/blockers/{blockerId}/deadline`: `{ "deadline": "2026-12-20T09:00:00Z" }`
- `POST /api/blockers/{blockerId}/resolve`: `{ "description": "…", "notes": "…" }` (`notes` optional)

For compatibility, extra legacy request properties such as `actorMemberId` are ignored and never used for authorization or audit records.




# 8. LEAVE MANAGEMENT APIs

Leave records are managed for individual team members.

## Add Leave

POST /api/teams/{teamId}/members/{memberId}/leaves



## Get Member Leave History

GET /api/teams/{teamId}/members/{memberId}/leaves


## Update Leave

PUT /api/teams/{teamId}/members/{memberId}/leaves/{leaveId}




## Cancel Leave

DELETE /api/teams/{teamId}/members/{memberId}/leaves/{leaveId}

Cancels the leave record. The record is retained in the database with `cancelled = true`.

### Leave API Rules

- A member must belong to the team specified in the URL.
- Start and end dates are required.
- End date must not be earlier than start date.
- Overlapping active leave periods for the same member are rejected.
- Cancelled leave records cannot be updated or cancelled again.
- Leave records are not physically deleted.

# 9. GITHUB ACTIVITY APIs

All activity endpoints are scoped to a team.

## Get Pull Request Activity

GET /api/teams/{teamId}/github/pull-requests

Query parameters:
- from (required): ISO 8601 date-time
- to (required): ISO 8601 date-time
- memberId (optional): Filter by team member
- repositoryId (optional): Filter by connected repository
- page (optional, default: 0)
- size (optional, default: 20)

Returns a paginated list of pull requests.

Response fields:
- id
- repositoryId
- repositoryName
- prNumber
- title
- authorGithubId
- authorUsername
- memberId
- state
- merged
- githubCreatedAt
- githubUpdatedAt
- mergedAt
- prUrl

## Get Pull Request Review Activity

GET /api/teams/{teamId}/github/reviews

Query parameters:
- from (required): ISO 8601 date-time
- to (required): ISO 8601 date-time
- memberId (optional): Filter by team member/reviewer
- repositoryId (optional): Filter by connected repository
- page (optional, default: 0)
- size (optional, default: 20)

Returns a paginated list of reviews.

Response fields:
- id
- repositoryId
- repositoryName
- prNumber
- prTitle
- reviewerGithubId
- reviewerUsername
- memberId
- state
- submittedAt
- reviewUrl

Both endpoints return Spring Data paginated responses.

---
 develop

# 10. ERROR RESPONSE

Use a consistent structure.

Example:

{
  "timestamp": "2026-08-25T10:00:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Team not found",
  "path": "/api/teams/99"
}

---

# 11. HTTP STATUS CODES

200 OK
201 CREATED
204 NO_CONTENT
400 BAD_REQUEST
404 NOT_FOUND
409 CONFLICT
500 INTERNAL_SERVER_ERROR

---

# 12. API RULES

1. Do not change endpoint names without team discussion.
2. Do not change request/response structures without updating this file.
3. Use DTOs.
4. Validate all user input.
5. Use appropriate HTTP status codes.
6. Document new endpoints here before implementation.
7. Never return `slackBotToken` or `webhookUrl` in any response body — write-only fields.
8. No auth is enforced in v1 (see §1 Security Note); do not assume caller identity in business logic.

# 13. GITHUB INTEGRATION APIs

## Trigger GitHub Synchronization

POST `/api/teams/{teamId}/github/sync`

Triggers synchronization for all active GitHub repositories connected to the specified team.

Request: No request body required.

Response example:

```json
{
  "teamId": 1,
  "repositoriesProcessed": 1,
  "commitsFetched": 25,
  "commitsInserted": 18,
  "commitsSkipped": 7,
  "status": "SUCCESS"
}
```

The counts represent the results of the synchronization operation. Existing commits are skipped using the repository ID and commit SHA.

## Get GitHub Developer Activity

GET `/api/teams/{teamId}/github/activity`

Query parameters:

| Parameter | Required | Description |
|---|---|---|
| from | No | Start date in YYYY-MM-DD format |
| to | No | End date in YYYY-MM-DD format |
| memberId | No | Filter by team member |
| repositoryId | No | Filter by connected repository |
| page | No | Page number, default 0 |
| size | No | Page size, default 20 |

Date filters are interpreted using the team's configured timezone.

Response example:

```json
{
  "content": [
    {
      "commitSha": "abc123",
      "repositoryId": 2,
      "repositoryName": "Lakshmi3126/dev-standup-bot",
      "authorGithubId": 218457634,
      "authorUsername": "Lakshmi3126",
      "authorName": "Lakshmi",
      "memberId": 1,
      "message": "Add GitHub repository integration",
      "committedAt": "2026-12-06T09:30:00Z",
      "commitUrl": "https://github.com/Lakshmi3126/dev-standup-bot/commit/abc123"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

`memberId` is null when the GitHub author cannot be matched to a team member.

## GitHub API Rules

- Only active repositories connected to the specified team are synchronized.
- A repository must belong to the requested team.
- Activity queries must be restricted to the requested team.
- Use response DTOs; never expose JPA entities.
- GitHub credentials and installation tokens must never appear in API responses or logs.
- Synchronization must avoid duplicate commit records.

## HTTP Status Codes

- 200 OK — synchronization or activity query completed.
- 400 BAD_REQUEST — invalid date range or query parameters.
- 404 NOT_FOUND — team or requested resource not found.
- 502 BAD_GATEWAY — GitHub API integration failure.


# GitHub Pull Request APIs

## Get Team Pull Requests

GET /api/teams/{teamId}/github/pull-requests

Optional query parameters:
- repositoryId
- memberId
- from
- to

## Get Team Code Reviews

GET /api/teams/{teamId}/github/reviews

Optional query parameters:
- repositoryId
- memberId
- from
- to

## Get Member Pull Requests

GET /api/teams/{teamId}/github/members/{memberId}/pull-requests

## Get Member Code Reviews

GET /api/teams/{teamId}/github/members/{memberId}/reviews


### Synchronize GitHub Pull Requests and Reviews

**Endpoint:** `POST /api/teams/{teamId}/github/pull-requests/sync`

**Purpose:**
Synchronizes pull requests and their reviews from all active GitHub repositories connected to the specified team.

**Path Parameters:**

| Parameter | Type | Description |
|---|---|---|
| teamId | Long | ID of the team |

**Success Response:** `200 OK`

```json
{
  "repositoriesSynced": 1,
  "pullRequestsFetched": 10,
  "pullRequestsSaved": 3,
  "pullRequestsUpdated": 7,
  "pullRequestsSkipped": 0,
  "reviewsFetched": 15,
  "reviewsSaved": 8,
  "reviewsUpdated": 7,
  "reviewsSkipped": 0
}
```

**Response Fields:**

| Field | Description |
|---|---|
| repositoriesSynced | Number of repositories synchronized |
| pullRequestsFetched | Total PRs fetched from GitHub |
| pullRequestsSaved | New PRs saved |
| pullRequestsUpdated | Existing PRs updated |
| pullRequestsSkipped | Invalid or unprocessable PRs |
| reviewsFetched | Total reviews fetched |
| reviewsSaved | New reviews saved |
| reviewsUpdated | Existing reviews updated |
| reviewsSkipped | Invalid or unprocessable reviews |

**Validation:**
- Invalid team ID (null or less than or equal to zero): `400 Bad Request`.
- Only active repositories connected to the team are synchronized.
- Existing PRs and reviews are updated instead of duplicated.
