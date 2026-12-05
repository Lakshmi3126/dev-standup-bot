/**
 * Demo-only data for the five proposed product extensions.
 * Keep this module separate from src/api.ts and all v1 API response types.
 * Replace this provider with real API adapters after the backend contracts exist.
 */
export type DemoTaskStatus = 'TODO' | 'IN_PROGRESS' | 'BLOCKED' | 'COMPLETED'

export type DemoTask = {
  id: string
  title: string
  description: string
  assignee: string
  priority: 'High' | 'Medium' | 'Low'
  status: DemoTaskStatus
  dueAt: string
}

export type DemoBlocker = {
  id: string
  title: string
  description: string
  reportedBy: string
  assignedTo: string
  status: 'OPEN' | 'IN_PROGRESS' | 'RESOLVED'
  priority: 'High' | 'Medium' | 'Low'
  dueAt: string
  updates: number
}

export type DemoLeave = {
  id: string
  member: string
  startDate: string
  endDate: string
  status: 'Approved' | 'Pending'
  note: string
}

export const demoTeamName = 'Aster Commerce Team'

export const demoMembers = ['Alex Chen', 'Maya Patel', 'Jordan Kim', 'Taylor Reed']

export const demoTasks: DemoTask[] = [
  { id: 'DEMO-104', title: 'Implement sign-in and session refresh', description: 'Build the authentication flow and connect the session refresh endpoint.', assignee: 'Alex Chen', priority: 'High', status: 'IN_PROGRESS', dueAt: '2026-12-03' },
  { id: 'DEMO-105', title: 'Create product catalog API', description: 'Add product listing and detail endpoints with pagination.', assignee: 'Jordan Kim', priority: 'High', status: 'TODO', dueAt: '2026-12-05' },
  { id: 'DEMO-106', title: 'Integrate payment provider', description: 'Complete checkout payment intent flow and failure handling.', assignee: 'Maya Patel', priority: 'Medium', status: 'BLOCKED', dueAt: '2026-12-02' },
  { id: 'DEMO-107', title: 'Connect storefront to catalog', description: 'Wire product cards and filters into the catalog API.', assignee: 'Taylor Reed', priority: 'Medium', status: 'COMPLETED', dueAt: '2026-11-25' },
]

export const demoBlockers: DemoBlocker[] = [
  { id: 'DEMO-B12', title: 'Staging access is unavailable', description: 'The team cannot reach the staging environment after the latest access policy change.', reportedBy: 'Maya Patel', assignedTo: 'Alex Chen', status: 'IN_PROGRESS', priority: 'High', dueAt: '2026-12-01', updates: 3 },
  { id: 'DEMO-B13', title: 'Payment sandbox credentials are pending', description: 'Waiting for test credentials to verify the checkout integration.', reportedBy: 'Alex Chen', assignedTo: 'Taylor Reed', status: 'OPEN', priority: 'Medium', dueAt: '2026-12-04', updates: 1 },
  { id: 'DEMO-B09', title: 'Local product seed data is stale', description: 'The sample catalog used by the storefront has been refreshed.', reportedBy: 'Taylor Reed', assignedTo: 'Jordan Kim', status: 'RESOLVED', priority: 'Low', dueAt: '2026-11-26', updates: 4 },
]

export const demoReport = {
  period: 'Nov 13 – Nov 26, 2026',
  submissions: 22,
  onTime: 18,
  late: 3,
  missing: 1,
  participationRate: 92,
  previousParticipationRate: 88,
  tasks: { TODO: 4, IN_PROGRESS: 6, BLOCKED: 2, COMPLETED: 11 },
  blockers: { active: 2, recurring: 1, resolved: 5 },
  daily: [
    { day: 'Nov 20', onTime: 4, late: 1 },
    { day: 'Nov 21', onTime: 3, late: 0 },
    { day: 'Nov 24', onTime: 4, late: 0 },
    { day: 'Nov 25', onTime: 3, late: 1 },
    { day: 'Nov 26', onTime: 4, late: 1 },
  ],
}

export const demoRepositories = [
  { id: 'DEMO-REPO-1', name: 'aster/commerce-api', branch: 'main', linkedMembers: 3 },
  { id: 'DEMO-REPO-2', name: 'aster/storefront', branch: 'main', linkedMembers: 2 },
]

export const demoGithubActivity = [
  { id: 'DEMO-GH-1', actor: 'Alex Chen', kind: 'Pull request merged', title: 'Add session refresh handling', repository: 'commerce-api', time: 'Today · 10:42 AM', url: '#' },
  { id: 'DEMO-GH-2', actor: 'Maya Patel', kind: 'Review requested', title: 'Checkout payment intent flow', repository: 'commerce-api', time: 'Today · 9:18 AM', url: '#' },
  { id: 'DEMO-GH-3', actor: 'Taylor Reed', kind: 'Commit pushed', title: 'Connect product filters', repository: 'storefront', time: 'Yesterday · 4:06 PM', url: '#' },
]

export const demoLeave: DemoLeave[] = [
  { id: 'DEMO-L04', member: 'Maya Patel', startDate: '2026-12-02', endDate: '2026-12-03', status: 'Approved', note: 'Personal leave' },
  { id: 'DEMO-L05', member: 'Taylor Reed', startDate: '2026-12-11', endDate: '2026-12-11', status: 'Pending', note: 'Full-day leave' },
]
