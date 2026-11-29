import { AlertCircle, Inbox, Loader2 } from 'lucide-react'
import Button from './Button.jsx'

export function Spinner({ label = 'Loading' }) {
  return (
    <div role="status" className="flex items-center justify-center gap-2 py-10 text-sm text-muted">
      <Loader2 aria-hidden className="size-5 animate-spin" />
      {label}…
    </div>
  )
}

export function Skeleton({ rows = 5 }) {
  return (
    <div role="status" aria-label="Loading" className="space-y-3 p-5">
      {Array.from({ length: rows }, (_, i) => <div key={i} className="h-8 animate-pulse rounded bg-canvas" />)}
    </div>
  )
}

export function EmptyState({ title, message, action, icon: Icon = Inbox }) {
  return (
    <div className="flex flex-col items-center gap-2 px-4 py-12 text-center">
      <Icon aria-hidden className="size-9 text-muted/50" />
      <p className="text-sm font-semibold text-ink">{title}</p>
      {message && <p className="max-w-sm text-sm text-muted">{message}</p>}
      {action}
    </div>
  )
}

export function ErrorState({ error, onRetry }) {
  return (
    <div role="alert" className="flex flex-col items-center gap-2 px-4 py-12 text-center">
      <AlertCircle aria-hidden className="size-9 text-rose-600" />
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
