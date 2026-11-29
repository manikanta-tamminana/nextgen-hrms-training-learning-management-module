import { STATUS } from '../../utils/constants.js'

const TONES = {
  success: 'border-emerald-200 bg-emerald-50 text-emerald-800',
  warning: 'border-amber-300 bg-amber-50 text-amber-900',
  serious: 'border-orange-300 bg-orange-50 text-orange-900',
  danger: 'border-rose-200 bg-rose-50 text-rose-800',
  info: 'border-brand-100 bg-brand-50 text-brand-700',
  neutral: 'border-line bg-canvas text-muted',
}

export function Badge({ tone = 'neutral', icon: Icon, children }) {
  return (
    <span className={`inline-flex items-center gap-1 whitespace-nowrap rounded-full border px-2 py-0.5 text-xs font-semibold ${TONES[tone]}`}>
      {Icon && <Icon aria-hidden className="size-3" />}
      {children}
    </span>
  )
}

export function StatusBadge({ status }) {
  const meta = STATUS[status] ?? { label: status, tone: 'neutral' }
  return <Badge tone={meta.tone} icon={meta.icon}>{meta.label}</Badge>
}

export function Card({ title, description, actions, className = '', bodyClassName = 'p-5', children }) {
  return (
    <section className={`rounded-xl border border-line bg-white shadow-sm ${className}`}>
      {(title || actions) && (
        <header className="flex flex-wrap items-start justify-between gap-3 border-b border-line px-5 py-4">
          <div>
            <h2 className="text-sm font-bold text-ink">{title}</h2>
            {description && <p className="mt-0.5 text-xs text-muted">{description}</p>}
          </div>
          {actions}
        </header>
      )}
      <div className={bodyClassName}>{children}</div>
    </section>
  )
}

export function PageHeader({ title, description, actions }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-ink">{title}</h1>
        {description && <p className="mt-1 text-sm text-muted">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
    </div>
  )
}
