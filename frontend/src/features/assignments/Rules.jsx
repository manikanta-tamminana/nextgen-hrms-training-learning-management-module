import { useState } from 'react'
import { ClipboardList, Pencil, Plus, Trash2 } from 'lucide-react'
import { assignmentsApi, catalogApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx'
import { Badge, Card } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { Table, Td, Th } from '../../components/ui/table.jsx'
import { formatDate } from '../../utils/format.js'
import RuleModal from './RuleModal.jsx'

const target = (rule) => [rule.jobRole, rule.department].filter(Boolean).join(' in ') || 'Everyone'

export default function Rules() {
  const toast = useToast()
  const state = useAsync(async (signal) => {
    const [rules, modules, jobRoles, departments] = await Promise.all([
      assignmentsApi.rules.list(signal), catalogApi.modules.list(signal),
      catalogApi.jobRoles.list(signal), catalogApi.departments.list(signal),
    ])
    return { rules, modules, jobRoles, departments }
  })
  const [editing, setEditing] = useState(null) // a rule, or 'new'
  const [deleting, setDeleting] = useState(null)

  const remove = async () => {
    await assignmentsApi.rules.remove(deleting.id)
    toast.success('Rule removed')
    state.reload()
  }

  return (
    <Card
      title="Mandatory training" description="Applies automatically to everyone who matches, including new joiners." bodyClassName="p-0"
      actions={<Button size="sm" icon={Plus} disabled={!state.data} onClick={() => setEditing('new')}>Add rule</Button>}
    >
      <AsyncContent state={state}>
        {({ rules }) => rules.length === 0 ? (
          <EmptyState icon={ClipboardList} title="No mandatory training yet" message="Add a rule to require a module." />
        ) : (
          <Table caption="Mandatory training rules" head={<><Th>Module</Th><Th>Required of</Th><Th>Due within</Th><Th>Starts</Th><Th>State</Th><Th><span className="sr-only">Actions</span></Th></>}>
            {rules.map((rule) => (
              <tr key={rule.id}>
                <Td label="Module" className="font-semibold">{rule.module}</Td>
                <Td label="Required of">{target(rule)}</Td>
                <Td label="Due within">{rule.dueWithinDays} days</Td>
                <Td label="Starts" className="whitespace-nowrap">{formatDate(rule.startDate)}</Td>
                <Td label="State"><Badge tone={rule.active ? 'success' : 'neutral'}>{rule.active ? 'Active' : 'Inactive'}</Badge></Td>
                <Td>
                  <div className="flex flex-wrap justify-end gap-1.5">
                    <Button variant="secondary" size="sm" icon={Pencil} aria-label={`Edit rule for ${rule.module}`} onClick={() => setEditing(rule)}>Edit</Button>
                    <Button variant="secondary" size="sm" icon={Trash2} aria-label={`Remove rule for ${rule.module}`} onClick={() => setDeleting(rule)}>Remove</Button>
                  </div>
                </Td>
              </tr>
            ))}
          </Table>
        )}
      </AsyncContent>
      {editing && <RuleModal rule={editing === 'new' ? null : editing} lists={state.data} onClose={() => setEditing(null)} onSaved={state.reload} />}
      {deleting && <ConfirmDialog title="Remove rule?" message={`${deleting.module} will no longer be mandatory for ${target(deleting)}. Records are kept.`} confirmLabel="Remove" onConfirm={remove} onClose={() => setDeleting(null)} />}
    </Card>
  )
}
