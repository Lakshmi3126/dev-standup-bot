import { FormEvent, ReactNode, createContext, useContext, useEffect, useMemo, useState } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import {
  Activity, AlertCircle, ArrowRight, ArrowUpRight, BarChart3,
  Boxes, CalendarDays, Check, ChevronDown, Clock3, Code2, FileDown,
  FileText, GitBranch, GitPullRequest, LayoutDashboard, LoaderCircle, Menu, MessageSquareText,
  Plus, Search, Settings2, ShieldAlert, Sparkles, Users, X,
} from 'lucide-react'
import { api, apiMessage } from './api'
import type {
  Blocker,
  Member,
  MemberPayload,
  Standup,
  Team,
  TeamPayload,
  GitHubRepository,
  GitHubActivityPage,
  GitHubPullRequest,
  GitHubReview,
  GitHubClaimVerification,
} from './types'
import { demoBlockers, demoLeave, demoMembers, demoReport, demoTasks } from './mock/proposedDemoData'
import {
  Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'

type Role = 'lead' | 'developer'
type Toast = { id: number; text: string; kind: 'success' | 'error' }
type AppState = {
  role: Role | null; setRole: (role: Role | null) => void
  team: Team | null; setTeam: (team: Team | null) => void
  member: Member | null; setMember: (member: Member | null) => void
  teams: Team[]; refreshTeams: () => Promise<void>
  notify: (text: string, kind?: Toast['kind']) => void
}
const State = createContext<AppState | null>(null)
function useApp() { const state = useContext(State); if (!state) throw new Error('App context unavailable'); return state }
const today = (timeZone?: string) => {
  const date = new Date()
  if (timeZone) {
    try { return new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(date) } catch { /* use local date if the stored timezone is invalid */ }
  }
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}
const shortDate = (value?: string) => value ? new Date(`${value.slice(0, 10)}T00:00:00`).toLocaleDateString('en', { month: 'short', day: 'numeric', year: 'numeric' }) : '—'
const timeAgo = (value: string) => {
  const days = Math.max(0, Math.floor((Date.now() - new Date(value).getTime()) / 86400000))
  return days === 0 ? 'Today' : days === 1 ? 'Yesterday' : `${days} days ago`
}
const statusLabel = (value: string) => value.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase())

export default function App() {
  const [role, setRoleState] = useState<Role | null>(() => sessionStorage.getItem('standup-role') as Role | null)
  const [team, setTeam] = useState<Team | null>(null)
  const [member, setMember] = useState<Member | null>(null)
  const [teams, setTeams] = useState<Team[]>([])
  const [toasts, setToasts] = useState<Toast[]>([])
  const setRole = (next: Role | null) => { setRoleState(next); if (next) sessionStorage.setItem('standup-role', next); else sessionStorage.removeItem('standup-role') }
  const notify = (text: string, kind: Toast['kind'] = 'success') => {
    const id = Date.now() + Math.random(); setToasts((items) => [...items, { id, text, kind }]); window.setTimeout(() => setToasts((items) => items.filter((item) => item.id !== id)), 4200)
  }
  const refreshTeams = async () => { const { data } = await api.get<Team[]>('/api/teams'); setTeams(data); if (team && !data.some((item) => item.id === team.id)) setTeam(data[0] ?? null); else if (!team && data[0]) setTeam(data[0]) }
  useEffect(() => { refreshTeams().catch(() => undefined) }, [])
  const value = useMemo(() => ({ role, setRole, team, setTeam, member, setMember, teams, refreshTeams, notify }), [role, team, member, teams])
  return <State.Provider value={value}>
    {!role ? <Welcome /> : <div className="app-frame"><Sidebar /><div className="main-column"><Topbar /><main className="page-wrap"><BackendNotice /><Routes>
      <Route path="/" element={<Overview />} />
      <Route path="/teams" element={<RoleGate allow="lead"><TeamManagement /></RoleGate>} />
      <Route path="/standups" element={<RoleGate allow="lead"><Standups /></RoleGate>} />
      <Route path="/workspace" element={<BlockerWorkspace />} />
      <Route path="/tasks" element={<RoleGate allow="lead"><TaskFeature audience="lead" /></RoleGate>} />
      <Route path="/analytics" element={<RoleGate allow="lead"><Analytics /></RoleGate>} />
      <Route path="/integrations" element={<RoleGate allow="lead"><IntegrationsPage /></RoleGate>} />
      <Route path="/my-standups" element={<RoleGate allow="developer"><MyStandups /></RoleGate>} />
      <Route path="/my-tasks" element={<RoleGate allow="developer"><TaskFeature audience="developer" /></RoleGate>} />
      <Route path="/my-blockers" element={<RoleGate allow="developer"><MyBlockers /></RoleGate>} />
      <Route path="*" element={<Overview />} />
    </Routes></main></div>
      <div className="toast-stack" aria-live="polite">{toasts.map((toast) => <div className={`toast ${toast.kind}`} key={toast.id}><span className="toast-icon">{toast.kind === 'success' ? <Check size={16} /> : <AlertCircle size={16} />}</span>{toast.text}<button onClick={() => setToasts((items) => items.filter((item) => item.id !== toast.id))}><X size={15} /></button></div>)}</div>
    </div>}
  </State.Provider>
}

function RoleGate({ allow, children }: { allow: Role; children: ReactNode }) {
  const { role } = useApp()
  return role === allow ? children : <Navigate to="/" replace />
}

function Welcome() {
  const { setRole, teams } = useApp()
  return <div className="welcome-page"><div className="welcome-top"><div className="brand"><span className="brand-mark"><Activity size={17} /></span><span>standup<span className="brand-dot">.</span></span></div><span className="welcome-caption">A clearer view of the work</span></div><section className="welcome-content"><div className="welcome-kicker"><span className="live-dot" /> TEAM PULSE, MADE SIMPLE</div><h1>Start the day<br /><span>on the same page.</span></h1><p className="welcome-copy">A home for daily updates, team blockers, and the work that moves things forward.</p><div className="role-cards"><button className="role-card" onClick={() => setRole('lead')}><span className="role-icon violet"><Users size={21} /></span><span className="role-text"><b>Team Lead</b><small>Team health, standups & blockers</small></span><ArrowRight size={18} className="role-arrow" /></button><button className="role-card" onClick={() => setRole('developer')}><span className="role-icon blue"><Code2 size={21} /></span><span className="role-text"><b>Developer</b><small>Your updates & reported blockers</small></span><ArrowRight size={18} className="role-arrow" /></button></div><div className="welcome-foot"><span><ShieldAlert size={15} /> View mode only</span><span className="sep-dot">·</span><span>{teams.length ? `${teams.length} team${teams.length === 1 ? '' : 's'} connected` : 'Connect to your backend to begin'}</span></div></section><span className="welcome-orb orb-one" /><span className="welcome-orb orb-two" /></div>
}

const leadLinks = [
  { to: '/', label: 'Overview', icon: LayoutDashboard },
  { to: '/teams', label: 'Team management', icon: Users },
  { to: '/standups', label: 'Standup monitoring', icon: FileText },
  { to: '/workspace', label: 'Blocker workspace', icon: ShieldAlert },
  { to: '/tasks', label: 'Task assignments', icon: Boxes },
  { to: '/analytics', label: 'Analytics', icon: BarChart3 },
  { to: '/integrations', label: 'Integrations', icon: GitBranch },
]
const developerLinks = [
  { to: '/', label: 'Overview', icon: LayoutDashboard },
  { to: '/my-standups', label: 'My standups', icon: FileText },
  { to: '/my-tasks', label: 'My assigned tasks', icon: Boxes },
  { to: '/workspace', label: 'Blocker workspace', icon: ShieldAlert },
  { to: '/my-blockers', label: 'My blockers', icon: MessageSquareText },
]
function Sidebar() {
  const { role, team, setTeam, teams, member, setMember } = useApp()
  const [members, setMembers] = useState<Member[]>([])
  const links = role === 'lead' ? leadLinks : developerLinks
  useEffect(() => { if (team) api.get<Member[]>(`/api/teams/${team.id}/members`).then(({ data }) => { setMembers(data); if (member && !data.some((m) => m.id === member.id)) setMember(null) }).catch(() => setMembers([])); else setMembers([]) }, [team?.id])
  return <aside className="sidebar"><div className="sidebar-brand"><div className="brand"><span className="brand-mark"><Activity size={16} /></span><span>standup<span className="brand-dot">.</span></span></div><button className="icon-button mobile-menu" aria-label="Open menu"><Menu size={18} /></button></div><div className="workspace-chip"><div className="workspace-avatar">{(team?.name ?? 'S').slice(0, 1).toUpperCase()}</div><div className="workspace-label"><small>WORKSPACE</small><b>{team?.name ?? 'Select a team'}</b></div><ChevronDown size={14} /></div><label className="team-select-label" htmlFor="team-select">Current team</label><select id="team-select" className="sidebar-select" value={team?.id ?? ''} onChange={(e) => { const selected = teams.find((item) => item.id === Number(e.target.value)); setTeam(selected ?? null); setMember(null) }}><option value="">Choose a team</option>{teams.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select>
    {role === 'developer' && <><label className="team-select-label member-label" htmlFor="member-select">Developer identity</label><select id="member-select" className="sidebar-select" value={member?.id ?? ''} onChange={(e) => setMember(members.find((m) => m.id === Number(e.target.value)) ?? null)}><option value="">Choose a member</option>{members.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}</select></>}
    <div className="nav-label">WORKSPACE</div><nav className="side-nav">{links.map(({ to, label, icon: Icon }) => <NavLink key={to} to={to} end={to === '/'} className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}><Icon size={17} strokeWidth={1.8} /><span>{label}</span></NavLink>)}</nav><div className="sidebar-spacer" /><div className="sidebar-profile"><span className={`profile-avatar ${role === 'lead' ? 'lead-avatar' : ''}`}>{role === 'lead' ? 'TL' : member?.name?.slice(0, 1).toUpperCase() ?? 'D'}</span><div className="profile-meta"><b>{role === 'lead' ? 'Team Lead view' : member?.name ?? 'Developer view'}</b><small>{role === 'lead' ? 'TEAM LEAD' : 'DEVELOPER'}</small></div></div>
  </aside>
}
function Topbar() {
  const { role, setRole } = useApp(); const location = useLocation(); const navigate = useNavigate()
  const label = useMemo(() => [...leadLinks, ...developerLinks].find((item) => item.to === location.pathname)?.label ?? 'Overview', [location.pathname])
  return <header className="topbar"><div className="crumb"><span>Workspace</span><span className="crumb-slash">/</span><b>{label}</b></div><div className="topbar-actions"><span className="view-only-topbar">VIEW MODE</span><span className="topbar-divider" /><button className="view-switch" onClick={() => { setRole(role === 'lead' ? 'developer' : 'lead'); navigate('/') }}><span className="view-switch-dot" />{role === 'lead' ? 'Team Lead' : 'Developer'}<ChevronDown size={13} /></button></div></header>
}
function BackendNotice() { return <div className="backend-note"><span className="note-icon"><ShieldAlert size={15} /></span><span><b>Viewing mode only.</b> This backend has no login or role authorization, so switching roles changes the UI view only.</span><a href="#backend-gaps" onClick={(event) => { event.preventDefault(); document.getElementById('backend-gaps')?.scrollIntoView({ behavior: 'smooth' }) }}>API limitations <ArrowUpRight size={13} /></a></div> }

