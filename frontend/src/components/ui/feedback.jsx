import { AlertCircle, Inbox, Loader2 } from 'lucide-react'
import Button from './Button.jsx'

export function Spinner({ label = 'Loading' }) {
  return (
    <div role="status" className="flex min-h-[50vh] flex-col items-center justify-center gap-4 text-sm font-medium text-muted">
      <span className="relative flex size-16 items-center justify-center">
        <Loader2 aria-hidden className="absolute size-16 animate-spin text-brand-500/70" />
        <img src="/emblem.png" alt="" className="size-9 object-contain" />
      </span>
      {label}…
    </div>
  )
}

export function Skeleton({ rows = 5 }) {
  return (
    <div role="status" aria-label="Loading" className="space-y-3 p-5">
      {Array.from({ length: rows }, (_, i) => <div key={i} className="skeleton h-10 rounded-lg" />)}
    </div>
  )
}

export function EmptyState({ title, message, action, icon: Icon = Inbox }) {
  return (
    <div className="animate-fade flex flex-col items-center gap-2 px-4 py-12 text-center">
      <span className="animate-float mb-1 flex size-16 items-center justify-center rounded-2xl bg-gradient-to-br from-brand-50 to-brand-100 text-brand-500">
        <Icon aria-hidden className="size-8" />
      </span>
      <p className="text-sm font-bold text-ink">{title}</p>
      {message && <p className="max-w-sm text-sm text-muted">{message}</p>}
      {action && <div className="mt-2">{action}</div>}
    </div>
  )
}

export function ErrorState({ error, onRetry }) {
  return (
    <div role="alert" className="animate-fade flex flex-col items-center gap-2 px-4 py-12 text-center">
      <span className="mb-1 flex size-16 items-center justify-center rounded-2xl bg-rose-50 text-rose-600">
        <AlertCircle aria-hidden className="size-8" />
      </span>
      <p className="text-sm font-bold text-ink">Could not load this</p>
      <p className="max-w-sm text-sm text-muted">{error.message}</p>
      {onRetry && <Button variant="secondary" size="sm" onClick={onRetry}>Try again</Button>}
    </div>
  )
}

/** Chooses between the loading, error and content states of a useAsync result. */
export function AsyncContent({ state, skeletonRows, children }) {
  if (state.error) return <ErrorState error={state.error} onRetry={state.reload} />
  if (state.data === undefined) return <Skeleton rows={skeletonRows} />
  return children(state.data)
}
