import { Link } from 'react-router-dom'
import { ArrowLeft, KeyRound } from 'lucide-react'
import AuthLayout from '../layouts/AuthLayout.jsx'

/** There is no self-service reset: an officer sets a new login. */
const STEPS = [
  'Contact your authorised reporting officer and give your employee ID.',
  'The officer sets a new login for you from the Employees page.',
  'Sign in, then change that password on your profile.',
]

export default function ForgotPasswordPage() {
  return (
    <AuthLayout
      variant="centred" icon={KeyRound} title="Forgot password?"
      subtitle="Your reporting officer can set a new login for you. No email is sent."
      footer={<Link to="/login" className="auth-back"><ArrowLeft aria-hidden className="size-4" />Back to sign in</Link>}
    >
      <ol className="auth-instructions">
        {STEPS.map((step, index) => (
          <li key={step}>
            <span aria-hidden="true">{index + 1}</span>
            {step}
          </li>
        ))}
      </ol>
      <Link to="/login" className="auth-primary">Return to sign in</Link>
    </AuthLayout>
  )
}
