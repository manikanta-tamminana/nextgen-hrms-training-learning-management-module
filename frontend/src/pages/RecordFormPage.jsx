import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { Save } from 'lucide-react'
import { catalogApi, employeesApi, recordsApi } from '../api/index.js'
import { useAuth } from '../context/auth-context.js'
import { useToast } from '../context/toast-context.js'
import { useAsync } from '../hooks/useAsync.js'
import Button from '../components/ui/Button.jsx'
import { Card, PageHeader } from '../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../components/ui/feedback.jsx'
import { FormError, SelectField, TextArea, TextField } from '../components/ui/form.jsx'
import FileField from '../features/records/FileField.jsx'
import { latestIssueDate } from '../utils/format.js'
import { recordErrors } from '../utils/validation.js'

/** People a record can be entered for: staff with a login, or listed without one. */
const STAFF = new Set(['ACTIVE', 'NO_ACCOUNT'])
const STAFF_SHOWN = 100

async function loadStaff(user, requestedId, signal) {
  const page = await employeesApi.search({ size: STAFF_SHOWN }, signal)
  const people = page.items.filter((e) => STAFF.has(e.accountStatus) && e.employeeId !== user.employeeId)
  // Someone chosen on their own page may not be among the first ones listed.
  if (requestedId && requestedId !== user.employeeId && !people.some((e) => e.employeeId === requestedId)) {
    const requested = await employeesApi.get(requestedId, signal)
    if (STAFF.has(requested.accountStatus)) people.unshift(requested)
  }
  return { people, more: page.totalElements > STAFF_SHOWN }
}

const EMPTY = {
  moduleId: '', instructorId: '', status: '', certificateNumber: '', issueDate: '', expiryDate: '', remarks: '', file: null,
}

function fromRecord(record) {
  return {
    ...EMPTY,
    moduleId: String(record.moduleId),
    instructorId: record.instructorId ? String(record.instructorId) : '',
    status: record.status,
    certificateNumber: record.certificateNumber ?? '',
    issueDate: record.issueDate ?? '',
    expiryDate: record.expiryDate ?? '',
    remarks: record.remarks ?? '',
  }
}

/** Active items, plus the one already on the record even if it has since been retired. */
function choices(items, selectedId, describe) {
  return items
    .filter((item) => item.active || String(item.id) === selectedId)
    .map((item) => ({ value: item.id, label: describe(item) }))
}

