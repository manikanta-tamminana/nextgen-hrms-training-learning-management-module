import { useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { CheckCircle2 } from 'lucide-react'
import { authApi } from '../api/index.js'
import { useAuth } from '../context/auth-context.js'
import { useAsync } from '../hooks/useAsync.js'
import AuthLayout from '../layouts/AuthLayout.jsx'
import Button from '../components/ui/Button.jsx'
import { FormError, SelectField, TextField } from '../components/ui/form.jsx'
import PasswordStrength from '../components/ui/PasswordStrength.jsx'
import { EMPLOYEE_ID_PATTERN, passwordError } from '../utils/validation.js'

const EMPTY = { employeeId: '', name: '', departmentId: '', password: '', confirm: '' }

export default function RegisterPage() {
  const { user } = useAuth()
  const departments = useAsync(authApi.departmentOptions)
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [done, setDone] = useState(null)

  if (user) return <Navigate to="/" replace />

  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })

  const submit = async (event) => {
    event.preventDefault()
    const found = {}
    if (!EMPLOYEE_ID_PATTERN.test(values.employeeId.trim())) found.employeeId = 'Use 2-50 letters, digits, dots, hyphens or underscores'
    if (!values.name.trim()) found.name = 'Name is required'
    if (!values.departmentId) found.departmentId = 'Select your department'
    const weak = passwordError(values.password, values.employeeId)
    if (weak) found.password = weak
    if (values.password !== values.confirm) found.confirm = 'The passwords do not match'
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return

    setBusy(true)
    try {
      const result = await authApi.register({
        employeeId: values.employeeId.trim(),
        name: values.name.trim(),
        departmentId: Number(values.departmentId),
        password: values.password,
      })
      setDone(result.message)
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  const backToSignIn = <>Already have an account? <Link to="/login">Sign in</Link></>

  if (done) {
    return (
      <AuthLayout step={2} title="Registration received" subtitle={done} footer={backToSignIn}>
        <p role="status" className="flex items-center gap-2 rounded-xl border border-success/35 bg-success/10 p-4 text-sm text-success">
          <CheckCircle2 aria-hidden className="size-4 shrink-0" /> You can sign in once your account is approved.
        </p>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout step={1} title="Create an account" subtitle="A reporting officer approves new accounts." footer={backToSignIn}>
      <form onSubmit={submit} noValidate className="auth-fields">
        <FormError message={formError ?? departments.error?.message} />
        <TextField className="auth-half" label="Employee ID" placeholder="Your employee ID" name="employeeId" value={values.employeeId} onChange={change} error={errors.employeeId} autoComplete="username" required />
        <TextField className="auth-half" label="Full name" placeholder="Your full name" name="name" value={values.name} onChange={change} error={errors.name} autoComplete="name" maxLength={150} required />
        <SelectField
          label="Department" name="departmentId" value={values.departmentId} onChange={change} error={errors.departmentId} required
          placeholder={departments.loading ? 'Loading…' : 'Select department'}
          options={(departments.data ?? []).map((d) => ({ value: d.id, label: d.name }))}
        />
        <div className="flex flex-col gap-2">
          <TextField label="Password" placeholder="Enter a password" name="password" type="password" value={values.password} onChange={change} error={errors.password} hint="At least 8 characters" autoComplete="new-password" required />
          <PasswordStrength password={values.password} />
        </div>
        <TextField label="Confirm password" placeholder="Repeat the password" name="confirm" type="password" value={values.confirm} onChange={change} error={errors.confirm} autoComplete="new-password" required />
        <Button type="submit" loading={busy} className="auth-submit">Submit registration</Button>
      </form>
    </AuthLayout>
  )
}
