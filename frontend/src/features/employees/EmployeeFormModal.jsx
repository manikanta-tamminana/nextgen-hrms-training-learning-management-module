import { useState } from 'react'
import { employeesApi } from '../../api/index.js'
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
  })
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
    const body = { name: values.name.trim(), departmentId: Number(values.departmentId) }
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
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={busy}>Save</Button>
        </div>
      </form>
    </Modal>
  )
}
