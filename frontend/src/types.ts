export type Team = { id: number; name: string; timezone: string; deadline: string }
export type Member = { id: number; teamId: number; name: string; email: string; slackUserId?: string | null }
export type Standup = {
  id: number; teamId: number; memberId: number; standupDate: string; yesterday: string
  today: string; blockers?: string | null; submittedAt: string; status: 'ON_TIME' | 'LATE' | string
}
export type Blocker = {
  id: number; memberId: number; standupId: number; description: string
  firstReportedAt: string; lastReportedAt: string; consecutiveDays: number
  status: 'ACTIVE' | 'RESOLVED' | 'UNRESOLVED' | string
  lifecycleStatus?: LifecycleStatus
  assignedMemberId?: number | null
  assignedByMemberId?: number | null
  assignedAt?: string | null
  deadline?: string | null
  resolutionDescription?: string | null
  resolutionNotes?: string | null
  resolvedByMemberId?: number | null
  resolvedAt?: string | null
}
export type LifecycleStatus = 'OPEN' | 'ASSIGNED' | 'IN_PROGRESS' | 'BLOCKED' | 'RESOLVED' | 'CLOSED'
export type BlockerLifecycle = {
  blockerId: number; assignedMemberId: number | null; assignedByMemberId: number | null
  assignedAt: string | null; deadline: string | null; status: LifecycleStatus
  resolutionDescription: string | null; resolutionNotes: string | null
  resolvedByMemberId: number | null; resolvedAt: string | null
}
export type BlockerComment = { id: number; blockerId: number; authorMemberId: number; text: string; createdAt: string }
export type BlockerHistory = { id: number; eventType: string; actorMemberId: number; previousValue: string | null; newValue: string | null; occurredAt: string }
export type TeamPayload = { name: string; timezone: string; deadline: string }
export type MemberPayload = { name: string; email: string; slackUserId?: string }
export type Task = {
  id: number; teamId: number; assignedMemberId: number; assignedMemberName: string
  title: string; description: string | null; priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
  status: 'TODO' | 'IN_PROGRESS' | 'BLOCKED' | 'COMPLETED'; dueDate: string | null
  createdAt: string; updatedAt: string
}
export type GitHubRepository = {
  id: number
  teamId: number
  githubRepoId: number
  owner: string
  name: string
  fullName: string
  active: boolean
  lastSyncedAt: string | null
  createdAt: string
}

export type GitHubActivity = {
  id: number
  repositoryId: number
  repositoryName: string
  commitSha: string
  authorGithubId: number | null
  authorUsername: string | null
  authorName: string | null
  memberId: number | null
  message: string
  committedAt: string
  commitUrl: string
}

export type GitHubActivityPage = {
  content: GitHubActivity[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

export type GitHubRepositoryConnectPayload = {
  installationId: number
  githubRepoId: number
}
export type GitHubPullRequest = {
  id: number
  repositoryId: number
  repositoryName: string
  prNumber: number
  title: string
  authorGithubId: number | null
  authorUsername: string | null
  memberId: number | null
  state: string
  merged: boolean
  githubCreatedAt: string
  githubUpdatedAt: string
  mergedAt: string | null
  prUrl: string
}

export type GitHubReview = {
  id: number
  repositoryId: number
  repositoryName: string
  prNumber: number
  prTitle: string
  reviewerGithubId: number | null
  reviewerUsername: string | null
  memberId: number | null
  state: string
  submittedAt: string
  reviewUrl: string
}
export type GitHubClaimVerification = {
  standupId: number
  teamId: number
  memberId: number
  standupDate: string
  claim: string
  status: 'SUPPORTED' | 'PARTIALLY_SUPPORTED' | 'NO_MATCHING_EVIDENCE' | 'NEEDS_REVIEW'
  evidenceCount: number
  matchingTerms: string[]
  explanation: string
  evidence: {
    commitSha: string
    message: string
    commitUrl: string
    committedAt: string
  }[]
  pullRequestEvidence: {
    prNumber: number
    title: string
    state: string
    merged: boolean
    prUrl: string
    createdAt: string
  }[]
  reviewEvidence: {
    reviewerUsername: string
    state: string
    submittedAt: string
    reviewUrl: string
    prNumber: number
  }[]
}
export type Leave = {
  id: number
  memberId: number
  startDate: string
  endDate: string
  cancelled: boolean
}

export type LeavePayload = {
  startDate: string
  endDate: string
}