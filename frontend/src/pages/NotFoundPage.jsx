import Button from '../components/ui/Button.jsx'
import { EmptyState } from '../components/ui/feedback.jsx'

export default function NotFoundPage() {
  return <EmptyState title="Page not found" message="The address may be mistyped or the page has moved." action={<Button to="/" size="sm">Go to the dashboard</Button>} />
}
