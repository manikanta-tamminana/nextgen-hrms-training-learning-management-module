import { Link } from 'react-router-dom'
import { Loader2 } from 'lucide-react'

const BASE = 'inline-flex items-center justify-center gap-2 rounded-lg font-semibold transition-all duration-200 active:scale-[0.97] disabled:cursor-not-allowed disabled:opacity-60 disabled:active:scale-100'
const RAISED = 'sheen hover:-translate-y-0.5 hover:shadow-lg disabled:hover:translate-y-0 disabled:hover:shadow-none'
const VARIANTS = {
  primary: `${RAISED} bg-gradient-to-r from-brand-700 to-brand-600 text-white shadow-md shadow-brand-700/20 hover:shadow-brand-700/30`,
  accent: `${RAISED} bg-gradient-to-r from-accent-300 to-accent-400 text-brand-950 shadow-md shadow-accent-400/30 hover:shadow-accent-400/40`,
  secondary: 'border border-line bg-white text-ink hover:-translate-y-0.5 hover:border-brand-300 hover:text-brand-700 hover:shadow-md disabled:hover:translate-y-0',
  danger: `${RAISED} bg-gradient-to-r from-rose-700 to-rose-600 text-white shadow-md shadow-rose-700/20`,
  ghost: 'text-brand-700 hover:bg-brand-50',
  glass: 'border border-white/25 bg-white/10 text-white backdrop-blur hover:-translate-y-0.5 hover:bg-white/20',
}
const SIZES = { sm: 'px-3 py-1.5 text-xs', md: 'px-4 py-2.5 text-sm' }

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
