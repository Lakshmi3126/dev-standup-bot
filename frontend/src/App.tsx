import { FormEvent, ReactNode, createContext, useContext, useEffect, useMemo, useState } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import {
  Activity, AlertCircle, ArrowRight, ArrowUpRight, BarChart3,
  Boxes, CalendarDays, Check, ChevronDown, Clock3, Code2,
  FileText, GitBranch, GitPullRequest, LayoutDashboard, LoaderCircle, Menu, MessageSquareText,
  Plus, Search, Settings2, ShieldAlert, Sparkles, Users, X,
} from 'lucide-react'
import { api, apiMessage } from './api'
import BlockerLifecycleWorkspace from './BlockerLifecycleWorkspace'
import TaskAssignments from './TaskAssignments'
import type {
  Blocker,
  Member,
  MemberPayload,
  Standup,
  Team,
  TeamPayload,
  Leave,
  LeavePayload,
  GitHubRepository,
  GitHubActivityPage,
  GitHubPullRequest,
  GitHubReview,
  GitHubClaimVerification,
  Task,
} from './types'
import {
  Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'

type Role = 'lead' | 'developer'
type Principal = { email: string; role: Role } | null
function readPrincipal(token: string | null): Principal {
  if (!token) return null
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    const role = payload.role === 'ADMIN' ? 'lead' : payload.role === 'EMPLOYEE' ? 'developer' : null
    return role && typeof payload.sub === 'string' ? { email: payload.sub, role } : null
  } catch { return null }
}
type Toast = { id: number; text: string; kind: 'success' | 'error' }
type AppState = {
  role: Role | null; email: string | null; logout: () => void
  team: Team | null; setTeam: (team: Team | null) => void
  member: Member | null; setMember: (member: Member | null) => void
  teams: Team[]; refreshTeams: () => Promise<void>
  notify: (text: string, kind?: Toast['kind']) => void
}
const State = createContext<AppState | null>(null)
export function useApp() { const state = useContext(State); if (!state) throw new Error('App context unavailable'); return state }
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
  const [principal, setPrincipal] = useState<Principal>(() => readPrincipal(sessionStorage.getItem('standup-token')))
  const role = principal?.role ?? null
  const email = principal?.email ?? null
  const [team, setTeam] = useState<Team | null>(null)
  const [member, setMember] = useState<Member | null>(null)
  const [teams, setTeams] = useState<Team[]>([])
  const [toasts, setToasts] = useState<Toast[]>([])
  const logout = () => { sessionStorage.removeItem('standup-token'); setPrincipal(null); setTeam(null); setMember(null); setTeams([]) }
  const notify = (text: string, kind: Toast['kind'] = 'success') => {
    const id = Date.now() + Math.random(); setToasts((items) => [...items, { id, text, kind }]); window.setTimeout(() => setToasts((items) => items.filter((item) => item.id !== id)), 4200)
  }
  const refreshTeams = async () => { const { data } = await api.get<Team[]>('/api/teams'); setTeams(data); if (team && !data.some((item) => item.id === team.id)) setTeam(data[0] ?? null); else if (!team && data[0]) setTeam(data[0]) }
  useEffect(() => { const expired = () => logout(); window.addEventListener('standup-session-expired', expired); return () => window.removeEventListener('standup-session-expired', expired) }, [])
  useEffect(() => { if (role) refreshTeams().catch(() => undefined); else { setTeams([]); setTeam(null); setMember(null) } }, [role])
  const value = useMemo(() => ({ role, email, logout, team, setTeam, member, setMember, teams, refreshTeams, notify }), [role, email, team, member, teams])
  return <State.Provider value={value}>
    {!role ? <Welcome onLogin={(token) => { sessionStorage.setItem('standup-token', token); setPrincipal(readPrincipal(token)) }} /> : <div className="app-frame"><Sidebar /><div className="main-column"><Topbar /><main className="page-wrap"><BackendNotice /><Routes>
      <Route path="/" element={<Overview />} />
      <Route path="/teams" element={<RoleGate allow="lead"><TeamManagement /></RoleGate>} />
      <Route path="/standups" element={<RoleGate allow="lead"><Standups /></RoleGate>} />
      <Route path="/workspace" element={<BlockerWorkspace />} />
      <Route path="/tasks" element={<RoleGate allow="lead"><TaskAssignments audience="lead" /></RoleGate>} />
      <Route path="/analytics" element={<RoleGate allow="lead"><Analytics /></RoleGate>} />
      <Route path="/integrations" element={<RoleGate allow="lead"><IntegrationsPage /></RoleGate>} />
      <Route path="/my-standups" element={<RoleGate allow="developer"><MyStandups /></RoleGate>} />
      <Route path="/my-tasks" element={<RoleGate allow="developer"><TaskAssignments audience="developer" /></RoleGate>} />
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

function Welcome({ onLogin }: { onLogin: (token: string) => void }) {
  const [email, setEmail] = useState(''); const [password, setPassword] = useState(''); const [confirmPassword, setConfirmPassword] = useState(''); const [error, setError] = useState(''); const [notice, setNotice] = useState(''); const [busy, setBusy] = useState(false); const [mode, setMode] = useState<'login' | 'register'>('login')
  function switchMode(next: 'login' | 'register') { setMode(next); setError(''); setNotice('') }
  async function submit(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('')
    try {
      if (mode === 'register') {
        if (password !== confirmPassword) { setError('The passwords do not match.'); return }
        await api.post('/api/auth/register', { email, password })
        setMode('login'); setConfirmPassword(''); setNotice('Account created. Sign in with your email and password.')
        return
      }
      const { data } = await api.post<{ token: string }>('/api/auth/login', { email, password }); onLogin(data.token)
    } catch (reason) { setError(apiMessage(reason)) } finally { setBusy(false) }
  }
  const registering = mode === 'register'
  return <div className="welcome-page"><div className="welcome-top"><div className="brand"><span className="brand-mark"><Activity size={17} /></span><span>standup<span className="brand-dot">.</span></span></div><div className="welcome-caption"><button type="button" className="auth-mode-link" onClick={() => switchMode(registering ? 'login' : 'register')}>{registering ? 'Already registered? Sign in' : 'New here? Create an account'}</button></div></div><section className="welcome-content"><div className="welcome-kicker"><span className="live-dot" /> TEAM PULSE, MADE SIMPLE</div><h1>{registering ? <>Create your<br /><span>account.</span></> : <>Welcome<br /><span>back.</span></>}</h1><p className="welcome-copy">{registering ? 'Register an employee account to get started.' : 'Sign in with an account you have registered or that your administrator created.'}</p><div className="auth-mode-tabs"><button type="button" className={!registering ? 'active' : ''} onClick={() => switchMode('login')}>Sign in</button><button type="button" className={registering ? 'active' : ''} onClick={() => switchMode('register')}>Create account</button></div><form className="auth-form" onSubmit={submit}><Field label="Email"><input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} /></Field><Field label="Password"><input type="password" autoComplete={registering ? 'new-password' : 'current-password'} required value={password} onChange={(e) => setPassword(e.target.value)} /></Field>{registering && <><Field label="Confirm password"><input type="password" autoComplete="new-password" required value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} /></Field><p className="auth-registration-note">Registration creates an EMPLOYEE account. Ask your team administrator to add the same email as a team member to access team features.</p></>}{notice && <div className="auth-success" role="status">{notice}</div>}{error && <div className="error-card auth-error"><AlertCircle size={17} /><p>{error}</p></div>}<button className="button button-primary auth-submit" disabled={busy}>{busy ? registering ? 'Creating account…' : 'Signing in…' : registering ? 'Create account' : 'Sign in'} <ArrowRight size={16} /></button></form><div className="welcome-foot"><span><ShieldAlert size={15} /> Backend authenticated</span></div></section><span className="welcome-orb orb-one" /><span className="welcome-orb orb-two" /></div>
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
  const { role, email, team, setTeam, teams, member, setMember } = useApp()
  const links = role === 'lead' ? leadLinks : developerLinks
  useEffect(() => { if (team) api.get<Member[]>(`/api/teams/${team.id}/members`).then(({ data }) => { const matched = data.find((m) => m.email.toLowerCase() === email?.toLowerCase()) ?? null; setMember(matched) }).catch(() => setMember(null)); else setMember(null) }, [team?.id, email])
  return <aside className="sidebar"><div className="sidebar-brand"><div className="brand"><span className="brand-mark"><Activity size={16} /></span><span>standup<span className="brand-dot">.</span></span></div><button className="icon-button mobile-menu" aria-label="Open menu"><Menu size={18} /></button></div><div className="workspace-chip"><div className="workspace-avatar">{(team?.name ?? 'S').slice(0, 1).toUpperCase()}</div><div className="workspace-label"><small>WORKSPACE</small><b>{team?.name ?? 'Select a team'}</b></div><ChevronDown size={14} /></div><label className="team-select-label" htmlFor="team-select">Current team</label><select id="team-select" className="sidebar-select" value={team?.id ?? ''} onChange={(e) => { const selected = teams.find((item) => item.id === Number(e.target.value)); setTeam(selected ?? null); setMember(null) }}><option value="">Choose a team</option>{teams.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select>
    {role === 'developer' && <div className="mapped-member">{member ? `Signed in as ${member.name}` : 'This account email is not linked to a member in this team.'}</div>}
    <div className="nav-label">WORKSPACE</div><nav className="side-nav">{links.map(({ to, label, icon: Icon }) => <NavLink key={to} to={to} end={to === '/'} className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}><Icon size={17} strokeWidth={1.8} /><span>{label}</span></NavLink>)}</nav><div className="sidebar-spacer" /><div className="sidebar-profile"><span className={`profile-avatar ${role === 'lead' ? 'lead-avatar' : ''}`}>{role === 'lead' ? 'TL' : member?.name?.slice(0, 1).toUpperCase() ?? 'D'}</span><div className="profile-meta"><b>{role === 'lead' ? 'Team Lead view' : member?.name ?? 'Developer view'}</b><small>{role === 'lead' ? 'TEAM LEAD' : 'DEVELOPER'}</small></div></div>
  </aside>
}
function Topbar() {
  const { role, email, logout } = useApp(); const location = useLocation(); const navigate = useNavigate()
  const label = useMemo(() => [...leadLinks, ...developerLinks].find((item) => item.to === location.pathname)?.label ?? 'Overview', [location.pathname])
  return <header className="topbar"><div className="crumb"><span>Workspace</span><span className="crumb-slash">/</span><b>{label}</b></div><div className="topbar-actions"><span className="view-only-topbar">{role === 'lead' ? 'ADMIN' : 'EMPLOYEE'} · {email}</span><span className="topbar-divider" /><button className="button button-light button-sm" onClick={() => { logout(); navigate('/') }}>Sign out</button></div></header>
}
function BackendNotice() { return <div className="backend-note"><span className="note-icon"><ShieldAlert size={15} /></span><span><b>Signed in with the backend account.</b> Access is enforced by the Spring Security role in your JWT.</span><a href="#backend-gaps" onClick={(event) => { event.preventDefault(); document.getElementById('backend-gaps')?.scrollIntoView({ behavior: 'smooth' }) }}>API limitations <ArrowUpRight size={13} /></a></div> }

