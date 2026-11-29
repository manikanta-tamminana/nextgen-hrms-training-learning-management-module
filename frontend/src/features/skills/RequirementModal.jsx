import { useState } from 'react'
import { skillsApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { FormError, SelectField } from '../../components/ui/form.jsx'
import { IMPORTANCE, SKILL_LEVELS } from '../../utils/constants.js'

const IMPORTANCE_OPTIONS = [3, 2, 1].map((value) => ({ value, label: IMPORTANCE[value].label }))

export default function RequirementModal({ requirement, lists, onClose, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState({
    skillId: requirement?.skillId ?? '', departmentId: requirement?.departmentId ?? '',
    jobRoleId: requirement?.jobRoleId ?? '', requiredLevel: requirement?.requiredLevel ?? 3,
    importance: requirement?.importance ?? 2,
  })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })

  const options = (items, selected) => items
    .filter((item) => item.active !== false || item.id === selected)
    .map((item) => ({ value: item.id, label: item.name }))

  const submit = async (event) => {
    event.preventDefault()
    setFormError(null)
    if (!values.skillId) {
      setErrors({ skillId: 'Select a skill' })
      return
    }
    if (!values.departmentId && !values.jobRoleId) {
      setErrors({})
      setFormError('Choose a department, a job role or both')
      return
    }
    setErrors({})
    setBusy(true)
    const optional = (value) => (value ? Number(value) : null)
    const body = {
      skillId: Number(values.skillId), departmentId: optional(values.departmentId), jobRoleId: optional(values.jobRoleId),
      requiredLevel: Number(values.requiredLevel), importance: Number(values.importance),
    }
    try {
      if (requirement) await skillsApi.requirements.update(requirement.id, body)
      else await skillsApi.requirements.create(body)
      toast.success('Requirement saved')
      onSaved()
      onClose()
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={requirement ? 'Edit requirement' : 'Add requirement'} onClose={onClose}>
      <form onSubmit={submit} noValidate className="space-y-4">
        <FormError message={formError} />
        <SelectField label="Skill" name="skillId" value={values.skillId} onChange={change} error={errors.skillId} required placeholder="Select skill" options={options(lists.skills, requirement?.skillId)} />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <SelectField label="Job role" name="jobRoleId" value={values.jobRoleId} onChange={change} placeholder="Any job role" options={options(lists.jobRoles, requirement?.jobRoleId)} />
          <SelectField label="Department" name="departmentId" value={values.departmentId} onChange={change} placeholder="Any department" options={options(lists.departments, requirement?.departmentId)} />
          <SelectField label="Required level" name="requiredLevel" value={values.requiredLevel} onChange={change} options={SKILL_LEVELS} required />
          <SelectField label="Importance" name="importance" value={values.importance} onChange={change} options={IMPORTANCE_OPTIONS} required />
        </div>
        <p className="text-xs text-muted">Choosing both means the employee must match both.</p>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={busy}>Save requirement</Button>
        </div>
      </form>
    </Modal>
  )
}
