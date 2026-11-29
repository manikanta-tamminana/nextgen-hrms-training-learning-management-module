import { useState } from 'react'
import { KeyRound } from 'lucide-react'
import { useAuth } from '../context/auth-context.js'
import { useToast } from '../context/toast-context.js'
import Button from '../components/ui/Button.jsx'
import { Card, PageHeader } from '../components/ui/display.jsx'
import { FormError, TextField } from '../components/ui/form.jsx'
import Avatar from '../components/ui/Avatar.jsx'
import PasswordStrength from '../components/ui/PasswordStrength.jsx'
import { ROLE_LABEL } from '../utils/constants.js'
import { passwordError } from '../utils/validation.js'

const EMPTY = { currentPassword: '', newPassword: '', confirm: '' }

export default function ProfilePage() {
  const { user, changePassword } = useAuth()
  const toast = useToast()
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })

  const submit = async (event) => {
    event.preventDefault()
    const found = {}
    if (!values.currentPassword) found.currentPassword = 'Enter your current password'
    const weak = passwordError(values.newPassword, user.employeeId)
    if (weak) found.newPassword = weak
    if (values.newPassword !== values.confirm) found.confirm = 'The passwords do not match'
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return
    setBusy(true)
    try {
      await changePassword({ currentPassword: values.currentPassword, newPassword: values.newPassword })
      setValues(EMPTY)
      toast.success('Password changed. Other sessions were signed out.')
    } catch (failure) {
      setFormError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="My profile" />
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card title="Details" className="self-start">
          <div className="mb-5 flex items-center gap-4">
            <Avatar name={user.name} size="lg" />
            <div>
              <p className="text-lg font-bold">{user.name}</p>
              <p className="text-sm text-muted">{ROLE_LABEL[user.role]}</p>
            </div>
          </div>
          <dl className="space-y-3 text-sm">
            {[['Name', user.name], ['Employee ID', user.employeeId], ['Department', user.department ?? '—'], ['Role', ROLE_LABEL[user.role]]].map(([label, value]) => (
              <div key={label} className="flex justify-between gap-4 border-b border-line pb-2">
                <dt className="text-muted">{label}</dt>
                <dd className="text-right font-semibold">{value}</dd>
              </div>
            ))}
          </dl>
        </Card>
        <Card title="Change password">
          <form onSubmit={submit} noValidate className="space-y-4">
            <FormError message={formError} />
            <TextField label="Current password" name="currentPassword" type="password" autoComplete="current-password" value={values.currentPassword} onChange={change} error={errors.currentPassword} required />
            <TextField label="New password" name="newPassword" type="password" autoComplete="new-password" value={values.newPassword} onChange={change} error={errors.newPassword} hint="At least 8 characters" required />
            <PasswordStrength password={values.newPassword} />
            <TextField label="Confirm new password" name="confirm" type="password" autoComplete="new-password" value={values.confirm} onChange={change} error={errors.confirm} required />
            <Button type="submit" icon={KeyRound} loading={busy}>Change password</Button>
          </form>
        </Card>
      </div>
    </>
  )
}
