import { AlertCircle, Inbox, Loader2 } from 'lucide-react'
import Button from './Button.jsx'

export function Spinner({ label = 'Loading' }) {
  return (
    <div role="status" className="flex min-h-[50vh] flex-col items-center justify-center gap-4 text-sm font-medium text-muted">
      <span className="relative flex size-16 items-center justify-center">
        <Loader2 aria-hidden className="absolute size-16 animate-spin text-accent" />
        <span className="flex size-11 items-center justify-center rounded-full bg-emblem">
          <img src="/emblem.png" alt="" className="size-8 object-contain mix-blend-multiply" />
        </span>
      </span>
      {label}…
    </div>
  )
}

export function Skeleton({ rows = 5 }) {
  return (
    <div role="status" aria-label="Loading" className="space-y-3 p-5">
      {Array.from({ length: rows }, (_, i) => <div key={i} className="skeleton h-10 rounded-xl" />)}
    </div>
  )
}

export function EmptyState({ title, message, action, icon: Icon = Inbox }) {
  return (
    <div className="animate-fade flex flex-col items-center gap-2 px-4 py-14 text-center">
      <span className="animate-float mb-2 flex size-16 items-center justify-center rounded-card border border-accent/30 bg-raised text-primary">
        <Icon aria-hidden className="size-7" />
      </span>
      <p className="text-sm font-semibold text-ink">{title}</p>
      {message && <p className="max-w-sm text-sm text-muted">{message}</p>}
      {action && <div className="mt-2">{action}</div>}
    </div>
  )
}

export function ErrorState({ error, onRetry }) {
  return (
    <div role="alert" className="animate-fade flex flex-col items-center gap-2 px-4 py-14 text-center">
      <span className="mb-2 flex size-16 items-center justify-center rounded-card border border-danger/30 bg-danger/10 text-danger">
        <AlertCircle aria-hidden className="size-7" />
      </span>
      <p className="text-sm font-semibold text-ink">Could not load this</p>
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
