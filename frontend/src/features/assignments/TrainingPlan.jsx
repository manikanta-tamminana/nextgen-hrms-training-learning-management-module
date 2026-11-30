import { useState } from 'react'
import { CalendarCheck, Plus } from 'lucide-react'
import { assignmentsApi, catalogApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx'
import { Badge, Card } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { FormError, SelectField, TextField } from '../../components/ui/form.jsx'
import { ASSIGNMENT_STATUS } from '../../utils/constants.js'
import { earliestDueDate, formatDate } from '../../utils/format.js'

function EnrollForm({ employeeId, own, listed, onSaved }) {
  const toast = useToast()
  const modules = useAsync(catalogApi.modules.list)
  const [moduleId, setModuleId] = useState('')
  const [dueDate, setDueDate] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const options = (modules.data ?? [])
    .filter((module) => module.active && !listed.has(module.id))
    .map((module) => ({ value: module.id, label: module.name }))

  const submit = async (event) => {
    event.preventDefault()
    setError(null)
    if (!moduleId) {
      setError('Select a training module')
      return
    }
    setBusy(true)
    try {
      onSaved(await assignmentsApi.enroll({ employeeId, moduleId: Number(moduleId), dueDate: dueDate || null }))
      toast.success(own ? 'You are enrolled' : 'Training assigned')
      setModuleId('')
      setDueDate('')
    } catch (failure) {
      setError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="space-y-3 border-t border-line bg-canvas/60 px-5 py-4">
      <FormError message={error ?? modules.error?.message} />
      <div className="flex flex-wrap items-end gap-3">
        <SelectField className="min-w-0 grow basis-56" label={own ? 'Enroll in a module' : 'Assign a module'} value={moduleId} onChange={(e) => setModuleId(e.target.value)} placeholder="Select module" options={options} />
        <TextField label="Due date (optional)" type="date" min={earliestDueDate()} value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
        <Button type="submit" icon={Plus} loading={busy}>{own ? 'Enroll' : 'Assign'}</Button>
      </div>
    </form>
  )
}

/** One person's mandatory and enrolled courses. The server enforces who may change what. */
export default function TrainingPlan({ employeeId }) {
  const { user, isAdmin } = useAuth()
  const toast = useToast()
  const own = user.employeeId === employeeId
  const plan = useAsync((signal) => assignmentsApi.plan(employeeId, signal), employeeId)
  const [cancelling, setCancelling] = useState(null)

  const cancel = async () => {
    await assignmentsApi.cancel(cancelling.enrollmentId)
    toast.success('Enrollment cancelled')
    plan.reload()
  }

  return (
    <Card title="Training plan" icon={CalendarCheck} description="Mandatory and enrolled courses, most urgent first." bodyClassName="p-0">
      <AsyncContent state={plan}>
        {(data) => (
          <>
            {data.items.length === 0 ? (
              <EmptyState icon={CalendarCheck} title="Nothing assigned" message="Mandatory courses and enrollments appear here." />
            ) : (
              <ul className="divide-y divide-line">
                {data.items.map((item) => {
                  const status = ASSIGNMENT_STATUS[item.status]
                  const canCancel = item.enrollmentId && (isAdmin || (own && item.selfChosen))
                  const canStart = own && !item.recordId && ['NOT_STARTED', 'OVERDUE'].includes(item.status)
                  return (
                    <li key={item.moduleId} aria-label={item.module} className="flex flex-wrap items-center gap-3 px-5 py-4 transition-colors hover:bg-raised/50">
                      <div className="min-w-0 grow basis-56">
                        <p className="text-sm font-semibold">{item.module}</p>
                        <p className="mt-0.5 text-xs text-muted">
                          {item.trainingType} · {item.dueDate ? `Due ${formatDate(item.dueDate)}` : 'No due date'}
                          {item.expiredOn && ` · Certificate expired ${formatDate(item.expiredOn)}`}
                          {item.enrollmentId && !item.selfChosen && ` · Assigned by ${item.assignedBy}`}
                        </p>
                      </div>
                      <div className="flex flex-wrap items-center gap-2">
                        {item.mandatory && <Badge tone="serious">Mandatory</Badge>}
                        {item.enrollmentId && <Badge>{item.selfChosen ? 'Self-enrolled' : 'Assigned'}</Badge>}
                        <Badge tone={status.tone} icon={status.icon}>{status.label}</Badge>
                      </div>
                      <div className="flex gap-2">
                        {item.recordId && <Button size="sm" variant="secondary" to={`/records/${item.recordId}`} aria-label={`Open record for ${item.module}`}>Open record</Button>}
                        {canStart && <Button size="sm" to={`/records/new?moduleId=${item.moduleId}`} aria-label={`Add record for ${item.module}`}>Add record</Button>}
                        {canCancel && <Button size="sm" variant="ghost" onClick={() => setCancelling(item)} aria-label={`Cancel enrollment in ${item.module}`}>Cancel</Button>}
                      </div>
                    </li>
                  )
                })}
              </ul>
            )}
            {(own || isAdmin) && (
              <EnrollForm
                employeeId={employeeId} own={own} onSaved={plan.setData}
                // Enrolled or finished courses cannot be enrolled in again.
                listed={new Set(data.items.filter((i) => i.enrollmentId || i.status === 'COMPLETED').map((i) => i.moduleId))}
              />
            )}
          </>
        )}
      </AsyncContent>
      {cancelling && (
        <ConfirmDialog
          title="Cancel this enrollment?"
          message={`${cancelling.module}${cancelling.mandatory ? ' stays on the list because it is mandatory.' : ' will be removed from the plan. Training records are kept.'}`}
          confirmLabel="Cancel enrollment" onConfirm={cancel} onClose={() => setCancelling(null)}
        />
      )}
    </Card>
  )
}