function PageHeading({ eyebrow, title, subtitle, right }: { eyebrow?: string; title: string; subtitle?: string; right?: ReactNode }) { return <div className="page-heading"><div>{eyebrow && <div className="eyebrow">{eyebrow}</div>}<h1>{title}</h1>{subtitle && <p>{subtitle}</p>}</div>{right && <div className="heading-actions">{right}</div>}</div> }
function Panel({ children, className = '' }: { children: ReactNode; className?: string }) { return <section className={`panel ${className}`}>{children}</section> }
function PanelTitle({ title, hint, action }: { title: string; hint?: string; action?: ReactNode }) { return <div className="panel-title"><div><h2>{title}</h2>{hint && <small>{hint}</small>}</div>{action}</div> }
function EmptyState({ icon = <FileText size={20} />, title, text, action }: { icon?: ReactNode; title: string; text: string; action?: ReactNode }) { return <div className="empty-state"><div className="empty-icon">{icon}</div><b>{title}</b><p>{text}</p>{action}</div> }
function Loading({ label = 'Loading live data…' }: { label?: string }) { return <div className="loading-state" role="status"><div className="skeleton-block title-skeleton" /><div className="skeleton-block line-skeleton" /><div className="skeleton-block line-skeleton short-skeleton" /><span><LoaderCircle size={13} className="spin" />{label}</span></div> }
function useLoad<T>(url: string | null, deps: unknown[] = []): { data: T | null; loading: boolean; error: string | null; reload: () => void } {
  const [data, setData] = useState<T | null>(null); const [loading, setLoading] = useState(Boolean(url)); const [error, setError] = useState<string | null>(null); const [tick, setTick] = useState(0)
  useEffect(() => {
    let live = true; if (!url) { setLoading(false); setData(null); setError(null); return }
    setLoading(true); setError(null); api.get<T>(url).then(({ data: result }) => { if (live) setData(result) }).catch((reason) => { if (live) setError(apiMessage(reason)) }).finally(() => { if (live) setLoading(false) }); return () => { live = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [url, tick, ...deps])
  return { data, loading, error, reload: () => setTick((value) => value + 1) }
}
function ErrorCard({ text, retry }: { text: string; retry?: () => void }) { return <div className="error-card"><AlertCircle size={18} /><div><b>Couldn’t load this data</b><p>{text}</p></div>{retry && <button className="button button-light button-sm" onClick={retry}>Try again</button>}</div> }
function Metric({ label, value, detail, icon, tone = 'purple', delta }: { label: string; value: number | string | null; detail: string; icon: ReactNode; tone?: string; delta?: string }) { return <div className="metric-card"><div className="metric-top"><span>{label}</span><span className={`metric-icon ${tone}`}>{icon}</span></div><div className="metric-value">{value === null ? <span className="metric-na">N/A</span> : value}</div><div className="metric-detail">{delta && <span className="metric-delta">{delta}</span>}{detail}</div></div> }
function StatusPill({ status }: { status: string }) { const kind = status.toLowerCase().replaceAll('_', '-'); return <span className={`status-pill status-${kind}`}><span />{statusLabel(status)}</span> }

function Overview() {
  const { role, team, member } = useApp()
  return role === 'lead' ? <LeadOverview /> : <DeveloperOverview key={`${team?.id}-${member?.id}`} />
}
function LeadOverview() {
  const { team, teams } = useApp(); const id = team?.id
  const members = useLoad<Member[]>(id ? `/api/teams/${id}/members` : null, [id])
  const blockers = useLoad<Blocker[]>(id ? `/api/teams/${id}/blockers` : null, [id])
  const standups = useLoad<Standup[]>(id ? `/api/teams/${id}/standups/today` : null, [id])
  const error = members.error || blockers.error || standups.error
  const open = (blockers.data ?? []).filter((b) => b.status === 'ACTIVE' || b.status === 'UNRESOLVED').length
  const resolved = (blockers.data ?? []).filter((b) => b.status === 'RESOLVED').length
  const chart = useMemo(() => (blockers.data ?? []).reduce<{ name: string; blockers: number }[]>((acc, item) => { const key = statusLabel(item.status); const found = acc.find((row) => row.name === key); if (found) found.blockers += 1; else acc.push({ name: key, blockers: 1 }); return acc }, []), [blockers.data])
  const latest = [...(standups.data ?? [])].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)).slice(0, 4)
  return <><PageHeading eyebrow="TEAM PULSE · TODAY" title={`Good morning${team ? `, ${team.name}` : ''}.`} subtitle="Here’s what the backend is reporting for your team today." right={<span className="date-chip"><Clock3 size={15} />{new Date().toLocaleDateString('en', { weekday: 'long', month: 'short', day: 'numeric' })}</span>} />
    {!team && !teams.length ? <Panel><EmptyState icon={<Users size={22} />} title="Connect your first team" text="Create a team to begin loading live standups and blockers." action={<Link to="/teams" className="button button-primary"><Plus size={16} /> Create team</Link>} /></Panel> : !team ? <Panel><EmptyState title="Choose a team" text="Select a team from the sidebar to view its live activity." /></Panel> : error ? <ErrorCard text={error} retry={() => { members.reload(); blockers.reload(); standups.reload() }} /> : null}
    {team && <><div className="metric-grid"><Metric label="Developers" value={members.data?.length ?? (members.loading ? '…' : 0)} detail="Current team members" icon={<Users size={18} />} /><Metric label="Total blockers" value={blockers.loading ? '…' : blockers.data?.length ?? 0} detail="Blocker records returned" icon={<MessageSquareText size={18} />} tone="blue" /><Metric label="Open blockers" value={blockers.loading ? '…' : open} detail="Active or unresolved" icon={<ShieldAlert size={18} />} tone="amber" /><Metric label="Resolved blockers" value={blockers.loading ? '…' : resolved} detail="Reported as resolved" icon={<Check size={18} />} tone="green" /><Metric label="Tasks in progress" value={null} detail="No task API available" icon={<Boxes size={18} />} tone="blue" /><Metric label="Overdue tasks" value={null} detail="No task deadline API" icon={<Clock3 size={18} />} tone="rose" /></div>
      <div className="dashboard-grid"><Panel className="activity-panel"><PanelTitle title="Team activity" hint="Today’s standup submissions" action={<Link to="/standups" className="text-link">View all <ArrowRight size={14} /></Link>} />{standups.loading ? <Loading /> : standups.error ? <ErrorCard text={standups.error} retry={standups.reload} /> : latest.length ? <div className="activity-list">{latest.map((item) => { const person = members.data?.find((m) => m.id === item.memberId); return <div className="activity-row" key={item.id}><div className="activity-avatar">{person?.name?.slice(0, 1) ?? 'D'}</div><div className="activity-body"><b>{person?.name ?? `Member #${item.memberId}`} <span>submitted a standup</span></b><small>{item.today}</small></div><span className="activity-time">{new Date(item.submittedAt).toLocaleTimeString('en', { hour: 'numeric', minute: '2-digit' })}</span><StatusPill status={item.status} /></div> })}</div> : <EmptyState title="No standups yet today" text="Team updates will appear here as members submit them." />}</Panel><Panel className="chart-panel"><PanelTitle title="Blocker snapshot" hint="Current status from live blocker records" />{blockers.loading ? <Loading /> : blockers.error ? <ErrorCard text={blockers.error} retry={blockers.reload} /> : chart.length ? <div className="chart-wrap"><ResponsiveContainer width="100%" height={220}><AreaChart data={chart} margin={{ left: -25, right: 5, top: 12 }}><defs><linearGradient id="blocker-fill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#7868e8" stopOpacity={0.24} /><stop offset="95%" stopColor="#7868e8" stopOpacity={0} /></linearGradient></defs><CartesianGrid vertical={false} stroke="#edf0f5" /><XAxis dataKey="name" axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><YAxis allowDecimals={false} axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><Tooltip /><Area type="monotone" dataKey="blockers" stroke="#7868e8" strokeWidth={2.5} fill="url(#blocker-fill)" /></AreaChart></ResponsiveContainer></div> : <div className="chart-empty"><div className="chart-total">{blockers.data?.length ?? 0}<small>total blockers</small></div><p>No blocker records to chart yet.</p></div>}</Panel></div>
      <div className="bottom-grid"><Panel><PanelTitle title="Blocker focus" hint="Items needing team attention" action={<Link to="/workspace" className="text-link">Open workspace <ArrowRight size={14} /></Link>} />{blockers.loading ? <Loading /> : <BlockerList items={(blockers.data ?? []).filter((item) => item.status !== 'RESOLVED').slice(0, 3)} members={members.data ?? []} compact />}</Panel><Panel><PanelTitle title="Team coverage" hint="People in this workspace" action={<Link to="/teams" className="text-link">Manage team <ArrowRight size={14} /></Link>} />{members.loading ? <Loading /> : members.data?.length ? <div className="coverage"><div className="coverage-avatars">{members.data.slice(0, 6).map((m, i) => <span className={`mini-avatar av-${i % 5}`} key={m.id}>{m.name.slice(0, 1)}</span>)}{members.data.length > 6 && <span className="mini-avatar more-avatar">+{members.data.length - 6}</span>}</div><div className="coverage-copy"><b>{members.data.length} team member{members.data.length === 1 ? '' : 's'}</b><small>Connected to {team?.name}</small></div></div> : <EmptyState title="No developers yet" text="Add team members to start collecting updates." />}</Panel></div>
      <MissingInline id="backend-gaps" /></>}
  </>
}
function DeveloperOverview() {
  const { team, member } = useApp(); const mid = member?.id; const tid = team?.id
  const standups = useLoad<Standup[]>(mid && tid ? `/api/teams/${tid}/members/${mid}/standups` : null, [mid, tid])
  const blockers = useLoad<Blocker[]>(mid && tid ? `/api/teams/${tid}/members/${mid}/blockers` : null, [mid, tid])
  const todays = standups.data?.find((item) => item.standupDate === today(team?.timezone))
  return <><PageHeading eyebrow="YOUR WORKSPACE · TODAY" title={`Welcome${member ? ` back, ${member.name.split(' ')[0]}` : ' back'}.`} subtitle="A quick look at your updates and reported blockers." right={<span className="date-chip"><Clock3 size={15} />{new Date().toLocaleDateString('en', { weekday: 'long', month: 'short', day: 'numeric' })}</span>} />
    {!team || !member ? <Panel><EmptyState icon={<Users size={22} />} title="Choose your workspace" text="Select a team and developer identity from the sidebar to load your live records." /></Panel> : <><div className="metric-grid developer-metrics"><Metric label="Today's standup" value={standups.loading ? '…' : todays ? 'Submitted' : 'Due'} detail={todays ? `Submitted ${new Date(todays.submittedAt).toLocaleTimeString('en', { hour: 'numeric', minute: '2-digit' })}` : 'Submit your daily update'} icon={todays ? <Check size={18} /> : <FileText size={18} />} tone={todays ? 'green' : 'blue'} /><Metric label="Open blockers" value={blockers.loading ? '…' : blockers.data?.filter((b) => b.status !== 'RESOLVED').length ?? 0} detail="Reported by you" icon={<ShieldAlert size={18} />} tone="amber" /><Metric label="Tasks assigned" value={null} detail="No task API available" icon={<Boxes size={18} />} tone="purple" /><Metric label="Pending tasks" value={null} detail="No task status API" icon={<Clock3 size={18} />} tone="amber" /><Metric label="In-progress tasks" value={null} detail="No task status API" icon={<Activity size={18} />} tone="blue" /><Metric label="Resolved tasks" value={null} detail="No task status API" icon={<Check size={18} />} tone="green" /><Metric label="Recent updates" value={standups.loading ? '…' : standups.data?.length ?? 0} detail="Standup submissions on record" icon={<FileText size={18} />} tone="blue" /></div>
      {standups.error && <ErrorCard text={standups.error} retry={standups.reload} />}{blockers.error && <ErrorCard text={blockers.error} retry={blockers.reload} />}
      <div className="dashboard-grid"><Panel><PanelTitle title="Your latest standup" hint="Most recent update" action={<Link to="/my-standups" className="text-link">Open standups <ArrowRight size={14} /></Link>} />{standups.loading ? <Loading /> : todays ? <div className="standup-preview"><div className="preview-date"><span className="date-square">{new Date(`${todays.standupDate}T00:00:00`).getDate()}</span><span><b>{shortDate(todays.standupDate)}</b><small>Submitted at {new Date(todays.submittedAt).toLocaleTimeString('en', { hour: 'numeric', minute: '2-digit' })}</small></span><StatusPill status={todays.status} /></div><p><b>Yesterday</b>{todays.yesterday}</p><p><b>Today</b>{todays.today}</p>{todays.blockers && <p><b>Blockers</b>{todays.blockers}</p>}</div> : <EmptyState title="Your update is waiting" text="Submit today's standup to share what you worked on and what's next." action={<Link to="/my-standups" className="button button-primary"><Plus size={15} /> Submit standup</Link>} />}</Panel><Panel><PanelTitle title="Your blockers" hint="Current records from the backend" action={<Link to="/my-blockers" className="text-link">View all <ArrowRight size={14} /></Link>} />{blockers.loading ? <Loading /> : <BlockerList items={(blockers.data ?? []).slice(0, 3)} members={member ? [member] : []} compact />}</Panel></div><MissingInline id="backend-gaps" /></>}
  </>
}

