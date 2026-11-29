import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { ArrowRight, IdCard, Lock } from 'lucide-react'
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
    <AuthLayout
      title="Sign in"
      subtitle="Welcome back. Use your employee ID and password."
      footer={<>New here? <Link to="/register" className="font-bold text-brand-700 underline decoration-accent-400 decoration-2 underline-offset-4 hover:text-brand-500">Create an account</Link></>}
    >
      <form onSubmit={submit} className="space-y-4">
        <FormError key={failures} message={error} />
        <TextField label="Employee ID" icon={IdCard} placeholder="Enter your employee ID" name="employeeId" value={values.employeeId} onChange={change} autoComplete="username" required autoFocus />
        <TextField label="Password" icon={Lock} placeholder="Enter your password" name="password" type="password" value={values.password} onChange={change} autoComplete="current-password" required />
        <Button type="submit" loading={busy} className="group w-full !py-3">
          Sign in <ArrowRight aria-hidden className="size-4 transition-transform group-hover:translate-x-1" />
        </Button>
        <p className="text-center text-xs text-muted">Forgot your password? Ask a reporting officer to set a new one.</p>
      </form>
    </AuthLayout>
  )
}
