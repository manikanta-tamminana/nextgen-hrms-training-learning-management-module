import { Compass } from 'lucide-react'
import Button from '../components/ui/Button.jsx'

export default function NotFoundPage() {
  return (
    <div className="animate-fade flex flex-col items-center gap-3 px-4 py-20 text-center">
      <span className="mb-2 flex size-16 items-center justify-center rounded-card border border-accent/30 bg-raised text-primary">
        <Compass aria-hidden className="size-7" />
      </span>
      <h1 className="text-xl font-medium">Page not found</h1>
      <p className="max-w-sm text-sm text-muted">The address may be mistyped or the page has moved.</p>
      <Button to="/" size="sm" className="mt-2">Go to the dashboard</Button>
    </div>
  )
}
