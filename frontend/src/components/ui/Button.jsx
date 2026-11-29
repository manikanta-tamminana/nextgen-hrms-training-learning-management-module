import { Link } from 'react-router-dom'
import { Loader2 } from 'lucide-react'

const BASE = 'inline-flex items-center justify-center gap-2 rounded-md font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-60'
const VARIANTS = {
  primary: 'bg-brand-700 text-white hover:bg-brand-900',
  accent: 'bg-accent-400 text-ink hover:bg-accent-500',
  secondary: 'border border-line bg-white text-ink hover:bg-canvas',
  danger: 'bg-rose-700 text-white hover:bg-rose-800',
  ghost: 'text-brand-700 hover:bg-brand-50',
}
const SIZES = { sm: 'px-2.5 py-1.5 text-xs', md: 'px-4 py-2 text-sm' }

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
