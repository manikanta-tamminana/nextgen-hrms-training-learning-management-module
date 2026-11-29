import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/auth-context.js'
import { ErrorState, Spinner } from './ui/feedback.jsx'

/**
 * These guards only decide what to show. Access is enforced by the API, which
 * checks every request again.
 */
export function RequireAuth() {
  const { user, status, retry } = useAuth()
  const location = useLocation()

  if (status === 'loading') return <Spinner label="Checking your session" />
  if (status === 'unreachable') {
    return <ErrorState error={{ message: 'The server cannot be reached right now.' }} onRetry={retry} />
  }
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  return <Outlet />
}

export function RequireAdmin() {
  const { isAdmin } = useAuth()
  return isAdmin ? <Outlet /> : <Navigate to="/" replace />
}
