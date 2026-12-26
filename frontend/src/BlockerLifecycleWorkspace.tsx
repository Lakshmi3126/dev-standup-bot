import { FormEvent, useEffect, useMemo, useState } from 'react'
import { Activity, AlertCircle, Check, Clock3, Search, ShieldAlert } from 'lucide-react'
import { api, apiMessage } from './api'
import type { Blocker, BlockerComment, BlockerHistory, BlockerLifecycle, LifecycleStatus, Member, Team } from './types'

type Props = { role: 'lead' | 'developer' | null; team: Team | null; member: Member | null; email: string | null; notify: (text: string, kind?: 'success' | 'error') => void }
type Analysis = { id: number; blockerId: number; category: string; severity: string; requiredSkills: string[]; explanation: string; possibleCauses: string[]; debuggingSteps: string[]; possibleSolutions: string[]; analyzedAt: string; provider: string }
type DeveloperRecommendation = { memberId: number; name: string; skillMatchScore: number; openBlockerCount: number | null; explanation: string }
type SimilarBlocker = { blockerId: number; description: string; status: string; assignedMemberId: number | null; similarityScore: number }
type EscalationRecommendation = { blockerId: number; severity: string; reason: string; deadlinePassed: boolean; consecutiveReports: number; helpRequested: boolean }
const label = (value: string) => value.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase())

