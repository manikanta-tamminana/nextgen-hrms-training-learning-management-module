import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { LogIn } from 'lucide-react'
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
      setBusy(false)
    }
  }

  return (
    <AuthLayout
      title="Sign in"
      subtitle="Use your employee ID and password."
      footer={<>New here? <Link to="/register" className="font-semibold text-brand-700 underline">Create an account</Link></>}
    >
      <form onSubmit={submit} className="space-y-4">
        <FormError message={error} />
        <TextField label="Employee ID" name="employeeId" value={values.employeeId} onChange={change} autoComplete="username" required autoFocus />
        <TextField label="Password" name="password" type="password" value={values.password} onChange={change} autoComplete="current-password" required />
        <Button type="submit" icon={LogIn} loading={busy} className="w-full">Sign in</Button>
        <p className="text-center text-xs text-muted">Forgot your password? Ask a reporting officer to set a new one.</p>
      </form>
    </AuthLayout>
  )
}
