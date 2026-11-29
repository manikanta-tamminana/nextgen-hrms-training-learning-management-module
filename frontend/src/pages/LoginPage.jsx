import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../context/auth-context.js'
import AuthLayout from '../layouts/AuthLayout.jsx'
import Button from '../components/ui/Button.jsx'
import { FormError, TextField } from '../components/ui/form.jsx'

export default function LoginPage() {
  const { user, login } = useAuth()
  const location = useLocation()
  const [values, setValues] = useState({ employeeId: '', password: '' })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  // Remounts the message on each failure, so it shakes again.
  const [failures, setFailures] = useState(0)

  // Only ever redirect to a path inside this application.
  const from = location.state?.from
  if (user) return <Navigate to={from?.startsWith('/') ? from : '/'} replace />

  const change = (event) => setValues({ ...values, [event.target.name]: event.target.value })

  const submit = async (event) => {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(values)
    } catch (failure) {
      setError(failure.message)
      setFailures((count) => count + 1)
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Sign in" subtitle={<>or <Link to="/register">create an account</Link></>}>
      <form onSubmit={submit}>
        <FormError key={failures} message={error} />
        <TextField label="Employee ID" placeholder="Employee ID" name="employeeId" value={values.employeeId} onChange={change} autoComplete="username" required autoFocus />
        <TextField label="Password" placeholder="Password" name="password" type="password" value={values.password} onChange={change} autoComplete="current-password" required />
        <Button type="submit" loading={busy} className="auth-submit">Sign in</Button>
        <Link to="/forgot-password" className="auth-forgot">Forgot password?</Link>
      </form>
    </AuthLayout>
  )
}