function RecordForm({ record, modules, instructors, staff, initialModuleId, initialEmployeeId }) {
  const editing = Boolean(record)
  const navigate = useNavigate()
  const toast = useToast()
  const [values, setValues] = useState(() => {
    if (record) return fromRecord(record)
    // A training plan links here with the module already chosen.
    const offered = modules.some((m) => m.active && String(m.id) === initialModuleId)
    return offered ? { ...EMPTY, moduleId: initialModuleId } : EMPTY
  })
  // Empty means the signed-in person.
  const [employeeId, setEmployeeId] = useState(
    () => (staff?.people.some((e) => e.employeeId === initialEmployeeId) ? initialEmployeeId : ''),
  )
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)

  const completed = values.status === 'COMPLETED'
  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })
  const selectedModule = modules.find((m) => String(m.id) === values.moduleId)

  const submit = async (event) => {
    event.preventDefault()
    const found = recordErrors(values, { completed, requireFile: completed && !editing })
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return

    const data = {
      moduleId: Number(values.moduleId),
      instructorId: Number(values.instructorId),
      certificateNumber: completed ? values.certificateNumber.trim() : null,
      issueDate: completed ? values.issueDate : null,
      expiryDate: completed ? values.expiryDate || null : null,
      remarks: values.remarks.trim() || null,
    }
    setBusy(true)
    try {
      const saved = editing
        ? await recordsApi.update(record.id, data)
        : await recordsApi.create(
          { ...data, status: values.status, employeeId: employeeId || null },
          completed ? values.file : null,
        )
      toast.success(editing ? 'Record updated' : 'Training record saved')
      navigate(`/records/${saved.id}`, { replace: true })
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
      setBusy(false)
    }
  }

  return (
    <Card className="max-w-3xl">
      <form onSubmit={submit} noValidate className="space-y-5">
        <FormError message={formError} />
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
          {staff && (
            <SelectField
              label="Employee" name="employeeId" value={employeeId} onChange={(e) => setEmployeeId(e.target.value)}
              error={errors.employeeId} className="md:col-span-2"
              options={[
                { value: '', label: 'Myself' },
                ...staff.people.map((e) => ({ value: e.employeeId, label: `${e.name} (${e.employeeId})` })),
              ]}
              hint={staff.more
                ? `Only the first ${STAFF_SHOWN} are listed. For anyone else, start from their page under Employees.`
                : 'A certificate you enter for someone else still needs review.'}
            />
          )}
          <SelectField
            label="Training module" name="moduleId" value={values.moduleId} onChange={change} error={errors.moduleId} required
            placeholder="Select module" options={choices(modules, values.moduleId, (m) => m.name)}
            hint={selectedModule ? `Type: ${selectedModule.type}` : undefined}
          />
          <SelectField
            label="Instructor" name="instructorId" value={values.instructorId} onChange={change} error={errors.instructorId} required
            placeholder="Select instructor"
            options={choices(instructors, values.instructorId, (i) => (i.organization ? `${i.name} (${i.organization})` : i.name))}
          />
          {!editing && (
            <SelectField
              label="Status" name="status" value={values.status} onChange={change} error={errors.status} required
              placeholder="Select status"
              options={[{ value: 'IN_PROGRESS', label: 'In progress' }, { value: 'COMPLETED', label: 'Completed' }]}
            />
          )}
          {completed && (
            <>
              <TextField label="Certificate number" name="certificateNumber" value={values.certificateNumber} onChange={change} error={errors.certificateNumber} maxLength={100} required />
              <TextField label="Issue date" name="issueDate" type="date" max={latestIssueDate()} value={values.issueDate} onChange={change} error={errors.issueDate} required />
              <TextField label="Valid until" name="expiryDate" type="date" min={values.issueDate} value={values.expiryDate} onChange={change} error={errors.expiryDate} hint="Optional" />
              {!editing && (
                <FileField error={errors.file} onSelect={(file) => setValues((current) => ({ ...current, file }))} />
              )}
            </>
          )}
        </div>
        <TextArea label="Remarks" name="remarks" value={values.remarks} onChange={change} error={errors.remarks} maxLength={2000} />
        <div className="flex gap-2 border-t border-line pt-4">
          <Button type="submit" icon={Save} loading={busy}>{editing ? 'Save changes' : 'Save record'}</Button>
          <Button variant="secondary" to={editing ? `/records/${record.id}` : '/records'}>Cancel</Button>
        </div>
      </form>
    </Card>
  )
}

export default function RecordFormPage() {
  const { id } = useParams()
  const { user, isAdmin } = useAuth()
  const [params] = useSearchParams()
  const requestedEmployee = params.get('employeeId')
  const state = useAsync(async (signal) => {
    const [modules, instructors, record, staff] = await Promise.all([
      catalogApi.modules.list(signal),
      catalogApi.instructors.list(signal),
      id ? recordsApi.get(id, signal) : Promise.resolve(null),
      !id && isAdmin ? loadStaff(user, requestedEmployee, signal) : Promise.resolve(null),
    ])
    return { modules, instructors, record, staff }
  }, `${id ?? 'new'}:${requestedEmployee ?? ''}`)

  return (
    <>
      <PageHeader
        title={id ? `Edit record #${id}` : 'New training record'}
        description={id ? undefined : isAdmin
          ? 'Enter training for yourself or for an employee.'
          : `This record will be saved for ${user.name} (${user.employeeId}).`}
      />
      <AsyncContent state={state}>
        {({ modules, instructors, record, staff }) => {
          const manageable = record && (record.employeeId === user.employeeId || (isAdmin && record.enteredByOfficer))
          if (record && (!manageable || !['IN_PROGRESS', 'REJECTED'].includes(record.displayStatus))) {
            return (
              <EmptyState
                title="This record cannot be edited"
                message="A record can be edited while it is in progress or rejected, by its owner, or by an officer if an officer entered it."
                action={<Link className="text-sm font-semibold text-primary underline" to={`/records/${record.id}`}>Back to the record</Link>}
              />
            )
          }
          if (!instructors.some((i) => i.active) || !modules.some((m) => m.active)) {
            return (
              <Card>
                <EmptyState
                  title="The training catalog is incomplete"
                  message={isAdmin
                    ? 'Add at least one active instructor and module before creating records.'
                    : 'Ask a reporting officer to add instructors and modules.'}
                  action={isAdmin && <Button to="/catalog?tab=instructors" size="sm">Open the catalog</Button>}
                />
              </Card>
            )
          }
          return (
            <RecordForm
              record={record} modules={modules} instructors={instructors} staff={staff}
              initialModuleId={params.get('moduleId')} initialEmployeeId={requestedEmployee}
            />
          )
        }}
      </AsyncContent>
    </>
  )
}
