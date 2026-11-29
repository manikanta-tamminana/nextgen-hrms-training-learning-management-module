import AuthArtwork from '../features/auth/AuthArtwork.jsx'
import SignInFooter from '../features/auth/SignInFooter.jsx'
import '../styles/auth.css'

/** What happens to a new account, shown beside the registration form. */
const STEPS = [
  'Submit your registration',
  'A reporting officer approves it',
  'Sign in and add your training',
]

/** The emblem needs a light disc behind it on dark backgrounds. */
function Emblem({ size, label = '' }) {
  return (
    <span className="auth-emblem" style={{ width: size, height: size }}>
      <img src="/emblem.png" alt={label} />
    </span>
  )
}

function Brand({ size }) {
  return (
    <p className="auth-brand">
      <Emblem size={size} label="Government of Tripura emblem" />
      NextGen HRMS
    </p>
  )
}

function Footer({ children }) {
  return children ? <p className="auth-footer">{children}</p> : null
}

/** Sign-in: floating objects on the left, a centred form on the right. */
function SignInLayout({ title, subtitle, children, footer }) {
  return (
    <div className="auth auth-signin">
      <section aria-label="NextGen HRMS" className="auth-art">
        <p className="auth-brand">NextGen HRMS</p>
        <AuthArtwork />
        <p className="auth-project">HRMS internship project</p>
      </section>
      <main className="auth-main">
        <div className="auth-column animate-rise">
          <h1>{title}</h1>
          {subtitle && <p className="auth-subtitle">{subtitle}</p>}
          <div className="auth-body">{children}</div>
          <Footer>{footer}</Footer>
        </div>
      </main>
      <SignInFooter />
    </div>
  )
}

/** Registration: a lavender panel with the steps, and the form beside it. */
function RegisterLayout({ step, title, subtitle, children, footer }) {
  return (
    <div className="auth auth-register">
      <section aria-label="How registration works" className="auth-panel">
        <Brand size={30} />
        <p className="auth-panel-title">Get Started with Us</p>
        <p className="auth-panel-text">Follow these steps to start using your account.</p>
        <ol className="auth-steps">
          {STEPS.map((text, index) => (
            <li key={text} aria-current={index + 1 === step ? 'step' : undefined}>
              <span aria-hidden="true">{index + 1}</span>
              {text}
            </li>
          ))}
        </ol>
      </section>
      <main className="auth-main">
        <div className="auth-column animate-rise">
          <h1>{title}</h1>
          {subtitle && <p className="auth-subtitle">{subtitle}</p>}
          <div className="auth-body">{children}</div>
          <Footer>{footer}</Footer>
          <p className="auth-project">HRMS internship project</p>
        </div>
      </main>
    </div>
  )
}

/** A single centred column under an icon, for short messages. */
function CentredLayout({ icon: Icon, title, subtitle, children, footer }) {
  return (
    <div className="auth auth-centred">
      <main className="auth-main">
        <div className="auth-column animate-rise">
          <span className="auth-icon">
            <Icon aria-hidden="true" className="size-6" />
          </span>
          <h1>{title}</h1>
          {subtitle && <p className="auth-subtitle">{subtitle}</p>}
          <div className="auth-body">{children}</div>
          <Footer>{footer}</Footer>
          <p className="auth-project">HRMS internship project</p>
        </div>
      </main>
    </div>
  )
}

/**
 * @param step when given, the registration layout is used with that step marked
 * @param variant "centred" for the single-column layout; sign-in otherwise
 */
export default function AuthLayout({ step, variant, ...content }) {
  if (step) return <RegisterLayout step={step} {...content} />
  return variant === 'centred' ? <CentredLayout {...content} /> : <SignInLayout {...content} />
}
