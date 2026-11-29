import { useState } from 'react'
import { catalogApi, employeesApi } from '../../api/index.js'
import { useAsync } from '../../hooks/useAsync.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { FormError, SelectField, TextField } from '../../components/ui/form.jsx'
import { EMPLOYEE_ID_PATTERN } from '../../utils/validation.js'

/** Adds a directory entry, or edits one when `employee` is given. */
export default function EmployeeFormModal({ employee, departments, onClose, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState({
    employeeId: employee?.employeeId ?? '', name: employee?.name ?? '', departmentId: employee?.departmentId ?? '',
    jobRoleId: employee?.jobRoleId ?? '',
  })
  const jobRoles = useAsync(catalogApi.jobRoles.list)
  const jobRoleOptions = (jobRoles.data ?? [])
    .filter((role) => role.active || role.id === employee?.jobRoleId)
    .map((role) => ({ value: role.id, label: role.name }))
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })

  const submit = async (event) => {
    event.preventDefault()
    const found = {}
    if (!employee && !EMPLOYEE_ID_PATTERN.test(values.employeeId.trim())) found.employeeId = 'Use 2-50 letters, digits, dots, hyphens or underscores'
    if (!values.name.trim()) found.name = 'Name is required'
    if (!values.departmentId) found.departmentId = 'Select a department'
    setErrors(found)
    if (Object.keys(found).length > 0) return
    setBusy(true)
    const body = {
      name: values.name.trim(),
      departmentId: Number(values.departmentId),
      jobRoleId: values.jobRoleId ? Number(values.jobRoleId) : null,
    }
    try {
      if (employee) await employeesApi.update(employee.employeeId, body)
      else await employeesApi.create({ ...body, employeeId: values.employeeId.trim() })
      toast.success(employee ? 'Employee updated' : 'Employee added')
      onSaved()
      onClose()
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={employee ? 'Edit employee' : 'Add employee'} onClose={onClose}>
      <form onSubmit={submit} noValidate className="space-y-4">
        <FormError message={formError} />
        <TextField label="Employee ID" name="employeeId" value={values.employeeId} onChange={change} error={errors.employeeId} disabled={Boolean(employee)} required />
        <TextField label="Full name" name="name" value={values.name} onChange={change} error={errors.name} maxLength={150} required />
        <SelectField label="Department" name="departmentId" value={values.departmentId} onChange={change} error={errors.departmentId} required placeholder="Select department" options={departments.map((d) => ({ value: d.id, label: d.name }))} />
        {/* Shown once loaded, so saving can never silently clear an existing job role. */}
        {jobRoles.data && (
          <SelectField label="Job role" name="jobRoleId" value={values.jobRoleId} onChange={change} error={errors.jobRoleId} placeholder="No job role" options={jobRoleOptions} hint="Decides which skills are required" />
        )}
        <FormError message={jobRoles.error?.message} />
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={busy} disabled={!jobRoles.data}>Save</Button>
        </div>
      </form>
    </Modal>
  )
}
