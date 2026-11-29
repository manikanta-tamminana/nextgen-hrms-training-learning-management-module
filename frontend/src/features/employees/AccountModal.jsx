import { useState } from 'react'
import { employeesApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { FormError, SelectField, TextField } from '../../components/ui/form.jsx'
import { ROLE_LABEL } from '../../utils/constants.js'
import { passwordError } from '../../utils/validation.js'

const ROLE_OPTIONS = Object.entries(ROLE_LABEL).map(([value, label]) => ({ value, label })).reverse()

/** mode "approve" assigns a role to a registration; "provision" sets a login and password. */
export default function AccountModal({ mode, employee, onClose, onSaved }) {
  const approving = mode === 'approve'
  const toast = useToast()
  const [role, setRole] = useState(employee.accountStatus === 'ACTIVE' ? employee.role : 'USER')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event) => {
    event.preventDefault()
    const weak = approving ? null : passwordError(password, employee.employeeId)
    setError(weak)
    if (weak) return
    setBusy(true)
    try {
      if (approving) await employeesApi.approve(employee.employeeId, role)
      else await employeesApi.provision(employee.employeeId, { password, role })
      toast.success(approving ? `${employee.name} approved` : `Login saved for ${employee.name}`)
      onSaved()
      onClose()
    } catch (failure) {
      setError(failure.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={approving ? `Approve ${employee.name}` : `Login for ${employee.name}`} onClose={onClose}>
      <form onSubmit={submit} noValidate className="space-y-4">
        <FormError message={error} />
        <SelectField label="Role" value={role} onChange={(e) => setRole(e.target.value)} options={ROLE_OPTIONS} required />
        {!approving && (
          <TextField label="New password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" hint="Share it securely. Any current sessions are signed out." required />
        )}
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={busy}>{approving ? 'Approve' : 'Save login'}</Button>
        </div>
      </form>
    </Modal>
  )
}