function MissingInline({ id }: { id: string }) { return <div className="capability-note" id={id}><Sparkles size={15} /><div><b>Features awaiting backend support</b><p>Tasks and assignments, authentication and roles, AI analysis, comments, escalations, and notifications are not exposed by this backend. Dashboard totals show “N/A” where records are unavailable.</p></div><Link to="/tasks">Review gaps <ArrowRight size={13} /></Link></div> }
function ApiPending({ children }: { children: ReactNode }) { return <div className="api-pending"><span className="pending-dot" />API pending<span className="pending-copy">{children}</span></div> }
function DemoBadge() { return <span className="demo-badge"><Sparkles size={12} />DEMO · SAMPLE DATA</span> }
function ProposedRoutes({ title, routes }: { title: string; routes: string[] }) { return <Panel className="proposed-routes"><PanelTitle title={title} hint="Proposed in the new feature plan · not called by this frontend" /><div className="route-list">{routes.map((route) => <code key={route}>{route}</code>)}</div></Panel> }

function TaskFeature({ audience }: { audience: 'lead' | 'developer' }) {
  const isLead = audience === 'lead'
  const states = ['TODO', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED']
  const visibleTasks = isLead ? demoTasks : demoTasks.filter((task) => task.assignee === 'Alex Chen')
  return <><PageHeading eyebrow="PROPOSED FEATURE · API PENDING" title={isLead ? 'Task assignments' : 'My assigned tasks'} subtitle={isLead ? 'Plan team work, assign owners, and track delivery.' : 'Demo developer: Alex Chen · assigned work preview.'} right={isLead ? <button className="button button-primary" disabled title="Task creation API is not available"><Plus size={15} /> Create task</button> : undefined} />
    <div className="gap-banner"><span><Boxes size={18} /></span><div><b>These task records are sample data for reviewing the proposed workflow.</b><p>They are not returned by your backend and are not submitted or saved. Task actions stay disabled until the task API is available.</p></div><DemoBadge /></div>
    <div className="task-toolbar"><div className="filter-chips">{(isLead ? ['All members', 'All priorities', 'All statuses', 'Due date'] : ['All statuses', 'Due date']).map((item) => <button key={item} disabled title="Task API pending">{item}<ChevronDown size={12} /></button>)}</div>{isLead && <button className="button button-light button-sm" disabled><FileDown size={14} /> Export</button>}</div>
    <div className="task-board">{states.map((state) => { const items = visibleTasks.filter((task) => task.status === state); return <Panel className="task-column" key={state}><div className="task-column-title"><b>{statusLabel(state)}</b><span>{items.length}</span></div>{items.length ? <div className="demo-task-list">{items.map((task) => <DemoTaskCard key={task.id} task={task} />)}</div> : <div className="task-column-empty"><div className="empty-icon"><Boxes size={18} /></div><b>No sample tasks here</b><small>This lane has no records in the demo set.</small></div>}</Panel> })}</div>
    <div className="feature-preview-grid"><Panel><PanelTitle title={isLead ? 'Create and assign a task' : 'Task details and progress'} hint="Form preview · saving is disabled until APIs are implemented" />{isLead ? <div className="feature-form-grid"><Field label="Task title"><input disabled placeholder="e.g. Integrate the payment provider" /></Field><Field label="Assignee"><select disabled defaultValue=""><option value="">Select a sample member</option>{demoMembers.map((name) => <option key={name}>{name}</option>)}</select></Field><Field label="Priority"><select disabled defaultValue=""><option value="">Select priority</option></select></Field><Field label="Due date"><input disabled type="date" /></Field><Field label="Description"><textarea disabled rows={3} placeholder="Describe the task and expected outcome…" /></Field><div className="form-actions"><button className="button button-primary" disabled><Plus size={14} /> Create task · API pending</button></div></div> : <EmptyState icon={<FileText size={20} />} title={`${visibleTasks.length} sample task${visibleTasks.length === 1 ? '' : 's'} for Alex Chen`} text="These examples show the proposed task details, status, priority, and due date. They are not assignments from your backend." />}</Panel><ProposedRoutes title="Suggested task endpoints" routes={['POST /api/teams/{teamId}/tasks', 'GET /api/teams/{teamId}/tasks', 'GET /api/teams/{teamId}/members/{memberId}/tasks', 'PUT /api/tasks/{taskId}/assign', 'PUT /api/tasks/{taskId}/status', 'PUT /api/tasks/{taskId}', 'DELETE /api/tasks/{taskId}']} /></div>
  </>
}
function DemoTaskCard({ task }: { task: typeof demoTasks[number] }) { return <article className="demo-task-card"><div className="demo-task-card-top"><span>{task.id}</span><span className={`priority-tag priority-${task.priority.toLowerCase()}`}>{task.priority}</span></div><b>{task.title}</b><p>{task.description}</p><div className="demo-task-meta"><span>{task.assignee}</span><span>Due {shortDate(task.dueAt)}</span></div></article> }


function IntegrationsPage() {
  const { team } = useApp()
  const teamId = team?.id

  const repositories = useLoad<GitHubRepository[]>(
    teamId ? `/api/teams/${teamId}/github/repositories` : null,
    [teamId],
  )
  const { from, to } = useMemo(() => {
    const end = new Date()
    const start = new Date(end.getTime() - 7 * 24 * 60 * 60 * 1000)

    return {
      from: start.toISOString(),
      to: end.toISOString(),
    }
  }, [teamId])
  const activity = useLoad<GitHubActivityPage>(
    teamId
      ? `/api/teams/${teamId}/github/activity?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}&page=0&size=20`
      : null,
    [teamId],
  )
  const pullRequests = useLoad<{
    content: GitHubPullRequest[]
    totalElements: number
    totalPages: number
    number: number
    size: number
  }>(
    teamId
      ? `/api/teams/${teamId}/github/pull-requests?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}&page=0&size=20`
      : null,
    [teamId],
  )

  const reviews = useLoad<{
    content: GitHubReview[]
    totalElements: number
    totalPages: number
    number: number
    size: number
  }>(
    teamId
      ? `/api/teams/${teamId}/github/reviews?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}&page=0&size=20`
      : null,
    [teamId],
  )

  async function disconnectRepository(repo: GitHubRepository) {
    if (!teamId) return

    if (!window.confirm(`Disconnect ${repo.fullName}?`)) return

    try {
      await api.delete(
        `/api/teams/${teamId}/github/repositories/${repo.id}`,
      )
      repositories.reload()
    } catch (error) {
      window.alert(apiMessage(error))
    }
  }

  return (
    <>
      <PageHeading
        eyebrow="TEAM CONNECTIONS"
        title="Integrations"
        subtitle="Connect repository activity to your team's standups and work."
      />

      <div className="integration-grid">
        <Panel className="integration-card">
          <div className="integration-top">
            <span className="integration-icon github-icon">
              <GitBranch size={21} />
            </span>
            <span className="api-pending">
              <span className="pending-dot" />
              GitHub App
            </span>
          </div>

          <h2>GitHub</h2>
          <p>
            Connected repositories and their development activity
            for the selected team.
          </p>

          <div className="integration-capabilities">
            <span><Check size={14} /> Repository connections</span>
            <span><Check size={14} /> Developer username mapping</span>
            <span><Check size={14} /> Commit, PR and review tracking</span>
          </div>

          <PanelTitle
            title="Connected repositories"
            hint={`${repositories.data?.length ?? 0} active repositories`}
            action={
              <button
                className="text-link"
                onClick={repositories.reload}
                disabled={repositories.loading}
              >
                Refresh
              </button>
            }
          />

          {repositories.loading ? (
            <Loading label="Loading connected repositories..." />
          ) : repositories.error ? (
            <ErrorCard
              text={repositories.error}
              retry={repositories.reload}
            />
          ) : repositories.data?.length ? (
            <div className="demo-repo-list">
              {repositories.data.map((repo) => (
                <div className="demo-repo-row" key={repo.id}>
                  <span className="integration-icon github-icon">
                    <GitBranch size={15} />
                  </span>

                  <span>
                    <b>{repo.fullName}</b>
                    <small>
                      GitHub repository ID: {repo.githubRepoId}
                      {repo.lastSyncedAt
                        ? ` · Synced ${new Date(repo.lastSyncedAt).toLocaleString()}`
                        : ' · Not synced yet'}
                    </small>
                  </span>

                  <button
                    className="plain-action danger"
                    title={`Disconnect ${repo.fullName}`}
                    onClick={() => disconnectRepository(repo)}
                  >
                    <X size={15} />
                  </button>
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={<GitBranch size={20} />}
              title="No repositories connected"
              text="Connect a GitHub repository to start viewing your team's development activity."
            />
          )}

          <button
            className="button button-light"
            disabled={!teamId}
            title="Repository connection form will be added in the next step."
          >
            <GitBranch size={14} />
            Connect repository
          </button>
        </Panel>

        <Panel className="integration-safety">
          <PanelTitle
            title="Development activity"
            hint="Recent commits from connected repositories · last 7 days"
            action={
              <button
                className="text-link"
                onClick={activity.reload}
                disabled={activity.loading}
              >
                Refresh
              </button>
            }
          />

          {activity.loading ? (
            <Loading label="Loading GitHub activity..." />
          ) : activity.error ? (
            <ErrorCard text={activity.error} retry={activity.reload} />
          ) : activity.data?.content.length ? (
            <div className="demo-repo-list">
              {activity.data.content.map((item) => (
                <div className="demo-repo-row" key={item.id}>
                  <span className="integration-icon github-icon">
                    <GitBranch size={15} />
                  </span>

                  <span>
                    <b>{item.message}</b>
                    <small>
                      {item.authorUsername ?? 'Unknown developer'}
                      {' · '}
                      {item.repositoryName}
                      {' · '}
                      {new Date(item.committedAt).toLocaleString()}
                    </small>
                  </span>

                  {item.commitUrl && (
                    <a
                      className="text-link"
                      href={item.commitUrl}
                      target="_blank"
                      rel="noreferrer"
                    >
                      View
                    </a>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={<GitPullRequest size={20} />}
              title="No recent commits"
              text="No GitHub commits were found in the selected seven-day period."
            />
          )}

          <div className="context-note">
            GitHub activity provides context; it does not prove that a task is complete.
          </div>
        </Panel>

        <Panel className="integration-safety">
          <PanelTitle
            title="Pull Request Activity"
            hint="Recent pull requests · last 7 days"
            action={
              <button
                className="text-link"
                onClick={pullRequests.reload}
                disabled={pullRequests.loading}
              >
                Refresh
              </button>
            }
          />

          {pullRequests.loading ? (
            <Loading label="Loading pull requests..." />
          ) : pullRequests.error ? (
            <ErrorCard text={pullRequests.error} retry={pullRequests.reload} />
          ) : pullRequests.data?.content.length ? (
            <div className="demo-repo-list">
              {pullRequests.data.content.map((pr) => (
                <div className="demo-repo-row" key={pr.id}>
                  <span className="integration-icon github-icon">
                    <GitPullRequest size={15} />
                  </span>

                  <span>
                    <b>#{pr.prNumber} · {pr.title}</b>
                    <small>
                      {pr.authorUsername ?? 'Unknown developer'}
                      {' · '}
                      {pr.repositoryName}
                      {' · '}
                      {new Date(pr.githubCreatedAt).toLocaleString()}
                      {' · '}
                      {pr.merged ? 'Merged' : statusLabel(pr.state)}
                    </small>
                  </span>

                  <a
                    className="text-link"
                    href={pr.prUrl}
                    target="_blank"
                    rel="noreferrer"
                  >
                    View
                  </a>
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={<GitPullRequest size={20} />}
              title="No recent pull requests"
              text="No pull requests were found in the selected seven-day period."
            />
          )}
        </Panel>

        <Panel className="integration-safety">
          <PanelTitle
            title="Review Activity"
            hint="Recent pull request reviews · last 7 days"
            action={
              <button
                className="text-link"
                onClick={reviews.reload}
                disabled={reviews.loading}
              >
                Refresh
              </button>
            }
          />

          {reviews.loading ? (
            <Loading label="Loading reviews..." />
          ) : reviews.error ? (
            <ErrorCard text={reviews.error} retry={reviews.reload} />
          ) : reviews.data?.content.length ? (
            <div className="demo-repo-list">
              {reviews.data.content.map((review) => (
                <div className="demo-repo-row" key={review.id}>
                  <span className="integration-icon github-icon">
                    <MessageSquareText size={15} />
                  </span>
                  <span>
                    <b>PR #{review.prNumber} · {review.prTitle}</b>
                    <small>
                      {review.reviewerUsername ?? 'Unknown reviewer'}
                      {' · '}
                      {review.repositoryName}
                      {' · '}
                      {new Date(review.submittedAt).toLocaleString()}
                      {' · '}
                      {statusLabel(review.state)}
                    </small>
                  </span>
                  {review.reviewUrl && (
                    <a
                      className="text-link"
                      href={review.reviewUrl}
                      target="_blank"
                      rel="noreferrer"
                    >
                      View
                    </a>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={<MessageSquareText size={20} />}
              title="No recent reviews"
              text="No pull request reviews were found in the selected seven-day period."
            />
          )}
        </Panel>
      </div>
      <Panel className="integration-safety-notes">
        <PanelTitle
          title="Integration safeguards"
          hint="Security measures implemented in the backend"
        />
        <div className="safety-list">
          <div>
            <ShieldAlert size={16} />
            <span>
              <b>Verify webhook signatures</b>
              <small>Reject events that do not come from the connected GitHub app.</small>
            </span>
          </div>
          <div>
            <Check size={16} />
            <span>
              <b>Use least-privilege access</b>
              <small>Use GitHub App installation tokens for repository access.</small>
            </span>
          </div>
          <div>
            <GitPullRequest size={16} />
            <span>
              <b>Process events asynchronously</b>
              <small>Webhook events are queued for background synchronization.</small>
            </span>
          </div>
        </div>
      </Panel>
    </>
  )
}


function TeamManagement() {
  const { teams, team, setTeam, refreshTeams, notify } = useApp(); const [tab, setTab] = useState<'teams' | 'members' | 'leave'>('teams'); const [loading, setLoading] = useState(false)
  const [teamForm, setTeamForm] = useState<TeamPayload>({ name: '', timezone: 'Asia/Kolkata', deadline: '09:30:00' })
  const [memberForm, setMemberForm] = useState<MemberPayload>({ name: '', email: '', slackUserId: '' })
  const [members, setMembers] = useState<Member[]>([]); const [membersLoading, setMembersLoading] = useState(false); const [editTeam, setEditTeam] = useState<Team | null>(null); const [editMember, setEditMember] = useState<Member | null>(null)
  const loadMembers = async () => { if (!team) { setMembers([]); return }; setMembersLoading(true); try { const { data } = await api.get<Member[]>(`/api/teams/${team.id}/members`); setMembers(data) } catch (error) { notify(apiMessage(error), 'error') } finally { setMembersLoading(false) } }
  useEffect(() => { loadMembers() }, [team?.id])
  async function submitTeam(e: FormEvent) {
    e.preventDefault(); setLoading(true); try {
      if (editTeam) { const { data } = await api.put<Team>(`/api/teams/${editTeam.id}`, { name: teamForm.name, timezone: teamForm.timezone, deadline: teamForm.deadline }); setTeam(data); notify('Team settings updated.') }
      else { const { data } = await api.post<Team>('/api/teams', teamForm); await refreshTeams(); setTeam(data); notify('Team created.') }
      setEditTeam(null); setTeamForm({ name: '', timezone: 'Asia/Kolkata', deadline: '09:30:00' })
    } catch (error) { notify(apiMessage(error), 'error') } finally { setLoading(false) }
  }
  async function deleteTeam(item: Team) { if (!window.confirm(`Delete “${item.name}”? This cannot be undone.`)) return; try { await api.delete(`/api/teams/${item.id}`); await refreshTeams(); notify('Team deleted.') } catch (error) { notify(apiMessage(error), 'error') } }
  async function submitMember(e: FormEvent) {
    e.preventDefault(); if (!team) { notify('Select a team first.', 'error'); return }; setLoading(true); try {
      if (editMember) await api.put(`/api/teams/${team.id}/members/${editMember.id}`, memberForm); else await api.post(`/api/teams/${team.id}/members`, memberForm)
      setMemberForm({ name: '', email: '', slackUserId: '' }); setEditMember(null); await loadMembers(); notify(editMember ? 'Member updated.' : 'Member added.')
    } catch (error) { notify(apiMessage(error), 'error') } finally { setLoading(false) }
  }
  async function deleteMember(item: Member) { if (!team || !window.confirm(`Remove ${item.name} from ${team.name}?`)) return; try { await api.delete(`/api/teams/${team.id}/members/${item.id}`); await loadMembers(); notify('Member removed.') } catch (error) { notify(apiMessage(error), 'error') } }
  const startEditTeam = async (item: Team) => {
    try {
      const { data } = await api.get<Team>(`/api/teams/${item.id}`)
      setEditTeam(data)
      setTeamForm({ name: data.name, timezone: data.timezone, deadline: data.deadline })
    } catch (error) { notify(apiMessage(error), 'error') }
  }
  const startEditMember = async (item: Member) => {
    if (!team) return
    try {
      const { data } = await api.get<Member>(`/api/teams/${team.id}/members/${item.id}`)
      setEditMember(data)
      setMemberForm({ name: data.name, email: data.email, slackUserId: data.slackUserId ?? '' })
    } catch (error) { notify(apiMessage(error), 'error') }
  }
  return <><PageHeading eyebrow="WORKSPACE SETTINGS" title="Team management" subtitle="Manage workspaces, people, and upcoming leave tools." /><div className="tabs"><button className={tab === 'teams' ? 'selected' : ''} onClick={() => setTab('teams')}><Users size={15} />Teams <span>{teams.length}</span></button><button className={tab === 'members' ? 'selected' : ''} onClick={() => setTab('members')}><Code2 size={15} />Team members <span>{members.length}</span></button><button className={tab === 'leave' ? 'selected' : ''} onClick={() => setTab('leave')}><CalendarDays size={15} />Leave <span className="api-tab-label">API pending</span></button></div>
    {tab === 'leave' ? <LeaveManagement teamName={team?.name} /> : tab === 'teams' ? <><div className="management-grid"><Panel><PanelTitle title={editTeam ? 'Edit team' : 'Create a team'} hint="Required fields mirror the backend request." /><form className="form-stack" onSubmit={submitTeam}><Field label="Team name"><input required value={teamForm.name} onChange={(e) => setTeamForm({ ...teamForm, name: e.target.value })} placeholder="Platform Engineering" /></Field><Field label="Team timezone"><input required value={teamForm.timezone} onChange={(e) => setTeamForm({ ...teamForm, timezone: e.target.value })} placeholder="Asia/Kolkata" /></Field><Field label="Daily standup deadline"><input required type="time" value={teamForm.deadline.slice(0, 5)} onChange={(e) => setTeamForm({ ...teamForm, deadline: `${e.target.value}:00` })} /></Field><div className="form-actions">{editTeam && <button type="button" className="button button-light" onClick={() => { setEditTeam(null); setTeamForm({ name: '', timezone: 'Asia/Kolkata', deadline: '09:30:00' }) }}>Cancel</button>}<button disabled={loading} className="button button-primary">{loading ? <LoaderCircle size={15} className="spin" /> : <Plus size={15} />}{editTeam ? 'Save changes' : 'Create team'}</button></div></form></Panel><Panel className="list-panel"><PanelTitle title="Your teams" hint={`${teams.length} workspace${teams.length === 1 ? '' : 's'}`} />{teams.map((item) => <div className={`team-row ${team?.id === item.id ? 'current' : ''}`} key={item.id}><button className="team-row-main" onClick={() => setTeam(item)}><span className="team-mark">{item.name.slice(0, 1)}</span><span><b>{item.name}</b><small>{item.timezone} · deadline {item.deadline.slice(0, 5)}</small></span>{team?.id === item.id && <span className="current-tag">CURRENT</span>}</button><button className="plain-action" title="Edit team" onClick={() => startEditTeam(item)}><Settings2 size={15} /></button><button className="plain-action danger" title="Delete team" onClick={() => deleteTeam(item)}><X size={15} /></button></div>)}{!teams.length && <EmptyState title="No teams yet" text="Create your first team using the form." />}</Panel></div><SlackSettings /></>
      : <div className="management-grid"><Panel><PanelTitle title={editMember ? 'Edit team member' : 'Add a developer'} hint={team ? `Adding to ${team.name}` : 'Select a team from the sidebar first.'} /><form className="form-stack" onSubmit={submitMember}><Field label="Full name"><input required value={memberForm.name} onChange={(e) => setMemberForm({ ...memberForm, name: e.target.value })} placeholder="Alex Morgan" /></Field><Field label="Email address"><input required type="email" value={memberForm.email} onChange={(e) => setMemberForm({ ...memberForm, email: e.target.value })} placeholder="alex@company.com" /></Field><Field label="Slack user ID (optional)"><input value={memberForm.slackUserId ?? ''} onChange={(e) => setMemberForm({ ...memberForm, slackUserId: e.target.value })} placeholder="U012ABC34" /></Field><div className="role-support-note"><ShieldAlert size={15} /><span>The backend has no role field or role-management API. Team members are not assigned a Lead or Developer role here.</span></div><div className="form-actions">{editMember && <button type="button" className="button button-light" onClick={() => { setEditMember(null); setMemberForm({ name: '', email: '', slackUserId: '' }) }}>Cancel</button>}<button disabled={loading || !team} className="button button-primary">{loading ? <LoaderCircle size={15} className="spin" /> : <Plus size={15} />}{editMember ? 'Save changes' : 'Add developer'}</button></div></form></Panel><Panel className="list-panel"><PanelTitle title={team ? `${team.name} members` : 'Team members'} hint={team ? `${members.length} people` : 'Select a team first'} />{membersLoading ? <Loading /> : members.map((item, i) => <div className="member-row" key={item.id}><span className={`mini-avatar av-${i % 5}`}>{item.name.slice(0, 1)}</span><div className="member-row-info"><b>{item.name}</b><small>{item.email}</small></div><button className="plain-action" title="Edit member" onClick={() => startEditMember(item)}><Settings2 size={15} /></button><button className="plain-action danger" title="Remove member" onClick={() => deleteMember(item)}><X size={15} /></button></div>)}{!membersLoading && !members.length && <EmptyState title="No team members yet" text="Add developers using the form." />}</Panel></div>}
  </>
}
function LeaveManagement({ teamName }: { teamName?: string }) {
  return <><div className="gap-banner"><span><CalendarDays size={18} /></span><div><b>Leave records below are examples for reviewing the proposed feature.</b><p>They are separate from your backend team/member data. Leave actions remain disabled until leave APIs exist.</p></div><DemoBadge /></div><div className="management-grid"><Panel><PanelTitle title="Record approved leave" hint={teamName ? `Preview for ${teamName}` : 'Sample form preview'} /><div className="feature-form-grid"><Field label="Team member"><select disabled defaultValue=""><option value="">Select a sample member</option>{demoMembers.map((member) => <option value={member} key={member}>{member}</option>)}</select></Field><Field label="First day"><input disabled type="date" /></Field><Field label="Last day"><input disabled type="date" /></Field><Field label="Reason (optional)"><input disabled placeholder="Optional note" /></Field><div className="form-actions"><button className="button button-primary" disabled><CalendarDays size={14} /> Save leave · API pending</button></div></div></Panel><Panel><div className="panel-title"><div><h2>Sample leave calendar</h2><small>Fictional examples · not leave records from the backend</small></div><DemoBadge /></div><div className="demo-leave-list">{demoLeave.map((record) => <div className="demo-leave-row" key={record.id}><span className="leave-date-icon"><CalendarDays size={16} /></span><div><b>{record.member}</b><small>{shortDate(record.startDate)}{record.endDate !== record.startDate ? ` – ${shortDate(record.endDate)}` : ''} · {record.note}</small></div><span className={`leave-status leave-${record.status.toLowerCase()}`}>{record.status}</span></div>)}</div></Panel></div><ProposedRoutes title="Backend gap" routes={['No create, view, edit, cancel, or leave-aware reminder/digest endpoints were found. The feature plan does not prescribe route names.']} /></>
}

type SlackChannel = { id: string; name: string }

function SlackSettings() {
  const { team, notify } = useApp()
  const id = team?.id

  const channels = useLoad<SlackChannel[]>(
    id ? `/api/teams/${id}/slack/channels` : null,
    [id],
  )

  const [channelId, setChannelId] = useState('')
  const [savingChannel, setSavingChannel] = useState(false)
  const [sendingTest, setSendingTest] = useState(false)

  useEffect(() => {
    if (channels.data?.length) {
      setChannelId((current) =>
        channels.data?.some((channel) => channel.id === current)
          ? current
          : channels.data?.[0]?.id ?? '',
      )
    } else {
      setChannelId('')
    }
  }, [channels.data])

  async function saveChannel() {
    if (!team || !channelId) return

    setSavingChannel(true)
    try {
      await api.put(
        `/api/teams/${team.id}/slack/channel`,
        null,
        { params: { channelId } },
      )
      notify('Bot joined and Slack channel connected.')
    } catch (error) {
      notify(apiMessage(error), 'error')
    } finally {
      setSavingChannel(false)
    }
  }

  async function sendTestMessage() {
    if (!team) return

    setSendingTest(true)
    try {
      await api.post(`/api/teams/${team.id}/slack/test-message`)
      notify(`Test message sent for team ${team.name}.`)
    } catch (error) {
      notify(apiMessage(error), 'error')
    } finally {
      setSendingTest(false)
    }
  }

  const connect = () => {
    if (team) {
      window.open(
        `${api.defaults.baseURL}/api/teams/${team.id}/slack/connect`,
        '_blank',
        'noopener,noreferrer',
      )
    }
  }

  return (
    <Panel className="slack-settings">
      <PanelTitle
        title="Slack connection"
        hint={
          team
            ? `Configure notifications for ${team.name}`
            : 'Select a team to configure Slack.'
        }
        action={
          <button
            className="button button-light button-sm"
            disabled={!team || savingChannel || sendingTest}
            onClick={connect}
          >
            <ArrowUpRight size={14} /> Connect workspace
          </button>
        }
      />

      {channels.loading ? (
        <Loading label="Checking Slack connection…" />
      ) : (
        <>
          <div className="slack-config-row">
            <div className="slack-config-info">
              <span className="slack-mark">#</span>
              <span>
                <b>
                  {channels.error
                    ? 'Workspace not connected'
                    : 'Workspace connected'}
                </b>
                <small>
                  {channels.error
                    ? 'Connect Slack to load channel choices.'
                    : `${channels.data?.length ?? 0} available channels`}
                </small>
              </span>
            </div>

            {channels.error ? (
              <button
                className="button button-primary button-sm"
                disabled={!team || savingChannel || sendingTest}
                onClick={connect}
              >
                Connect Slack
              </button>
            ) : (
              <div className="slack-channel-controls">
                <select
                  value={channelId}
                  onChange={(event) => setChannelId(event.target.value)}
                  aria-label="Slack channel"
                  disabled={savingChannel || sendingTest || !team}
                >
                  {channels.data?.map((channel) => (
                    <option value={channel.id} key={channel.id}>
                      #{channel.name}
                    </option>
                  ))}
                </select>

                <button
                  className="button button-light button-sm"
                  disabled={savingChannel || sendingTest || !team || !channelId}
                  onClick={saveChannel}
                >
                  {savingChannel ? 'Saving…' : 'Connect channel'}
                </button>

                <button
                  className="button button-primary button-sm"
                  disabled={savingChannel || sendingTest || !team || !channelId}
                  onClick={sendTestMessage}
                  title="Send a test message to this team's saved Slack channel"
                >
                  {sendingTest ? 'Sending…' : 'Send test message'}
                </button>
              </div>
            )}
          </div>
        </>
      )}
    </Panel>
  )
}

function Field({ label, children }: { label: string; children: ReactNode }) { return <label className="field"><span>{label}</span>{children}</label> }

function Standups() {
  const { team, notify } = useApp()

  const [verifications, setVerifications] = useState<Record<number, GitHubClaimVerification>>({})
  const [verifyingId, setVerifyingId] = useState<number | null>(null)

  async function verifyClaim(standupId: number) {
    if (!team) return

    setVerifyingId(standupId)

    try {
      const { data } = await api.get<GitHubClaimVerification>(
        `/api/teams/${team.id}/standups/${standupId}/verification`
      )

      setVerifications((previous) => ({
        ...previous,
        [standupId]: data,
      }))
    } catch (error) {
      notify(apiMessage(error), 'error')
    } finally {
      setVerifyingId(null)
    }
  }
  const [from, setFrom] = useState(today()); const [to, setTo] = useState(today()); const [mode, setMode] = useState<'today' | 'range'>('today')
  const url = team ? mode === 'today' ? `/api/teams/${team.id}/standups/today` : `/api/teams/${team.id}/standups?from=${from}&to=${to}` : null
  const { data, loading, error, reload } = useLoad<Standup[]>(url, [team?.id, from, to, mode]); const members = useLoad<Member[]>(team ? `/api/teams/${team.id}/members` : null, [team?.id])
  const [query, setQuery] = useState(''); const results = (data ?? []).filter((item) => { const name = members.data?.find((m) => m.id === item.memberId)?.name ?? ''; return `${name} ${item.today} ${item.yesterday} ${item.blockers ?? ''}`.toLowerCase().includes(query.toLowerCase()) })
  return <><PageHeading eyebrow="TEAM UPDATES" title="Standup monitoring" subtitle="Review the updates your team has shared with the backend." right={<button className="button button-light" onClick={reload}><Activity size={15} /> Refresh</button>} /><Panel><div className="standup-toolbar"><div className="segmented"><button className={mode === 'today' ? 'active' : ''} onClick={() => setMode('today')}>Today</button><button className={mode === 'range' ? 'active' : ''} onClick={() => setMode('range')}>Date range</button></div>{mode === 'range' && <div className="date-range"><input aria-label="From date" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /><span>to</span><input aria-label="To date" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></div>}<div className="table-search"><Search size={14} /><input placeholder="Filter standups" value={query} onChange={(e) => setQuery(e.target.value)} /></div></div>
    {loading ? <Loading /> : error ? <ErrorCard text={error} retry={reload} /> : results.length ? <>
  <div className="table-scroll"><table><thead><tr><th>Developer</th><th>Date</th><th>Yesterday</th><th>Today</th><th>Blockers</th>
      <th>Status</th>
      <th>Claim verification</th></tr></thead><tbody>{results.map((item) => {
        const person = members.data?.find((m) => m.id === item.memberId); return <tr key={item.id}><td><span className="table-person"><span className="mini-avatar av-1">{person?.name.slice(0, 1) ?? 'D'}</span><b>{person?.name ?? `Member #${item.memberId}`}</b></span></td><td>{shortDate(item.standupDate)}</td><td className="cell-copy">{item.yesterday}</td><td className="cell-copy">{item.today}</td><td className="cell-copy">{item.blockers || <span className="muted">None reported</span>}</td><td><StatusPill status={item.status} /></td><td>
          <button
            className="button button-light button-sm"
            type="button"
            disabled={verifyingId === item.id}
            onClick={() => verifyClaim(item.id)}
          >
            {verifyingId === item.id ? 'Verifying…' : 'Verify claim'}
          </button>
        </td></tr>
      })}</tbody></table></div>

      {Object.values(verifications).map((verification) => (
        <div className="panel" key={verification.standupId} style={{ marginTop: 16 }}>
          <h3>Claim Verification — Standup #{verification.standupId}</h3>
      
          <p>
            <strong>Status: </strong>
            <StatusPill status={verification.status} />
          </p>
      
          <p>{verification.explanation}</p>
      
          <p>
            <strong>Matching terms: </strong>
            {verification.matchingTerms.length
              ? verification.matchingTerms.join(', ')
              : 'None'}
          </p>
      
          <h4>Matching Commits ({verification.evidence.length})</h4>
          {verification.evidence.length ? (
            <ul>
              {verification.evidence.map((commit) => (
                <li key={commit.commitSha}>
                  <a href={commit.commitUrl} target="_blank" rel="noreferrer">
                    {commit.message}
                  </a>
                </li>
              ))}
            </ul>
          ) : <p>No matching commits found.</p>}
      
          <h4>Pull Requests ({verification.pullRequestEvidence.length})</h4>
          {verification.pullRequestEvidence.length ? (
            <ul>
              {verification.pullRequestEvidence.map((pr) => (
                <li key={pr.prNumber}>
                  <a href={pr.prUrl} target="_blank" rel="noreferrer">
                    #{pr.prNumber} — {pr.title}
                  </a>
                  {' '}({pr.merged ? 'Merged' : pr.state})
                </li>
              ))}
            </ul>
          ) : <p>No matching pull requests found.</p>}
      
          <h4>Reviews ({verification.reviewEvidence.length})</h4>
          {verification.reviewEvidence.length ? (
            <ul>
              {verification.reviewEvidence.map((review, index) => (
                <li key={`${review.prNumber}-${review.reviewerUsername}-${index}`}>
                  <a href={review.reviewUrl} target="_blank" rel="noreferrer">
                    PR #{review.prNumber} — {review.reviewerUsername}: {review.state}
                  </a>
                </li>
              ))}
            </ul>
          ) : <p>No matching reviews found.</p>}
        </div>
            ))}
            </>
            : <EmptyState title={query ? 'No matching standups' : 'No standups in this period'} text={query ? 'Try a different search term.' : 'Standup submissions will appear here when they are received.'} />}
  </Panel></>
}

function MyStandups() {
  const { team, member, notify } = useApp(); const url = team && member ? `/api/teams/${team.id}/members/${member.id}/standups` : null
  const { data, loading, error, reload } = useLoad<Standup[]>(url, [team?.id, member?.id]); const alreadyToday = data?.some((item) => item.standupDate === today(team?.timezone))
  const [form, setForm] = useState({ yesterday: '', today: '', blockers: '' }); const [saving, setSaving] = useState(false)
  async function submit(e: FormEvent) { e.preventDefault(); if (!team || !member) return; setSaving(true); try { await api.post(`/api/teams/${team.id}/standups`, { memberId: member.id, yesterday: form.yesterday, today: form.today, blockers: form.blockers || null }); setForm({ yesterday: '', today: '', blockers: '' }); reload(); notify('Standup submitted successfully.') } catch (reason) { notify(apiMessage(reason), 'error') } finally { setSaving(false) } }
  return <><PageHeading eyebrow="YOUR DAILY UPDATE" title="My standups" subtitle="Share yesterday’s progress and what you plan to work on today." /><div className="management-grid standup-edit-grid"><Panel><PanelTitle title="Today's update" hint={alreadyToday ? 'Already submitted for today' : 'A new submission is available each day.'} />{alreadyToday ? <div className="submitted-banner"><span><Check size={18} /></span><div><b>You’re all caught up.</b><small>Your backend record for today is already in your standup history.</small></div></div> : <form className="form-stack" onSubmit={submit}><Field label="What did you work on yesterday?"><textarea required rows={3} value={form.yesterday} onChange={(e) => setForm({ ...form, yesterday: e.target.value })} placeholder="Share completed work…" /></Field><Field label="What are you working on today?"><textarea required rows={3} value={form.today} onChange={(e) => setForm({ ...form, today: e.target.value })} placeholder="Share your plan…" /></Field><Field label="Any blockers? (optional)"><textarea rows={3} value={form.blockers} onChange={(e) => setForm({ ...form, blockers: e.target.value })} placeholder="Describe anything slowing you down…" /></Field><p className="field-footnote">Standup timing and blocker record processing are handled by the backend.</p><button disabled={saving || !team || !member} className="button button-primary submit-button">{saving ? <LoaderCircle size={16} className="spin" /> : <ArrowRight size={16} />}{saving ? 'Submitting…' : 'Submit standup'}</button></form>}</Panel><Panel><PanelTitle title="Submission history" hint="Most recent first" />{loading ? <Loading /> : error ? <ErrorCard text={error} retry={reload} /> : data?.length ? <div className="history-list">{data.map((item) => <div className="history-row" key={item.id}><span className="date-square small-date">{new Date(`${item.standupDate}T00:00:00`).getDate()}</span><div className="history-main"><b>{shortDate(item.standupDate)}</b><small>{item.today}</small></div><StatusPill status={item.status} /></div>)}</div> : <EmptyState title="No submissions yet" text="Your standup history will appear here." />}</Panel></div></>
}

function BlockerWorkspace() {
  const { role, team, member } = useApp(); const id = team?.id
  const url = role === 'lead' ? id ? `/api/teams/${id}/blockers` : null : id && member ? `/api/teams/${id}/members/${member.id}/blockers` : null
  const { data, loading, error, reload } = useLoad<Blocker[]>(url, [role, id, member?.id]); const members = useLoad<Member[]>(id ? `/api/teams/${id}/members` : null, [id])
  const [filter, setFilter] = useState('ALL'); const [query, setQuery] = useState('')
  const list = (data ?? []).filter((b) => (filter === 'ALL' || b.status === filter) && `${b.description} ${members.data?.find((m) => m.id === b.memberId)?.name ?? ''}`.toLowerCase().includes(query.toLowerCase()))
  return <><PageHeading eyebrow="COLLABORATION" title="Blocker workspace" subtitle={role === 'lead' ? 'A team-wide view of the blockers reported in standups.' : 'Blockers reported by the selected developer.'} right={<button className="button button-light" onClick={reload}><Activity size={15} /> Refresh</button>} /><div className="workspace-intro"><span className="workspace-intro-icon"><ShieldAlert size={20} /></span><div><b>Blocker records from your backend</b><p>This backend tracks blocker descriptions and recurrence. Assignment, AI analysis, comments, progress updates, escalations, and resolution actions are not available in its API.</p></div><span className="read-only-badge">READ ONLY</span></div><BlockerActionsPreview role={role} /><Panel><div className="blocker-toolbar"><div className="filter-chips">{['ALL', 'ACTIVE', 'UNRESOLVED', 'RESOLVED'].map((item) => <button key={item} className={filter === item ? 'chosen' : ''} onClick={() => setFilter(item)}>{item === 'ALL' ? 'All blockers' : statusLabel(item)}</button>)}</div><div className="table-search"><Search size={14} /><input placeholder="Search blockers" value={query} onChange={(e) => setQuery(e.target.value)} /></div></div>{loading ? <Loading /> : error ? <ErrorCard text={error} retry={reload} /> : <BlockerList items={list} members={members.data ?? []} />}</Panel></>
}
function BlockerActionsPreview({ role }: { role: Role | null }) {
  return <><Panel className="blocker-actions-preview"><div className="blocker-actions-heading"><div><h2>{role === 'lead' ? 'Assignment & resolution controls' : 'Work on an assigned blocker'}</h2><small>Planned workflow preview · actions are disabled until blocker APIs exist</small></div><ApiPending>Blocker APIs</ApiPending></div><div className="feature-form-grid blocker-fields"><Field label={role === 'lead' ? 'Assign to developer' : 'Status'}><select disabled defaultValue=""><option value="">{role === 'lead' ? 'Choose an owner' : 'Choose status'}</option></select></Field><Field label="Due date"><input disabled type="date" /></Field>{role === 'lead' ? <Field label="Priority"><select disabled defaultValue=""><option value="">Choose priority</option></select></Field> : <Field label="Resolution details"><input disabled placeholder="Describe the resolution" /></Field>}<div className="form-actions"><button className="button button-light" disabled><MessageSquareText size={14} /> Add comment · API pending</button><button className="button button-primary" disabled>{role === 'lead' ? 'Assign blocker' : 'Update blocker'} · API pending</button></div></div><div className="planned-route-line">Proposed routes: <code>PUT /api/teams/{'{teamId}'}/blockers/{'{blockerId}'}/assign</code><code>PUT /api/teams/{'{teamId}'}/blockers/{'{blockerId}'}/status</code><code>POST /api/teams/{'{teamId}'}/blockers/{'{blockerId}'}/comments</code><code>GET /api/teams/{'{teamId}'}/blockers/{'{blockerId}'}/history</code></div></Panel><DemoBlockerPanel role={role} /></>
}
function DemoBlockerPanel({ role }: { role: Role | null }) { const records = role === 'developer' ? demoBlockers.filter((blocker) => blocker.assignedTo === 'Alex Chen') : demoBlockers; return <Panel className="demo-blocker-panel"><div className="panel-title"><div><h2>Sample blocker assignments</h2><small>Separate demo records · not mixed with live blocker responses</small></div><DemoBadge /></div><div className="demo-blocker-list">{records.map((blocker) => <div className="demo-blocker-row" key={blocker.id}><span className="blocker-symbol"><ShieldAlert size={16} /></span><div className="demo-blocker-body"><div className="blocker-title-row"><b>{blocker.title}</b><StatusPill status={blocker.status} /></div><small>{blocker.description}</small><div className="demo-task-meta"><span>Reported by {blocker.reportedBy}</span><span>Assigned to {blocker.assignedTo}</span><span>{blocker.updates} sample updates</span><span>Due {shortDate(blocker.dueAt)}</span></div></div></div>)}</div></Panel> }
function MyBlockers() {
  const { team, member } = useApp(); const { data, loading, error, reload } = useLoad<Blocker[]>(team && member ? `/api/teams/${team.id}/members/${member.id}/blockers` : null, [team?.id, member?.id])
  return <><PageHeading eyebrow="YOUR REPORTED BLOCKERS" title="My blockers" subtitle="Blockers found in your standup submissions." right={<button className="button button-light" onClick={reload}><Activity size={15} /> Refresh</button>} /><Panel><div className="read-only-bar"><ShieldAlert size={16} /><span>These records are managed by the backend when standups are submitted. This API does not support editing or resolving them.</span></div>{loading ? <Loading /> : error ? <ErrorCard text={error} retry={reload} /> : <BlockerList items={data ?? []} members={member ? [member] : []} />}</Panel></>
}
function BlockerList({ items, members, compact = false }: { items: Blocker[]; members: Member[]; compact?: boolean }) {
  if (!items.length) return <EmptyState icon={<Check size={20} />} title="Nothing to track here" text="New blocker records will appear after a standup reports one." />
  return <div className={`blocker-list ${compact ? 'compact' : ''}`}>{items.map((item) => { const person = members.find((m) => m.id === item.memberId); return <article className="blocker-item" key={item.id}><div className="blocker-symbol"><ShieldAlert size={17} /></div><div className="blocker-content"><div className="blocker-title-row"><b>{item.description}</b><StatusPill status={item.status} /></div><div className="blocker-meta"><span>{person?.name ?? `Member #${item.memberId}`}</span><span className="meta-dot" /><span>First reported {timeAgo(item.firstReportedAt)}</span><span className="meta-dot" /><span>{item.consecutiveDays} consecutive day{item.consecutiveDays === 1 ? '' : 's'}</span></div>{!compact && <div className="blocker-footer"><span>Last updated {timeAgo(item.lastReportedAt)}</span><span>Standup #{item.standupId}</span></div>}</div></article> })}</div>
}

function Analytics() {
  const { team } = useApp(); const tid = team?.id; const blockers = useLoad<Blocker[]>(tid ? `/api/teams/${tid}/blockers` : null, [tid]); const members = useLoad<Member[]>(tid ? `/api/teams/${tid}/members` : null, [tid])
  const [from, setFrom] = useState(() => { const d = new Date(); d.setDate(d.getDate() - 13); return d.toISOString().slice(0, 10) }); const [to, setTo] = useState(today())
  const standups = useLoad<Standup[]>(tid ? `/api/teams/${tid}/standups?from=${from}&to=${to}` : null, [tid, from, to])
  const chart = useMemo(() => { const grouped = new Map<string, { day: string; onTime: number; late: number }>(); for (const item of standups.data ?? []) { const day = grouped.get(item.standupDate) ?? { day: item.standupDate.slice(5), onTime: 0, late: 0 }; item.status === 'ON_TIME' ? day.onTime++ : day.late++; grouped.set(item.standupDate, day) }; return [...grouped.values()] }, [standups.data])
  return <><PageHeading eyebrow="LIVE REPORTING" title="Analytics" subtitle="A view built from the standup and blocker records this backend actually provides." right={<div className="date-range"><input aria-label="From date" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /><span>to</span><input aria-label="To date" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></div>} />
    <div className="metric-grid"><Metric label="Team members" value={members.loading ? '…' : members.data?.length ?? 0} detail="Current members" icon={<Users size={18} />} /><Metric label="Standups in period" value={standups.loading ? '…' : standups.data?.length ?? 0} detail={`${shortDate(from)} – ${shortDate(to)}`} icon={<FileText size={18} />} tone="blue" /><Metric label="Blockers in records" value={blockers.loading ? '…' : blockers.data?.length ?? 0} detail="Current blocker data" icon={<ShieldAlert size={18} />} tone="amber" /><Metric label="Task completion" value={null} detail="No task analytics API" icon={<Boxes size={18} />} tone="green" /></div>
    <Panel className="analytics-panel"><PanelTitle title="Standup submissions" hint="Count of actual submissions by reported status and date" />{standups.loading ? <Loading /> : standups.error ? <ErrorCard text={standups.error} retry={standups.reload} /> : chart.length ? <div className="large-chart"><ResponsiveContainer width="100%" height={285}><AreaChart data={chart} margin={{ left: -20, right: 10, top: 15 }}><defs><linearGradient id="on-time-fill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#46b990" stopOpacity={0.2} /><stop offset="95%" stopColor="#46b990" stopOpacity={0} /></linearGradient></defs><CartesianGrid vertical={false} stroke="#edf0f5" /><XAxis dataKey="day" axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><YAxis allowDecimals={false} axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><Tooltip /><Area type="monotone" dataKey="onTime" name="On time" stroke="#46b990" strokeWidth={2.5} fill="url(#on-time-fill)" /><Area type="monotone" dataKey="late" name="Late" stroke="#f1a34f" strokeWidth={2.5} fill="transparent" /></AreaChart></ResponsiveContainer><div className="chart-legend"><span><i className="legend-green" />On time</span><span><i className="legend-amber" />Late</span></div></div> : <EmptyState title="No standup data in this period" text="Choose another date range or check back after the team submits updates." />}</Panel><ReportPlan /><MissingInline id="backend-gaps" /></>
}

function ReportPlan() {
  return <Panel className="report-plan"><div className="blocker-actions-heading"><div><h2>Expanded team reports</h2><small>Proposed report features · no report API is available</small></div><DemoBadge /></div><div className="demo-report-banner"><div><strong>{demoReport.participationRate}%</strong><small>sample participation</small></div><div><strong>{demoReport.submissions}</strong><small>sample submissions</small></div><div><strong>{demoReport.onTime}</strong><small>sample on time</small></div><div><strong>{demoReport.late}</strong><small>sample late</small></div><div><strong>{demoReport.missing}</strong><small>sample missing</small></div><div className="sample-period">{demoReport.period}<small>Fictional reporting period</small></div></div><div className="demo-report-lower"><div className="demo-task-distribution"><b>Sample task status distribution</b>{Object.entries(demoReport.tasks).map(([state, count]) => <div className="distribution-row" key={state}><span>{statusLabel(state)}</span><div><i style={{ width: `${Math.round(count / Math.max(...Object.values(demoReport.tasks)) * 100)}%` }} /></div><strong>{count}</strong></div>)}</div><div className="report-capabilities"><div><b>Team work summaries</b><small>Yesterday / today updates by period</small></div><div><b>Blocker trends</b><small>{demoReport.blockers.active} active · {demoReport.blockers.recurring} recurring · {demoReport.blockers.resolved} resolved (sample)</small></div><div><b>Period comparisons</b><small>{demoReport.previousParticipationRate}% sample previous period participation</small></div><div><b>Export</b><small>PDF and CSV report output</small></div></div></div><div className="report-foot"><span>Live charts above use only actual standup and blocker API responses. Sample figures here are isolated demo data.</span><button className="button button-light button-sm" disabled><FileDown size={14} /> Export · API pending</button></div></Panel>
}
