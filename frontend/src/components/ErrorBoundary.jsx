import { Component } from 'react'

/** Shows a recovery message instead of a blank page if rendering fails. */
export default class ErrorBoundary extends Component {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <div role="alert" className="flex min-h-screen flex-col items-center justify-center gap-3 p-6 text-center">
        <h1 className="text-xl font-semibold">Something went wrong</h1>
        <p className="text-sm text-muted">The page could not be displayed.</p>
        <button type="button" className="rounded-full bg-primary px-5 py-2.5 text-sm font-semibold text-on-primary" onClick={() => window.location.assign('/')}>
          Reload the application
        </button>
      </div>
    )
  }
}
