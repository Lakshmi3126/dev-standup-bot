import { FormEvent, useState } from 'react'
import { Boxes, Plus, ShieldAlert } from 'lucide-react'
import { api, apiMessage } from './api'
import { useApp, EmptyState, ErrorCard, Field, Loading, PageHeading, Panel, PanelTitle, useLoad } from './App'
import type { Member, Task } from './types'

export default function TaskAssignments({ audience }: { audience: 'lead' | 'developer' }) {
  const isLead = audience === 'lead'
  const { team, member, notify } = useApp()
  const tasksUrl = !team ? null : isLead ? `/api/teams/${team.id}/tasks` : member ? `/api/teams/${team.id}/members/${member.id}/tasks` : null
  const tasks = useLoad<Task[]>(tasksUrl, [team?.id, member?.id, audience])
  const members = useLoad<Member[]>(isLead && team ? `/api/teams/${team.id}/members` : null, [team?.id, isLead])
  const states: Task['status'][] = ['TODO', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED']
  const [form, setForm] = useState({ title: '', description: '', assignedMemberId: '', priority: 'MEDIUM', status: 'TODO', dueDate: '' })
  const [editing, setEditing] = useState<Task | null>(null)
  const [saving, setSaving] = useState(false)
  const [filter, setFilter] = useState('ALL')
  function clearForm() { setEditing(null); setForm({ title: '', description: '', assignedMemberId: '', priority: 'MEDIUM', status: 'TODO', dueDate: '' }) }
  function editTask(task: Task) { setEditing(task); setForm({ title: task.title, description: task.description ?? '', assignedMemberId: String(task.assignedMemberId), priority: task.priority, status: task.status, dueDate: task.dueDate ?? '' }) }
  async function save(e: FormEvent) {
    e.preventDefault()
    if (!team) return
    setSaving(true)
    const body = { title: form.title, description: form.description || null, assignedMemberId: Number(form.assignedMemberId), priority: form.priority, status: form.status, dueDate: form.dueDate || null }
    try {
      if (editing) await api.put(`/api/teams/${team.id}/tasks/${editing.id}`, body)
      else await api.post(`/api/teams/${team.id}/tasks`, body)
      notify(editing ? 'Task updated.' : 'Task created.')
      clearForm()
      tasks.reload()
    } catch (error) { notify(apiMessage(error), 'error') } finally { setSaving(false) }
  }
  async function deleteTask(task: Task) {
    if (!team || !window.confirm(`Delete “${task.title}”?`)) return
    try { await api.delete(`/api/teams/${team.id}/tasks/${task.id}`); notify('Task deleted.'); tasks.reload() }
    catch (error) { notify(apiMessage(error), 'error') }
  }
  const visible = (tasks.data ?? []).filter((task) => filter === 'ALL' || task.status === filter)
  const statusLabel = (value: string) => value.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase())
  const shortDate = (value?: string | null) => value ? new Date(`${value.slice(0, 10)}T00:00:00`).toLocaleDateString('en', { month: 'short', day: 'numeric', year: 'numeric' }) : '—'

  return <><PageHeading eyebrow="LIVE TASKS" title={isLead ? 'Task assignments' : 'My assigned tasks'} subtitle={isLead ? 'Create, assign, and track work from the backend.' : `Tasks assigned to ${member?.name ?? 'your member account'}.`} right={isLead ? <button className="button button-primary" onClick={clearForm}><Plus size={15} /> Create task</button> : undefined} />
    {tasks.error && <ErrorCard text={tasks.error} retry={tasks.reload} />}
    {members.error && isLead && <ErrorCard text={members.error} retry={members.reload} />}
    <div className="task-toolbar"><div className="filter-chips"><select value={filter} onChange={(e) => setFilter(e.target.value)} aria-label="Filter tasks by status"><option value="ALL">All statuses</option>{states.map((s) => <option key={s}>{s}</option>)}</select></div><span>{visible.length} live task{visible.length === 1 ? '' : 's'}</span></div>
    {isLead && <Panel><PanelTitle title={editing ? `Edit task #${editing.id}` : 'Create and assign a task'} hint="Changes are saved through the Spring Boot task API." /><form className="feature-form-grid" onSubmit={save}>
      <Field label="Task title"><input required maxLength={150} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} /></Field>
      <Field label="Assignee"><select required value={form.assignedMemberId} onChange={(e) => setForm({ ...form, assignedMemberId: e.target.value })}><option value="">Select team member</option>{(members.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}</select></Field>
      <Field label="Priority"><select value={form.priority} onChange={(e) => setForm({ ...form, priority: e.target.value })}>{['LOW', 'MEDIUM', 'HIGH', 'URGENT'].map((p) => <option key={p}>{p}</option>)}</select></Field>
      <Field label="Status"><select value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value })}>{states.map((s) => <option key={s}>{s}</option>)}</select></Field>
      <Field label="Due date"><input type="date" value={form.dueDate} onChange={(e) => setForm({ ...form, dueDate: e.target.value })} /></Field>
      <Field label="Description"><textarea rows={3} maxLength={2000} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} /></Field>
      <div className="form-actions"><button className="button button-primary" disabled={saving || !members.data?.length}>{saving ? 'Saving…' : editing ? 'Save changes' : 'Create task'}</button>{editing && <button type="button" className="button button-light" onClick={clearForm}>Cancel</button>}</div>
    </form></Panel>}
    {tasks.loading ? <Loading label="Loading tasks from backend…" /> : visible.length ? <div className="task-board">{(filter === 'ALL' ? states : states.filter((s) => s === filter)).map((state) => { const items = visible.filter((task) => task.status === state); return <Panel className="task-column" key={state}><div className="task-column-title"><b>{statusLabel(state)}</b><span>{items.length}</span></div>{items.length ? <div className="demo-task-list">{items.map((task) => <article className="demo-task-card" key={task.id}><div className="demo-task-card-top"><span>#{task.id}</span><span className={`priority-tag priority-${task.priority.toLowerCase()}`}>{task.priority}</span></div><b>{task.title}</b><p>{task.description || 'No description'}</p><div className="demo-task-meta"><span>{task.assignedMemberName}</span><span>Due {shortDate(task.dueDate)}</span></div>{isLead && <div className="form-actions"><button className="button button-light button-sm" onClick={() => editTask(task)}>Edit</button><button className="button button-light button-sm" onClick={() => void deleteTask(task)}>Delete</button></div>}</article>)}</div> : <div className="task-column-empty"><div className="empty-icon"><Boxes size={18} /></div><b>No tasks in this status</b></div>}</Panel> })}</div> : !tasks.error && <Panel><EmptyState icon={<Boxes size={20} />} title="No tasks returned by the backend" text={isLead ? 'Create a task above to get started.' : 'An ADMIN can assign a task to your member account.'} /></Panel>}
    {!isLead && <div className="read-only-bar"><ShieldAlert size={16} /><span>Task editing, reassignment, and deletion are ADMIN-only in the backend. This view shows your live assigned tasks.</span></div>}
  </>
}
