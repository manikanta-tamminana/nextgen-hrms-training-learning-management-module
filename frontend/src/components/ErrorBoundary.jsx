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
        <h1 className="text-xl font-bold">Something went wrong</h1>
        <p className="text-sm text-muted">The page could not be displayed.</p>
        <button type="button" className="rounded-md bg-brand-700 px-4 py-2 text-sm font-semibold text-white" onClick={() => window.location.assign('/')}>
          Reload the application
        </button>
      </div>
    )
  }
}
