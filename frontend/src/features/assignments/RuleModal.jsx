import { useState } from 'react'
import { assignmentsApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { FormError, SelectField, TextField } from '../../components/ui/form.jsx'

export default function RuleModal({ rule, lists, onClose, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState({
    moduleId: rule?.moduleId ?? '', jobRoleId: rule?.jobRoleId ?? '', departmentId: rule?.departmentId ?? '',
    dueWithinDays: rule?.dueWithinDays ?? 30, startDate: rule?.startDate ?? '', active: rule?.active ?? true,
  })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const change = (event) => {
    const { name, type, checked, value } = event.target
    setValues({ ...values, [name]: type === 'checkbox' ? checked : value })
  }
  const options = (items, selected) => items
    .filter((item) => item.active !== false || item.id === selected)
    .map((item) => ({ value: item.id, label: item.name }))

  const submit = async (event) => {
    event.preventDefault()
    const found = {}
    const days = Number(values.dueWithinDays)
    if (!values.moduleId) found.moduleId = 'Select a training module'
    if (!Number.isInteger(days) || days < 1 || days > 365) found.dueWithinDays = 'Days must be from 1 to 365'
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return
    setBusy(true)
    const optional = (value) => (value ? Number(value) : null)
    const body = {
      moduleId: Number(values.moduleId), jobRoleId: optional(values.jobRoleId), departmentId: optional(values.departmentId),
      dueWithinDays: days, startDate: values.startDate || null, active: values.active,
    }
    try {
      if (rule) await assignmentsApi.rules.update(rule.id, body)
      else await assignmentsApi.rules.create(body)
      toast.success('Rule saved')
      onSaved()
      onClose()
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={rule ? 'Edit mandatory training' : 'Add mandatory training'} onClose={onClose}>
      <form onSubmit={submit} noValidate className="space-y-4">
        <FormError message={formError} />
        <SelectField label="Training module" name="moduleId" value={values.moduleId} onChange={change} error={errors.moduleId} required placeholder="Select module" options={options(lists.modules, rule?.moduleId)} />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <SelectField label="Job role" name="jobRoleId" value={values.jobRoleId} onChange={change} placeholder="Any job role" options={options(lists.jobRoles, rule?.jobRoleId)} />
          <SelectField label="Department" name="departmentId" value={values.departmentId} onChange={change} placeholder="Any department" options={options(lists.departments, rule?.departmentId)} />
          <TextField label="Due within (days)" name="dueWithinDays" type="number" min="1" max="365" value={values.dueWithinDays} onChange={change} error={errors.dueWithinDays} required />
          <TextField label="Starts on" name="startDate" type="date" value={values.startDate} onChange={change} hint="Empty means today" />
        </div>
        <p className="text-xs text-muted">Leave both targets empty to require it of everyone. The days count from the start date, or from when an employee was added if that is later.</p>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" name="active" checked={values.active} onChange={change} className="size-4" />
          Active
        </label>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={busy}>Save rule</Button>
        </div>
      </form>
    </Modal>
  )
}
