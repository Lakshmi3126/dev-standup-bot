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
}
export type TeamPayload = { name: string; timezone: string; deadline: string }
export type MemberPayload = { name: string; email: string; slackUserId?: string }