export default function BlockerLifecycleWorkspace({ role, team, member, email, notify }: Props) {
  const admin = role === 'lead'; const teamId = team?.id
  const [blockers, setBlockers] = useState<Blocker[]>([]); const [members, setMembers] = useState<Member[]>([]); const [overdueIds, setOverdueIds] = useState<number[]>([])
  const [selectedId, setSelectedId] = useState<number | null>(null); const [history, setHistory] = useState<BlockerHistory[]>([]); const [comments, setComments] = useState<BlockerComment[]>([])
  const [analysis, setAnalysis] = useState<Analysis | null>(null); const [recommendations, setRecommendations] = useState<DeveloperRecommendation[]>([]); const [similar, setSimilar] = useState<SimilarBlocker[]>([]); const [troubleshooting, setTroubleshooting] = useState<Analysis | null>(null); const [escalations, setEscalations] = useState<EscalationRecommendation[]>([]); const [aiLoading, setAiLoading] = useState(false); const [aiError, setAiError] = useState('')
  const [loading, setLoading] = useState(false); const [detailLoading, setDetailLoading] = useState(false); const [busy, setBusy] = useState(false); const [error, setError] = useState(''); const [query, setQuery] = useState('')
  const [assigneeId, setAssigneeId] = useState(''); const [deadlineValue, setDeadlineValue] = useState(''); const [commentText, setCommentText] = useState(''); const [resolution, setResolution] = useState(''); const [notes, setNotes] = useState('')
  const actorId = member?.id; const selected = blockers.find((b) => b.id === selectedId) ?? null
  async function load() {
    if (!teamId || (!admin && !member)) { setBlockers([]); return }
    setLoading(true); setError('')
    try {
      const requests: [Promise<{ data: Blocker[] }>, Promise<{ data: Member[] }>, Promise<{ data: Blocker[] }> | null, Promise<{ data: EscalationRecommendation[] }> | null] = [
        api.get(admin ? `/api/teams/${teamId}/blockers` : `/api/teams/${teamId}/blockers/assigned/${member!.id}`),
        api.get(`/api/teams/${teamId}/members`),
        admin ? api.get(`/api/teams/${teamId}/blockers/overdue`) : null,
        admin ? api.get(`/api/teams/${teamId}/blockers/escalations`) : null,
      ]
      const [b, m, o, e] = await Promise.all(requests); setBlockers(b.data); setMembers(m.data); setOverdueIds(o?.data.map((x) => x.id) ?? []); setEscalations(e?.data ?? [])
      setSelectedId((old) => old && b.data.some((x) => x.id === old) ? old : b.data[0]?.id ?? null)
    } catch (reason) { setError(apiMessage(reason)) } finally { setLoading(false) }
  }
  useEffect(() => { void load() }, [teamId, role, member?.id])
  const visible = blockers.filter((b) => `${b.description} ${members.find((m) => m.id === b.memberId)?.name ?? ''}`.toLowerCase().includes(query.toLowerCase()))
  const lifecycle = useMemo((): BlockerLifecycle | null => {
    if (!selected) return null
    const hasLifecycleSnapshot = selected.lifecycleStatus !== undefined
    let assignedMemberId: number | null = selected.assignedMemberId ?? null
    let assignedByMemberId: number | null = selected.assignedByMemberId ?? null
    let assignedAt: string | null = selected.assignedAt ?? null
    let due: string | null = selected.deadline ?? null
    let status: LifecycleStatus = selected.lifecycleStatus ?? 'OPEN'
    let resolutionDescription: string | null = selected.resolutionDescription ?? null
    let resolutionNotes: string | null = selected.resolutionNotes ?? null
    let resolvedByMemberId: number | null = selected.resolvedByMemberId ?? null
    let resolvedAt: string | null = selected.resolvedAt ?? null
    // Older API responses without lifecycle fields can still use the history feed.
    if (!hasLifecycleSnapshot) for (const event of history) {
      if (event.eventType === 'ASSIGNED' || event.eventType === 'REASSIGNED') { assignedMemberId = event.newValue ? Number(event.newValue) : null; assignedByMemberId = event.actorMemberId; assignedAt = event.occurredAt; if (assignedMemberId && status === 'OPEN') status = 'ASSIGNED' }
      if (event.eventType === 'DEADLINE_SET' || event.eventType === 'DEADLINE_CHANGED') due = event.newValue
      if (event.eventType === 'STATUS_CHANGED' && event.newValue) status = event.newValue as LifecycleStatus
      if (event.eventType === 'RESOLVED') { status = 'RESOLVED'; resolutionDescription = event.newValue; resolvedByMemberId = event.actorMemberId; resolvedAt = event.occurredAt }
    }
    return { blockerId: selected.id, assignedMemberId, assignedByMemberId, assignedAt, deadline: due, status, resolutionDescription, resolutionNotes, resolvedByMemberId, resolvedAt }
  }, [selected, history])
  async function loadDetail(id: number) {
    setDetailLoading(true)
    try { const [h, c] = await Promise.all([api.get<BlockerHistory[]>(`/api/blockers/${id}/history`), api.get<BlockerComment[]>(`/api/blockers/${id}/comments`)]); setHistory(h.data); setComments(c.data) }
    catch (reason) { notify(apiMessage(reason), 'error') } finally { setDetailLoading(false) }
  }
  async function loadAi(id: number) {
    if (!teamId) return
    setAiLoading(true); setAiError('')
    try {
      const results = await Promise.allSettled([
        api.get<Analysis[]>(`/api/blockers/${id}/analysis`),
        api.get<DeveloperRecommendation[]>(`/api/teams/${teamId}/blockers/${id}/recommendations`),
        api.get<SimilarBlocker[]>(`/api/blockers/${id}/similar`),
        api.get<Analysis>(`/api/blockers/${id}/troubleshooting`),
      ])
      if (results[0].status === 'fulfilled') setAnalysis(results[0].value.data[0] ?? null)
      if (results[1].status === 'fulfilled') setRecommendations(results[1].value.data)
      if (results[2].status === 'fulfilled') setSimilar(results[2].value.data)
      if (results[3].status === 'fulfilled') setTroubleshooting(results[3].value.data)
      const failed = results.find((result) => result.status === 'rejected')
      if (failed?.status === 'rejected') setAiError(apiMessage(failed.reason))
    } finally { setAiLoading(false) }
  }
  async function analyzeBlocker() {
    if (!selected) return
    setAiLoading(true); setAiError('')
    try { const { data } = await api.post<Analysis>(
        `/api/blockers/${selected.id}/analyze`,
        {},
        { timeout: 120000 }
      ); setAnalysis(data); await loadAi(selected.id); notify('Blocker analysis refreshed.') }
    catch (error) { setAiError(apiMessage(error)) } finally { setAiLoading(false) }
  }
  useEffect(() => { if (selectedId) { void loadDetail(selectedId); void loadAi(selectedId) } else { setHistory([]); setComments([]); setAnalysis(null); setRecommendations([]); setSimilar([]); setTroubleshooting(null) } }, [selectedId, teamId])
  async function mutate(work: () => Promise<unknown>, success: string) {
    setBusy(true)
    try { await work(); notify(success); await load(); if (selectedId) await loadDetail(selectedId) }
    catch (reason) { notify(apiMessage(reason), 'error') } finally { setBusy(false) }
  }
  function iso(value: string) { return value ? new Date(value).toISOString() : null }
  async function assign(e: FormEvent) { e.preventDefault(); if (!selected || !teamId || !actorId) return; await mutate(() => api.post(`/api/teams/${teamId}/blockers/${selected.id}/assign`, { assigneeMemberId: Number(assigneeId), deadline: iso(deadlineValue) }), 'Assignment saved.') }
  async function saveDeadline(e: FormEvent) { e.preventDefault(); if (!selected || !actorId || !deadlineValue) return; await mutate(() => api.put(`/api/blockers/${selected.id}/deadline`, { deadline: iso(deadlineValue) }), 'Deadline updated.') }
  async function status(value: LifecycleStatus) { if (!selected || !actorId) return; await mutate(() => api.put(`/api/blockers/${selected.id}/status`, { status: value }), 'Status updated.') }
  async function addComment(e: FormEvent) { e.preventDefault(); if (!selected || !actorId || !commentText.trim()) return; const text = commentText; await mutate(() => api.post(`/api/blockers/${selected.id}/comments`, { text }), 'Comment added.'); setCommentText('') }
  async function resolve(e: FormEvent) { e.preventDefault(); if (!selected || !actorId || !resolution.trim()) return; await mutate(() => api.post(`/api/blockers/${selected.id}/resolve`, { description: resolution, notes: notes || null }), 'Blocker resolved.'); setResolution(''); setNotes('') }
  const next: LifecycleStatus[] = lifecycle?.status === 'ASSIGNED' ? ['IN_PROGRESS', 'BLOCKED'] : lifecycle?.status === 'IN_PROGRESS' ? ['BLOCKED'] : lifecycle?.status === 'BLOCKED' ? ['IN_PROGRESS'] : lifecycle?.status === 'RESOLVED' ? ['CLOSED'] : []
  const overdueCount = overdueIds.length
  return <><div className="page-heading"><div><div className="eyebrow">BLOCKER LIFECYCLE</div><h1>Blocker workspace</h1><p>{admin ? 'Assign and monitor blockers from live backend records.' : 'Blockers assigned to your signed-in team member account.'}</p></div><button className="button button-light" onClick={() => void load()}><Activity size={15} /> Refresh</button></div>
    {admin && overdueCount > 0 && <div className="backend-note"><Clock3 size={15} /><span><b>{overdueCount} overdue blocker{overdueCount === 1 ? '' : 's'}.</b> Live count from the backend overdue route.</span></div>}
    {admin && escalations.length > 0 && <div className="backend-note"><ShieldAlert size={15} /><span><b>{escalations.length} escalation recommendation{escalations.length === 1 ? '' : 's'}.</b> {escalations.slice(0, 3).map((item) => `#${item.blockerId} · ${item.severity}: ${item.reason}`).join(' | ')}</span></div>}
    {!member && <div className="backend-note"><ShieldAlert size={15} /><span>Account {email} has no matching member in this team. Backend actions that require an actor member ID are disabled.</span></div>}
    {error && <div className="error-card"><AlertCircle size={18} /><p>{error}</p><button className="button button-light button-sm" onClick={() => void load()}>Retry</button></div>}
    <div className="blocker-lifecycle-layout"><section className="panel lifecycle-list-panel"><div className="panel-title"><div><h2>{admin ? 'Team blockers' : 'Assigned to me'}</h2><small>{blockers.length} records from the backend</small></div></div><div className="table-search lifecycle-search"><Search size={14} /><input placeholder="Search blockers" value={query} onChange={(e) => setQuery(e.target.value)} /></div>{loading ? <div className="loading-state">Loading blockers…</div> : visible.length ? <div className="lifecycle-blocker-list">{visible.map((b) => <button key={b.id} className={`lifecycle-blocker-option ${selectedId === b.id ? 'selected' : ''}`} onClick={() => setSelectedId(b.id)}><span className="blocker-symbol"><ShieldAlert size={16} /></span><span className="lifecycle-option-content"><b>{b.description}</b><small>Member #{b.memberId} · {b.consecutiveDays} consecutive day{b.consecutiveDays === 1 ? '' : 's'}</small></span>{overdueIds.includes(b.id) && <span className="status-pill">Overdue</span>}</button>)}</div> : <div className="empty-state"><Check size={20} /><b>{admin ? 'No blocker records' : 'No blockers assigned'}</b><p>{admin ? 'Blockers will appear after standups report them.' : 'Ask an administrator to assign a blocker to your member account.'}</p></div>}</section>
      <section className="panel lifecycle-detail-panel">{!selected ? <div className="empty-state"><b>Select a blocker</b><p>Choose a live backend record to inspect its history and available actions.</p></div> : <><div className="panel-title"><div><h2>Blocker #{selected.id}</h2><small>{selected.status} · reported {new Date(selected.firstReportedAt).toLocaleString()}</small></div></div><div className="lifecycle-summary"><div><small>LIFECYCLE STATUS</small><b>{detailLoading ? 'Loading…' : lifecycle?.status ?? 'Unknown'}</b></div><div><small>ASSIGNED TO</small><b>{lifecycle?.assignedMemberId ? members.find((m) => m.id === lifecycle.assignedMemberId)?.name ?? `Member #${lifecycle.assignedMemberId}` : 'Not assigned'}</b></div><div><small>DEADLINE</small><b>{lifecycle?.deadline ? new Date(lifecycle.deadline).toLocaleString() : 'Not set'}</b></div></div>
      {selected.lifecycleStatus === undefined && !history.length && !detailLoading && <div className="api-gap-note">No lifecycle snapshot or history is available for this blocker.</div>}
      {admin && <form className="lifecycle-action-form" onSubmit={assign}><h3>Assign or reassign</h3><div className="lifecycle-form-row"><label>Team member<select required value={assigneeId} onChange={(e) => setAssigneeId(e.target.value)}><option value="">Choose assignee</option>{members.map((m) => <option key={m.id} value={m.id}>{m.name} · {m.email}</option>)}</select></label><label>Optional deadline<input type="datetime-local" value={deadlineValue} onChange={(e) => setDeadlineValue(e.target.value)} /></label><button className="button button-primary" disabled={busy || !actorId || !assigneeId}>Save assignment</button></div></form>}
      {admin && <form className="lifecycle-action-form" onSubmit={saveDeadline}><h3>Change deadline</h3><div className="lifecycle-form-row"><label>New deadline<input required type="datetime-local" value={deadlineValue} onChange={(e) => setDeadlineValue(e.target.value)} /></label><button className="button button-light" disabled={busy || !actorId}>Update deadline</button></div><small>Backend rejects deadline changes made by the assigned developer.</small></form>}
      {!admin && next.length > 0 && <div className="lifecycle-action-form"><h3>Update status</h3><div className="lifecycle-form-row">{next.map((s) => <button className="button button-light" key={s} disabled={busy || !actorId} onClick={() => void status(s)}>{label(s)}</button>)}</div></div>}
      {!admin && ['ASSIGNED', 'IN_PROGRESS', 'BLOCKED'].includes(lifecycle?.status ?? '') && <form className="lifecycle-action-form" onSubmit={resolve}><h3>Resolve blocker</h3><label>Resolution description<textarea required maxLength={10000} rows={2} value={resolution} onChange={(e) => setResolution(e.target.value)} /></label><label>Notes (optional)<textarea maxLength={10000} rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} /></label><button className="button button-primary" disabled={busy || !actorId}>Mark resolved</button></form>}
      {lifecycle?.assignedMemberId === member?.id && <form className="lifecycle-action-form" onSubmit={addComment}><h3>Add comment</h3><label>Comment<textarea required maxLength={10000} rows={2} value={commentText} onChange={(e) => setCommentText(e.target.value)} /></label><button className="button button-light" disabled={busy || !actorId}>Add comment</button></form>}
      <div className="lifecycle-action-form"><div className="panel-title"><div><h3>AI blocker insights</h3><small>Analysis and recommendations returned by the backend</small></div><button className="button button-light button-sm" disabled={aiLoading} onClick={() => void analyzeBlocker()}>{aiLoading ? 'Analyzing…' : 'Analyze blocker'}</button></div>
        {aiError && <p className="api-gap-note">{aiError}</p>}
        {analysis && <div className="backend-note"><span><b>{label(analysis.category)} · {analysis.severity}</b> — {analysis.explanation}<small>Source: {analysis.provider?.toLowerCase().includes('gemini') ? 'Gemini AI' : 'keyword-rule fallback (not AI-generated)'}</small></span></div>}
        {troubleshooting && <><h4>Troubleshooting</h4><p>{troubleshooting.explanation}</p>{troubleshooting.debuggingSteps?.length > 0 && <ol>{troubleshooting.debuggingSteps.map((step, i) => <li key={i}>{step}</li>)}</ol>}</>}
        <h4>Suggested assignees</h4>{recommendations.length ? recommendations.map((item) => <article className="lifecycle-comment" key={item.memberId}><b>{item.name} · {Math.round(item.skillMatchScore)}% match</b><small>{item.openBlockerCount ?? 0} open blockers</small><p>{item.explanation}</p>{admin && <button className="button button-light button-sm" onClick={() => setAssigneeId(String(item.memberId))}>Select for assignment</button>}</article>) : <p className="lifecycle-muted">No developer recommendations returned.</p>}
        <h4>Similar blockers</h4>{similar.length ? similar.map((item) => <p key={item.blockerId}>#{item.blockerId} · {item.description} · {Math.round(item.similarityScore * 100)}% similar</p>) : <p className="lifecycle-muted">No similar blockers returned.</p>}
      </div>
      <div className="lifecycle-timeline"><h3>Comments</h3>{comments.length ? comments.map((c) => <article className="lifecycle-comment" key={c.id}><b>{members.find((m) => m.id === c.authorMemberId)?.name ?? `Member #${c.authorMemberId}`}</b><small>{new Date(c.createdAt).toLocaleString()}</small><p>{c.text}</p></article>) : <p className="lifecycle-muted">No comments recorded.</p>}<h3>History</h3>{history.length ? history.map((h) => <article className="lifecycle-event" key={h.id}><i /><div><b>{label(h.eventType)}</b><small>{new Date(h.occurredAt).toLocaleString()} · {members.find((m) => m.id === h.actorMemberId)?.name ?? `Member #${h.actorMemberId}`}</small>{h.newValue && <p>{h.previousValue ? `${h.previousValue} → ` : ''}{h.newValue}</p>}</div></article>) : <p className="lifecycle-muted">No history yet.</p>}</div>
      </>}</section></div></>
}