export function PageHeading({ eyebrow, title, subtitle, right }: { eyebrow?: string; title: string; subtitle?: string; right?: ReactNode }) { return <div className="page-heading"><div>{eyebrow && <div className="eyebrow">{eyebrow}</div>}<h1>{title}</h1>{subtitle && <p>{subtitle}</p>}</div>{right && <div className="heading-actions">{right}</div>}</div> }
export function Panel({ children, className = '' }: { children: ReactNode; className?: string }) { return <section className={`panel ${className}`}>{children}</section> }
export function PanelTitle({ title, hint, action }: { title: string; hint?: string; action?: ReactNode }) { return <div className="panel-title"><div><h2>{title}</h2>{hint && <small>{hint}</small>}</div>{action}</div> }
export function EmptyState({ icon = <FileText size={20} />, title, text, action }: { icon?: ReactNode; title: string; text: string; action?: ReactNode }) { return <div className="empty-state"><div className="empty-icon">{icon}</div><b>{title}</b><p>{text}</p>{action}</div> }
export function Loading({ label = 'Loading live data…' }: { label?: string }) { return <div className="loading-state" role="status"><div className="skeleton-block title-skeleton" /><div className="skeleton-block line-skeleton" /><div className="skeleton-block line-skeleton short-skeleton" /><span><LoaderCircle size={13} className="spin" />{label}</span></div> }
export function useLoad<T>(url: string | null, deps: unknown[] = []): { data: T | null; loading: boolean; error: string | null; reload: () => void } {
  const [data, setData] = useState<T | null>(null); const [loading, setLoading] = useState(Boolean(url)); const [error, setError] = useState<string | null>(null); const [tick, setTick] = useState(0)
  useEffect(() => {
    let live = true; if (!url) { setLoading(false); setData(null); setError(null); return }
    setLoading(true); setError(null); api.get<T>(url).then(({ data: result }) => { if (live) setData(result) }).catch((reason) => { if (live) setError(apiMessage(reason)) }).finally(() => { if (live) setLoading(false) }); return () => { live = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [url, tick, ...deps])
  return { data, loading, error, reload: () => setTick((value) => value + 1) }
}
export function ErrorCard({ text, retry }: { text: string; retry?: () => void }) { return <div className="error-card"><AlertCircle size={18} /><div><b>Couldn’t load this data</b><p>{text}</p></div>{retry && <button className="button button-light button-sm" onClick={retry}>Try again</button>}</div> }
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
  const tasks = useLoad<Task[]>(id ? `/api/teams/${id}/tasks` : null, [id])
  const error = members.error || blockers.error || standups.error || tasks.error
  const open = (blockers.data ?? []).filter((b) => b.status === 'ACTIVE' || b.status === 'UNRESOLVED').length
  const resolved = (blockers.data ?? []).filter((b) => b.status === 'RESOLVED').length
  const chart = useMemo(() => (blockers.data ?? []).reduce<{ name: string; blockers: number }[]>((acc, item) => { const key = statusLabel(item.status); const found = acc.find((row) => row.name === key); if (found) found.blockers += 1; else acc.push({ name: key, blockers: 1 }); return acc }, []), [blockers.data])
  const latest = [...(standups.data ?? [])].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)).slice(0, 4)
  return <><PageHeading eyebrow="TEAM PULSE · TODAY" title={`Good morning${team ? `, ${team.name}` : ''}.`} subtitle="Here’s what the backend is reporting for your team today." right={<span className="date-chip"><Clock3 size={15} />{new Date().toLocaleDateString('en', { weekday: 'long', month: 'short', day: 'numeric' })}</span>} />
    {!team && !teams.length ? <Panel><EmptyState icon={<Users size={22} />} title="Connect your first team" text="Create a team to begin loading live standups and blockers." action={<Link to="/teams" className="button button-primary"><Plus size={16} /> Create team</Link>} /></Panel> : !team ? <Panel><EmptyState title="Choose a team" text="Select a team from the sidebar to view its live activity." /></Panel> : error ? <ErrorCard text={error} retry={() => { members.reload(); blockers.reload(); standups.reload(); tasks.reload() }} /> : null}
    {team && <><div className="metric-grid"><Metric label="Developers" value={members.data?.length ?? (members.loading ? '…' : 0)} detail="Current team members" icon={<Users size={18} />} /><Metric label="Total blockers" value={blockers.loading ? '…' : blockers.data?.length ?? 0} detail="Blocker records returned" icon={<MessageSquareText size={18} />} tone="blue" /><Metric label="Open blockers" value={blockers.loading ? '…' : open} detail="Active or unresolved" icon={<ShieldAlert size={18} />} tone="amber" /><Metric label="Resolved blockers" value={blockers.loading ? '…' : resolved} detail="Reported as resolved" icon={<Check size={18} />} tone="green" /><Metric label="Tasks in progress" value={tasks.loading ? '…' : tasks.data?.filter((task) => task.status === 'IN_PROGRESS').length ?? 0} detail="Live team task records" icon={<Boxes size={18} />} tone="blue" /><Metric label="Overdue tasks" value={tasks.loading ? '…' : tasks.data?.filter((task) => task.dueDate && task.dueDate < today(team.timezone) && task.status !== 'COMPLETED').length ?? 0} detail="Past due and not complete" icon={<Clock3 size={18} />} tone="rose" /></div>
      <div className="dashboard-grid"><Panel className="activity-panel"><PanelTitle title="Team activity" hint="Today’s standup submissions" action={<Link to="/standups" className="text-link">View all <ArrowRight size={14} /></Link>} />{standups.loading ? <Loading /> : standups.error ? <ErrorCard text={standups.error} retry={standups.reload} /> : latest.length ? <div className="activity-list">{latest.map((item) => { const person = members.data?.find((m) => m.id === item.memberId); return <div className="activity-row" key={item.id}><div className="activity-avatar">{person?.name?.slice(0, 1) ?? 'D'}</div><div className="activity-body"><b>{person?.name ?? `Member #${item.memberId}`} <span>submitted a standup</span></b><small>{item.today}</small></div><span className="activity-time">{new Date(item.submittedAt).toLocaleTimeString('en', { hour: 'numeric', minute: '2-digit' })}</span><StatusPill status={item.status} /></div> })}</div> : <EmptyState title="No standups yet today" text="Team updates will appear here as members submit them." />}</Panel><Panel className="chart-panel"><PanelTitle title="Blocker snapshot" hint="Current status from live blocker records" />{blockers.loading ? <Loading /> : blockers.error ? <ErrorCard text={blockers.error} retry={blockers.reload} /> : chart.length ? <div className="chart-wrap"><ResponsiveContainer width="100%" height={220}><AreaChart data={chart} margin={{ left: -25, right: 5, top: 12 }}><defs><linearGradient id="blocker-fill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#7868e8" stopOpacity={0.24} /><stop offset="95%" stopColor="#7868e8" stopOpacity={0} /></linearGradient></defs><CartesianGrid vertical={false} stroke="#edf0f5" /><XAxis dataKey="name" axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><YAxis allowDecimals={false} axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><Tooltip /><Area type="monotone" dataKey="blockers" stroke="#7868e8" strokeWidth={2.5} fill="url(#blocker-fill)" /></AreaChart></ResponsiveContainer></div> : <div className="chart-empty"><div className="chart-total">{blockers.data?.length ?? 0}<small>total blockers</small></div><p>No blocker records to chart yet.</p></div>}</Panel></div>
      <div className="bottom-grid"><Panel><PanelTitle title="Blocker focus" hint="Items needing team attention" action={<Link to="/workspace" className="text-link">Open workspace <ArrowRight size={14} /></Link>} />{blockers.loading ? <Loading /> : <BlockerList items={(blockers.data ?? []).filter((item) => item.status !== 'RESOLVED').slice(0, 3)} members={members.data ?? []} compact />}</Panel><Panel><PanelTitle title="Team coverage" hint="People in this workspace" action={<Link to="/teams" className="text-link">Manage team <ArrowRight size={14} /></Link>} />{members.loading ? <Loading /> : members.data?.length ? <div className="coverage"><div className="coverage-avatars">{members.data.slice(0, 6).map((m, i) => <span className={`mini-avatar av-${i % 5}`} key={m.id}>{m.name.slice(0, 1)}</span>)}{members.data.length > 6 && <span className="mini-avatar more-avatar">+{members.data.length - 6}</span>}</div><div className="coverage-copy"><b>{members.data.length} team member{members.data.length === 1 ? '' : 's'}</b><small>Connected to {team?.name}</small></div></div> : <EmptyState title="No developers yet" text="Add team members to start collecting updates." />}</Panel></div>
      <MissingInline id="backend-gaps" /></>}
  </>
}
function DeveloperOverview() {
  const { team, member } = useApp(); const mid = member?.id; const tid = team?.id
  const standups = useLoad<Standup[]>(mid && tid ? `/api/teams/${tid}/members/${mid}/standups` : null, [mid, tid])
  const blockers = useLoad<Blocker[]>(mid && tid ? `/api/teams/${tid}/members/${mid}/blockers` : null, [mid, tid])
  const tasks = useLoad<Task[]>(mid && tid ? `/api/teams/${tid}/members/${mid}/tasks` : null, [mid, tid])
  const todays = standups.data?.find((item) => item.standupDate === today(team?.timezone))
  return <><PageHeading eyebrow="YOUR WORKSPACE · TODAY" title={`Welcome${member ? ` back, ${member.name.split(' ')[0]}` : ' back'}.`} subtitle="A quick look at your updates and reported blockers." right={<span className="date-chip"><Clock3 size={15} />{new Date().toLocaleDateString('en', { weekday: 'long', month: 'short', day: 'numeric' })}</span>} />
    {!team || !member ? <Panel><EmptyState icon={<Users size={22} />} title="Choose your workspace" text="Select a team; your member identity is matched to your signed-in email." /></Panel> : <><div className="metric-grid developer-metrics"><Metric label="Today's standup" value={standups.loading ? '…' : todays ? 'Submitted' : 'Due'} detail={todays ? `Submitted ${new Date(todays.submittedAt).toLocaleTimeString('en', { hour: 'numeric', minute: '2-digit' })}` : 'Submit your daily update'} icon={todays ? <Check size={18} /> : <FileText size={18} />} tone={todays ? 'green' : 'blue'} /><Metric label="Open blockers" value={blockers.loading ? '…' : blockers.data?.filter((b) => b.status !== 'RESOLVED').length ?? 0} detail="Reported by you" icon={<ShieldAlert size={18} />} tone="amber" /><Metric label="Tasks assigned" value={tasks.loading ? '…' : tasks.data?.length ?? 0} detail="Live tasks assigned to you" icon={<Boxes size={18} />} tone="purple" /><Metric label="Pending tasks" value={tasks.loading ? '…' : tasks.data?.filter((task) => task.status === 'TODO').length ?? 0} detail="Waiting to start" icon={<Clock3 size={18} />} tone="amber" /><Metric label="In-progress tasks" value={tasks.loading ? '…' : tasks.data?.filter((task) => task.status === 'IN_PROGRESS').length ?? 0} detail="Currently in progress" icon={<Activity size={18} />} tone="blue" /><Metric label="Completed tasks" value={tasks.loading ? '…' : tasks.data?.filter((task) => task.status === 'COMPLETED').length ?? 0} detail="Marked complete" icon={<Check size={18} />} tone="green" /><Metric label="Recent updates" value={standups.loading ? '…' : standups.data?.length ?? 0} detail="Standup submissions on record" icon={<FileText size={18} />} tone="blue" /></div>
      {standups.error && <ErrorCard text={standups.error} retry={standups.reload} />}{blockers.error && <ErrorCard text={blockers.error} retry={blockers.reload} />}{tasks.error && <ErrorCard text={tasks.error} retry={tasks.reload} />}
      <div className="dashboard-grid"><Panel><PanelTitle title="Your latest standup" hint="Most recent update" action={<Link to="/my-standups" className="text-link">Open standups <ArrowRight size={14} /></Link>} />{standups.loading ? <Loading /> : todays ? <div className="standup-preview"><div className="preview-date"><span className="date-square">{new Date(`${todays.standupDate}T00:00:00`).getDate()}</span><span><b>{shortDate(todays.standupDate)}</b><small>Submitted at {new Date(todays.submittedAt).toLocaleTimeString('en', { hour: 'numeric', minute: '2-digit' })}</small></span><StatusPill status={todays.status} /></div><p><b>Yesterday</b>{todays.yesterday}</p><p><b>Today</b>{todays.today}</p>{todays.blockers && <p><b>Blockers</b>{todays.blockers}</p>}</div> : <EmptyState title="Your update is waiting" text="Submit today's standup to share what you worked on and what's next." action={<Link to="/my-standups" className="button button-primary"><Plus size={15} /> Submit standup</Link>} />}</Panel><Panel><PanelTitle title="Your blockers" hint="Current records from the backend" action={<Link to="/my-blockers" className="text-link">View all <ArrowRight size={14} /></Link>} />{blockers.loading ? <Loading /> : <BlockerList items={(blockers.data ?? []).slice(0, 3)} members={member ? [member] : []} compact />}</Panel></div><MissingInline id="backend-gaps" /></>}
  </>
}

