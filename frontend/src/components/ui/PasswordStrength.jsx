const LEVELS = [
  { label: 'Too short', color: 'bg-rose-500' },
  { label: 'Weak', color: 'bg-orange-500' },
  { label: 'Fair', color: 'bg-amber-400' },
  { label: 'Good', color: 'bg-lime-500' },
  { label: 'Strong', color: 'bg-emerald-600' },
]

/** Advice only. The real rules are in passwordError and on the server. */
function score(password) {
  if (password.length < 8) return 0
  const variety = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((pattern) => pattern.test(password)).length
  return Math.min(4, 1 + (variety >= 2) + (variety >= 3) + (password.length >= 12))
}

export default function PasswordStrength({ password }) {
  if (!password) return null
  const level = score(password)
  return (
    <div className="animate-slide-down">
      <div aria-hidden className="flex gap-1">
        {[1, 2, 3, 4].map((step) => (
          <span key={step} className={`h-1.5 grow rounded-full transition-colors duration-300 ${step <= Math.max(level, 1) ? LEVELS[level].color : 'bg-line'}`} />
        ))}
      </div>
      <p role="status" className="mt-1 text-xs font-medium text-muted">Password strength: {LEVELS[level].label}</p>
    </div>
  )
}
