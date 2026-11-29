import { useState } from 'react'
import { ListChecks, Pencil, Plus, Trash2 } from 'lucide-react'
import { catalogApi, skillsApi } from '../api/index.js'
import { useToast } from '../context/toast-context.js'
import { useAsync } from '../hooks/useAsync.js'
import Button from '../components/ui/Button.jsx'
import ConfirmDialog from '../components/ui/ConfirmDialog.jsx'
import { Badge, Card, PageHeader } from '../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../components/ui/feedback.jsx'
import { Table, Td, Th } from '../components/ui/table.jsx'
import RequirementModal from '../features/skills/RequirementModal.jsx'
import { IMPORTANCE, SKILL_LEVELS } from '../utils/constants.js'

const SELECT = 'rounded-lg border border-line bg-white px-3 py-2 text-sm shadow-sm transition-all hover:border-brand-300 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/15'

export default function RequirementsPage() {
  const toast = useToast()
  const state = useAsync(async (signal) => {
    const [requirements, skills, jobRoles, departments] = await Promise.all([
      skillsApi.requirements.list(signal), catalogApi.skills.list(signal),
      catalogApi.jobRoles.list(signal), catalogApi.departments.list(signal),
    ])
    return { requirements, skills, jobRoles, departments }
  })
  const [jobRoleId, setJobRoleId] = useState('')
  const [departmentId, setDepartmentId] = useState('')
  const [editing, setEditing] = useState(null) // a requirement, or 'new'
  const [deleting, setDeleting] = useState(null)
  const data = state.data
  const ready = data && data.skills.some((s) => s.active)

  const remove = async () => {
    await skillsApi.requirements.remove(deleting.id)
    toast.success('Requirement removed')
    state.reload()
  }

  return (
    <>
      <PageHeader
        title="Skill requirements"
        description="The level each job role or department needs. Where several apply, the highest counts."
        actions={<Button icon={Plus} disabled={!ready} onClick={() => setEditing('new')}>Add requirement</Button>}
      />
      <Card bodyClassName="p-0">
        <AsyncContent state={state}>
          {({ requirements, jobRoles, departments, skills }) => {
            const shown = requirements.filter((r) =>
              (!jobRoleId || r.jobRoleId === Number(jobRoleId)) && (!departmentId || r.departmentId === Number(departmentId)))
            return (
              <>
                <div className="flex flex-wrap gap-2 border-b border-line p-4">
                  <select aria-label="Filter by job role" className={SELECT} value={jobRoleId} onChange={(e) => setJobRoleId(e.target.value)}>
                    <option value="">All job roles</option>
                    {jobRoles.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
                  </select>
                  <select aria-label="Filter by department" className={SELECT} value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
                    <option value="">All departments</option>
                    {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
                  </select>
                </div>
                {shown.length === 0 ? (
                  <EmptyState
                    icon={ListChecks}
                    title={requirements.length ? 'Nothing matches these filters' : 'No requirements yet'}
                    message={skills.some((s) => s.active) ? 'Add what a job role or department needs.' : 'First create skills in the training catalog.'}
                    action={!skills.some((s) => s.active) && <Button size="sm" to="/catalog?tab=skills">Open the skill list</Button>}
                  />
                ) : (
                  <Table
                    caption="Skill requirements"
                    head={<><Th>Skill</Th><Th>Job role</Th><Th>Department</Th><Th>Level</Th><Th>Importance</Th><Th><span className="sr-only">Actions</span></Th></>}
                  >
                    {shown.map((r) => (
                      <tr key={r.id} className="hover:bg-canvas/60">
                        <Td className="font-semibold">{r.skill}</Td>
                        <Td>{r.jobRole ?? <span className="text-muted">Any</span>}</Td>
                        <Td>{r.department ?? <span className="text-muted">Any</span>}</Td>
                        <Td className="whitespace-nowrap">{SKILL_LEVELS[r.requiredLevel - 1].label}</Td>
                        <Td><Badge tone={IMPORTANCE[r.importance].tone}>{IMPORTANCE[r.importance].label}</Badge></Td>
                        <Td>
                          <div className="flex justify-end gap-1.5">
                            <Button variant="secondary" size="sm" icon={Pencil} aria-label={`Edit requirement for ${r.skill}`} onClick={() => setEditing(r)}>Edit</Button>
                            <Button variant="secondary" size="sm" icon={Trash2} aria-label={`Remove requirement for ${r.skill}`} onClick={() => setDeleting(r)}>Remove</Button>
                          </div>
                        </Td>
                      </tr>
                    ))}
                  </Table>
                )}
              </>
            )
          }}
        </AsyncContent>
      </Card>
      {editing && <RequirementModal requirement={editing === 'new' ? null : editing} lists={data} onClose={() => setEditing(null)} onSaved={state.reload} />}
      {deleting && (
        <ConfirmDialog title="Remove requirement?" message={`${deleting.skill} will no longer be required for this target.`} confirmLabel="Remove" onConfirm={remove} onClose={() => setDeleting(null)} />
      )}
    </>
  )
}
