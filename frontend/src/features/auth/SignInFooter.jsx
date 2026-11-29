import { Link } from 'react-router-dom'

/** A section without a `to` has no page yet, so it is shown as text, not as a link. */
const SECTIONS = [
  { title: 'Contact Us' },
  // The Help page itself needs a signed-in user; this is the help available before that.
  { title: 'Help', to: '/forgot-password', label: 'Password help' },
  { title: 'Terms of Use' },
  { title: 'About This Website' },
  { title: 'Useful Links', to: '/register', label: 'Register an account' },
]

export default function SignInFooter() {
  return (
    <footer className="auth-links">
      <ul>
        {SECTIONS.map(({ title, to, label }) => (
          <li key={title}>
            <h2>{title}</h2>
            {to ? <Link to={to}>{label}</Link> : <p>Not available yet</p>}
          </li>
        ))}
      </ul>
    </footer>
  )
}
