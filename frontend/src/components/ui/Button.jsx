import { Link } from 'react-router-dom'
import { Loader2 } from 'lucide-react'

const BASE = 'inline-flex items-center justify-center gap-2 rounded-full font-semibold transition-all duration-200 active:scale-[0.97] disabled:cursor-not-allowed disabled:opacity-50 disabled:active:scale-100'
const LIFT = 'motion-safe:hover:-translate-y-0.5 disabled:hover:translate-y-0'
const FILLED = `${LIFT} text-on-primary hover:shadow-lift disabled:hover:shadow-none`
const VARIANTS = {
  primary: `${FILLED} bg-primary hover:bg-accent disabled:hover:bg-primary`,
  secondary: `${LIFT} border border-control text-ink hover:border-accent hover:bg-raised disabled:hover:border-control disabled:hover:bg-transparent`,
  danger: `${FILLED} bg-danger hover:brightness-110`,
  ghost: 'text-primary hover:bg-raised',
}
const SIZES = { sm: 'min-h-9 px-3.5 py-1.5 text-xs', md: 'min-h-11 px-5 py-2.5 text-sm' }

export default function Button({
  variant = 'primary', size = 'md', loading = false, icon: Icon, to, className = '', children, type = 'button', disabled, ...rest
}) {
  const classes = `${BASE} ${VARIANTS[variant]} ${SIZES[size]} ${className}`
  const content = (
    <>
      {loading ? <Loader2 aria-hidden className="size-4 animate-spin" /> : Icon && <Icon aria-hidden className="size-4" />}
      {children}
    </>
  )
  if (to) {
    return <Link to={to} className={classes} {...rest}>{content}</Link>
  }
  return (
    <button type={type} className={classes} disabled={disabled || loading} {...rest}>
      {content}
    </button>
  )
}