function MissingInline({ id }: { id: string }) { return <div className="capability-note" id={id}><Sparkles size={15} /><div><b>Remaining backend gaps</b><p>Task workflows, GitHub integrations, blocker lifecycle, and AI blocker insights use live APIs; analytics is derived from live records. Leave management and report export have no backend endpoints in this project.</p></div><Link to="/tasks">View live tasks <ArrowRight size={13} /></Link></div> }

function IntegrationsPage() {
  const { team, notify } = useApp()
  const teamId = team?.id
  const members = useLoad<Member[]>(teamId ? `/api/teams/${teamId}/members` : null, [teamId])
  const [installationId, setInstallationId] = useState('')
  const [githubRepoId, setGithubRepoId] = useState('')
  const [mapping, setMapping] = useState({ memberId: '', githubUserId: '', githubUsername: '' })
  const [savingGithub, setSavingGithub] = useState(false)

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

  async function connectRepository(e: FormEvent) {
    e.preventDefault()
    if (!teamId) return
    setSavingGithub(true)
    try {
      await api.post(`/api/teams/${teamId}/github/repositories`, { installationId: Number(installationId), githubRepoId: Number(githubRepoId) })
      setInstallationId(''); setGithubRepoId(''); notify('GitHub repository connected.'); repositories.reload()
    } catch (error) { notify(apiMessage(error), 'error') } finally { setSavingGithub(false) }
  }
  async function mapGithubMember(e: FormEvent) {
    e.preventDefault()
    if (!teamId || !mapping.memberId) return
    setSavingGithub(true)
    try {
      await api.put(`/api/teams/${teamId}/members/${mapping.memberId}/github`, { githubUserId: Number(mapping.githubUserId), githubUsername: mapping.githubUsername })
      setMapping({ memberId: '', githubUserId: '', githubUsername: '' }); notify('GitHub account mapped to member.'); members.reload()
    } catch (error) { notify(apiMessage(error), 'error') } finally { setSavingGithub(false) }
  }
  async function syncGithub() {
    if (!teamId) return
    setSavingGithub(true)
    try {
      await Promise.all([api.post(`/api/teams/${teamId}/github/sync`), api.post(`/api/teams/${teamId}/github/pull-requests/sync`)])
      notify('GitHub activity synced.'); repositories.reload(); activity.reload(); pullRequests.reload(); reviews.reload()
    } catch (error) { notify(apiMessage(error), 'error') } finally { setSavingGithub(false) }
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

          <form className="feature-form-grid" onSubmit={connectRepository}>
            <Field label="GitHub App installation ID"><input required type="number" min="1" value={installationId} onChange={(e) => setInstallationId(e.target.value)} /></Field>
            <Field label="GitHub repository ID"><input required type="number" min="1" value={githubRepoId} onChange={(e) => setGithubRepoId(e.target.value)} /></Field>
            <button className="button button-light" disabled={!teamId || savingGithub}><GitBranch size={14} /> Connect repository</button>
          </form>
          <form className="feature-form-grid" onSubmit={mapGithubMember}>
            <PanelTitle title="Map a GitHub account" hint="Use the GitHub user ID and username for a team member." />
            <Field label="Team member"><select required value={mapping.memberId} onChange={(e) => setMapping({ ...mapping, memberId: e.target.value })}><option value="">Select a member</option>{(members.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}</select></Field>
            <Field label="GitHub user ID"><input required type="number" min="1" value={mapping.githubUserId} onChange={(e) => setMapping({ ...mapping, githubUserId: e.target.value })} /></Field>
            <Field label="GitHub username"><input required value={mapping.githubUsername} onChange={(e) => setMapping({ ...mapping, githubUsername: e.target.value })} /></Field>
            <button className="button button-light" disabled={!teamId || savingGithub}>Save member mapping</button>
          </form>
          <button className="button button-light" disabled={!teamId || savingGithub} onClick={() => void syncGithub()}><Activity size={14} /> Sync GitHub activity</button>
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
    {tab === 'leave' ?<LeaveManagement />: tab === 'teams' ? <><div className="management-grid"><Panel><PanelTitle title={editTeam ? 'Edit team' : 'Create a team'} hint="Required fields mirror the backend request." /><form className="form-stack" onSubmit={submitTeam}><Field label="Team name"><input required value={teamForm.name} onChange={(e) => setTeamForm({ ...teamForm, name: e.target.value })} placeholder="Platform Engineering" /></Field><Field label="Team timezone"><input required value={teamForm.timezone} onChange={(e) => setTeamForm({ ...teamForm, timezone: e.target.value })} placeholder="Asia/Kolkata" /></Field><Field label="Daily standup deadline"><input required type="time" value={teamForm.deadline.slice(0, 5)} onChange={(e) => setTeamForm({ ...teamForm, deadline: `${e.target.value}:00` })} /></Field><div className="form-actions">{editTeam && <button type="button" className="button button-light" onClick={() => { setEditTeam(null); setTeamForm({ name: '', timezone: 'Asia/Kolkata', deadline: '09:30:00' }) }}>Cancel</button>}<button disabled={loading} className="button button-primary">{loading ? <LoaderCircle size={15} className="spin" /> : <Plus size={15} />}{editTeam ? 'Save changes' : 'Create team'}</button></div></form></Panel><Panel className="list-panel"><PanelTitle title="Your teams" hint={`${teams.length} workspace${teams.length === 1 ? '' : 's'}`} />{teams.map((item) => <div className={`team-row ${team?.id === item.id ? 'current' : ''}`} key={item.id}><button className="team-row-main" onClick={() => setTeam(item)}><span className="team-mark">{item.name.slice(0, 1)}</span><span><b>{item.name}</b><small>{item.timezone} · deadline {item.deadline.slice(0, 5)}</small></span>{team?.id === item.id && <span className="current-tag">CURRENT</span>}</button><button className="plain-action" title="Edit team" onClick={() => startEditTeam(item)}><Settings2 size={15} /></button><button className="plain-action danger" title="Delete team" onClick={() => deleteTeam(item)}><X size={15} /></button></div>)}{!teams.length && <EmptyState title="No teams yet" text="Create your first team using the form." />}</Panel></div><SlackSettings /></>
      : <div className="management-grid"><Panel><PanelTitle title={editMember ? 'Edit team member' : 'Add a developer'} hint={team ? `Adding to ${team.name}` : 'Select a team from the sidebar first.'} /><form className="form-stack" onSubmit={submitMember}><Field label="Full name"><input required value={memberForm.name} onChange={(e) => setMemberForm({ ...memberForm, name: e.target.value })} placeholder="Alex Morgan" /></Field><Field label="Email address"><input required type="email" value={memberForm.email} onChange={(e) => setMemberForm({ ...memberForm, email: e.target.value })} placeholder="alex@company.com" /></Field><Field label="Slack user ID (optional)"><input value={memberForm.slackUserId ?? ''} onChange={(e) => setMemberForm({ ...memberForm, slackUserId: e.target.value })} placeholder="U012ABC34" /></Field><div className="role-support-note"><ShieldAlert size={15} /><span>The backend has no role field or role-management API. Team members are not assigned a Lead or Developer role here.</span></div><div className="form-actions">{editMember && <button type="button" className="button button-light" onClick={() => { setEditMember(null); setMemberForm({ name: '', email: '', slackUserId: '' }) }}>Cancel</button>}<button disabled={loading || !team} className="button button-primary">{loading ? <LoaderCircle size={15} className="spin" /> : <Plus size={15} />}{editMember ? 'Save changes' : 'Add developer'}</button></div></form></Panel><Panel className="list-panel"><PanelTitle title={team ? `${team.name} members` : 'Team members'} hint={team ? `${members.length} people` : 'Select a team first'} />{membersLoading ? <Loading /> : members.map((item, i) => <div className="member-row" key={item.id}><span className={`mini-avatar av-${i % 5}`}>{item.name.slice(0, 1)}</span><div className="member-row-info"><b>{item.name}</b><small>{item.email}</small></div><button className="plain-action" title="Edit member" onClick={() => startEditMember(item)}><Settings2 size={15} /></button><button className="plain-action danger" title="Remove member" onClick={() => deleteMember(item)}><X size={15} /></button></div>)}{!membersLoading && !members.length && <EmptyState title="No team members yet" text="Add developers using the form." />}</Panel></div>}
  </>
}

function LeaveManagement() {
  const { team, notify } = useApp()

  const [selectedMemberId, setSelectedMemberId] = useState('')
  const [editingLeave, setEditingLeave] = useState<Leave | null>(null)
  const [form, setForm] = useState<LeavePayload>({
    startDate: '',
    endDate: '',
  })

  const membersUrl = team ? `/api/teams/${team.id}/members` : null

  const {
    data: members,
    loading: membersLoading,
    error: membersError,
  } = useLoad<Member[]>(membersUrl, [team?.id])

  const memberId = selectedMemberId ? Number(selectedMemberId) : null

  const leavesUrl =
    team && memberId
      ? `/api/teams/${team.id}/members/${memberId}/leaves`
      : null

  const {
    data: leaves,
    loading: leavesLoading,
    error: leavesError,
    reload: reloadLeaves,
  } = useLoad<Leave[]>(leavesUrl, [team?.id, memberId])

  useEffect(() => {
    setSelectedMemberId('')
    setEditingLeave(null)
    setForm({ startDate: '', endDate: '' })
  }, [team?.id])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    if (!team || !memberId) return

    try {
      const url = `/api/teams/${team.id}/members/${memberId}/leaves`

      if (editingLeave) {
        await api.put<Leave>(`${url}/${editingLeave.id}`, form)
        notify('Leave updated successfully.', 'success')
      } else {
        await api.post<Leave>(url, form)
        notify('Leave request added successfully.', 'success')
      }

      setForm({ startDate: '', endDate: '' })
      setEditingLeave(null)
      reloadLeaves()
    } catch (error) {
      notify(apiMessage(error), 'error')
    }
  }

  function startEditing(leave: Leave) {
    setEditingLeave(leave)
    setForm({
      startDate: leave.startDate,
      endDate: leave.endDate,
    })
  }

  async function cancelLeave(leave: Leave) {
    if (!team || !memberId) return

    if (!window.confirm('Are you sure you want to cancel this leave?')) {
      return
    }

    try {
      await api.delete(
        `/api/teams/${team.id}/members/${memberId}/leaves/${leave.id}`,
      )

      notify('Leave cancelled successfully.', 'success')

      if (editingLeave?.id === leave.id) {
        setEditingLeave(null)
        setForm({ startDate: '', endDate: '' })
      }

      reloadLeaves()
    } catch (error) {
      notify(apiMessage(error), 'error')
    }
  }

  return (
    <Panel>
      <PanelTitle
        title="Leave management"
        hint={team ? `For ${team.name}` : 'Select a team'}
      />

      {!team ? (
        <EmptyState title="Select a team to manage leave requests." text="Choose a team from the sidebar to view and manage leave requests."/>
      ) : (
        <div className="form-stack">
          <div className="field">
            <label htmlFor="leave-member">Select team member</label>
            <select
              id="leave-member"
              value={selectedMemberId}
              onChange={(event) => {
                setSelectedMemberId(event.target.value)
                setEditingLeave(null)
                setForm({ startDate: '', endDate: '' })
              }}
            >
              <option value="">Choose a member</option>
              {(members ?? []).map((member) => (
                <option key={member.id} value={member.id}>
                  {member.name}
                </option>
              ))}
            </select>
          </div>

          {membersLoading && <Loading />}
          {membersError && <ErrorCard text={membersError} />}

          {memberId && (
            <>
              <div className="divider" />

              <h3>{editingLeave ? 'Edit leave request' : 'Add leave request'}</h3>

              <form onSubmit={handleSubmit} className="form-stack">
                <div className="field">
                  <label htmlFor="leave-start">Start date</label>
                  <input
                    id="leave-start"
                    type="date"
                    required
                    value={form.startDate}
                    onChange={(event) =>
                      setForm({ ...form, startDate: event.target.value })
                    }
                  />
                </div>

                <div className="field">
                  <label htmlFor="leave-end">End date</label>
                  <input
                    id="leave-end"
                    type="date"
                    required
                    min={form.startDate || undefined}
                    value={form.endDate}
                    onChange={(event) =>
                      setForm({ ...form, endDate: event.target.value })
                    }
                  />
                </div>

                <div className="row">
                  <button type="submit" className="button button-primary">
                    {editingLeave ? 'Update leave' : 'Add leave'}
                  </button>

                  {editingLeave && (
                    <button
                      type="button"
                      className="button button-light"
                      onClick={() => {
                        setEditingLeave(null)
                        setForm({ startDate: '', endDate: '' })
                      }}
                    >
                      Cancel editing
                    </button>
                  )}
                </div>
              </form>

              <div className="divider" />

              <h3>Leave history</h3>

              {leavesLoading && <Loading />}
              {leavesError && <ErrorCard text={leavesError} />}

              {!leavesLoading && !leavesError && (
                <>
                  {!leaves?.length ? (
                    <EmptyState title="No leave records found for this member." text="There are no leave requests recorded for this team member."/>
                  ) : (
                    <div className="history-list">
                      {leaves.map((leave) => (
                        <div className="history-item" key={leave.id}>
                          <div>
                            <b>
                              {leave.startDate} – {leave.endDate}
                            </b>
                            <p>
                              Status: {leave.cancelled ? 'Cancelled' : 'Active'}
                            </p>
                          </div>

                          {!leave.cancelled && (
                            <div className="row">
                              <button
                                type="button"
                                className="button button-light"
                                onClick={() => startEditing(leave)}
                              >
                                Edit
                              </button>

                              <button
                                type="button"
                                className="button button-light"
                                onClick={() => cancelLeave(leave)}
                              >
                                Cancel leave
                              </button>
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </>
              )}
            </>
          )}
        </div>
      )}
    </Panel>
  )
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

export function Field({ label, children }: { label: string; children: ReactNode }) { return <label className="field"><span>{label}</span>{children}</label> }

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
  const { role, team, member, email, notify } = useApp(); const id = team?.id
  void id
  return <BlockerLifecycleWorkspace role={role} team={team} member={member} email={email} notify={notify} />
}
function MyBlockers() {
  const { team, member } = useApp(); const { data, loading, error, reload } = useLoad<Blocker[]>(team && member ? `/api/teams/${team.id}/members/${member.id}/blockers` : null, [team?.id, member?.id])
  return <><PageHeading eyebrow="YOUR REPORTED BLOCKERS" title="My blockers" subtitle="Blockers found in your standup submissions." right={<button className="button button-light" onClick={reload}><Activity size={15} /> Refresh</button>} /><Panel><div className="read-only-bar"><ShieldAlert size={16} /><span>These records are managed by the backend when standups are submitted. This API does not support editing or resolving them.</span></div>{loading ? <Loading /> : error ? <ErrorCard text={error} retry={reload} /> : <BlockerList items={data ?? []} members={member ? [member] : []} />}</Panel></>
}
function BlockerList({ items, members, compact = false }: { items: Blocker[]; members: Member[]; compact?: boolean }) {
  if (!items.length) return <EmptyState icon={<Check size={20} />} title="Nothing to track here" text="New blocker records will appear after a standup reports one." />
  return <div className={`blocker-list ${compact ? 'compact' : ''}`}>{items.map((item) => { const person = members.find((m) => m.id === item.memberId); return <article className="blocker-item" key={item.id}><div className="blocker-symbol"><ShieldAlert size={17} /></div><div className="blocker-content"><div className="blocker-title-row"><b>{item.description}</b><StatusPill status={item.status} /></div><div className="blocker-meta"><span>{person?.name ?? `Member #${item.memberId}`}</span><span className="meta-dot" /><span>First reported {timeAgo(item.firstReportedAt)}</span><span className="meta-dot" /><span>{item.consecutiveDays} consecutive day{item.consecutiveDays === 1 ? '' : 's'}</span></div>{!compact && <div className="blocker-footer"><span>Last updated {timeAgo(item.lastReportedAt)}</span><span>Standup #{item.standupId}</span></div>}</div></article> })}</div>
}

function Analytics() {
  const { team } = useApp(); const tid = team?.id; const blockers = useLoad<Blocker[]>(tid ? `/api/teams/${tid}/blockers` : null, [tid]); const members = useLoad<Member[]>(tid ? `/api/teams/${tid}/members` : null, [tid]); const tasks = useLoad<Task[]>(tid ? `/api/teams/${tid}/tasks` : null, [tid])
  const [from, setFrom] = useState(() => { const d = new Date(); d.setDate(d.getDate() - 13); return d.toISOString().slice(0, 10) }); const [to, setTo] = useState(today())
  const standups = useLoad<Standup[]>(tid ? `/api/teams/${tid}/standups?from=${from}&to=${to}` : null, [tid, from, to])
  const chart = useMemo(() => { const grouped = new Map<string, { day: string; onTime: number; late: number }>(); for (const item of standups.data ?? []) { const day = grouped.get(item.standupDate) ?? { day: item.standupDate.slice(5), onTime: 0, late: 0 }; item.status === 'ON_TIME' ? day.onTime++ : day.late++; grouped.set(item.standupDate, day) }; return [...grouped.values()] }, [standups.data])
  const completedTasks = (tasks.data ?? []).filter((task) => task.status === 'COMPLETED').length
  const completion = tasks.data?.length ? `${Math.round(completedTasks / tasks.data.length * 100)}%` : '—'
  return <><PageHeading eyebrow="LIVE REPORTING" title="Analytics" subtitle="Standup, blocker, and task summaries from current backend records." right={<div className="date-range"><input aria-label="From date" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /><span>to</span><input aria-label="To date" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></div>} />
    <div className="metric-grid"><Metric label="Team members" value={members.loading ? '…' : members.data?.length ?? 0} detail="Current members" icon={<Users size={18} />} /><Metric label="Standups in period" value={standups.loading ? '…' : standups.data?.length ?? 0} detail={`${shortDate(from)} – ${shortDate(to)}`} icon={<FileText size={18} />} tone="blue" /><Metric label="Blockers in records" value={blockers.loading ? '…' : blockers.data?.length ?? 0} detail="Current blocker data" icon={<ShieldAlert size={18} />} tone="amber" /><Metric label="Task completion" value={tasks.loading ? '…' : completion} detail={`${completedTasks} of ${tasks.data?.length ?? 0} live tasks complete`} icon={<Boxes size={18} />} tone="green" /></div>
    <Panel className="analytics-panel"><PanelTitle title="Standup submissions" hint="Count of actual submissions by reported status and date" />{standups.loading ? <Loading /> : standups.error ? <ErrorCard text={standups.error} retry={standups.reload} /> : chart.length ? <div className="large-chart"><ResponsiveContainer width="100%" height={285}><AreaChart data={chart} margin={{ left: -20, right: 10, top: 15 }}><defs><linearGradient id="on-time-fill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#46b990" stopOpacity={0.2} /><stop offset="95%" stopColor="#46b990" stopOpacity={0} /></linearGradient></defs><CartesianGrid vertical={false} stroke="#edf0f5" /><XAxis dataKey="day" axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><YAxis allowDecimals={false} axisLine={false} tickLine={false} tick={{ fill: '#858ca0', fontSize: 11 }} /><Tooltip /><Area type="monotone" dataKey="onTime" name="On time" stroke="#46b990" strokeWidth={2.5} fill="url(#on-time-fill)" /><Area type="monotone" dataKey="late" name="Late" stroke="#f1a34f" strokeWidth={2.5} fill="transparent" /></AreaChart></ResponsiveContainer><div className="chart-legend"><span><i className="legend-green" />On time</span><span><i className="legend-amber" />Late</span></div></div> : <EmptyState title="No standup data in this period" text="Choose another date range or check back after the team submits updates." />}</Panel><TaskReport tasks={tasks.data ?? []} loading={tasks.loading} error={tasks.error} retry={tasks.reload} /><MissingInline id="backend-gaps" /></>
}

function TaskReport({ tasks, loading, error, retry }: { tasks: Task[]; loading: boolean; error: string | null; retry: () => void }) {
  const statuses: Task['status'][] = ['TODO', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED']
  return <Panel className="report-plan"><PanelTitle title="Task status distribution" hint="Counts calculated from live team task records" />{loading ? <Loading /> : error ? <ErrorCard text={error} retry={retry} /> : tasks.length ? <div className="demo-task-distribution">{statuses.map((status) => { const count = tasks.filter((task) => task.status === status).length; return <div className="distribution-row" key={status}><span>{statusLabel(status)}</span><div><i style={{ width: `${Math.round(count / tasks.length * 100)}%` }} /></div><strong>{count}</strong></div> })}</div> : <EmptyState icon={<Boxes size={20} />} title="No tasks to summarize" text="Task analytics will appear after tasks are created." />}</Panel>
}


