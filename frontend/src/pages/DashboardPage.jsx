import { useEffect } from 'react'
import { dashboardApi } from '../api/index.js'
import { useAuth } from '../context/auth-context.js'
import { useSummary } from '../context/summary-context.js'
import { useAsync } from '../hooks/useAsync.js'
import EmployeeDashboard from '../features/dashboard/EmployeeDashboard.jsx'
import OfficerDashboard from '../features/dashboard/OfficerDashboard.jsx'
import '../styles/dashboard.css'

export default function DashboardPage() {
  const { user, isAdmin } = useAuth()
  const { publish } = useSummary()
  const summary = useAsync(dashboardApi.summary)

  // The sidebar shows counts from this same response.
  useEffect(() => {
    if (summary.data) publish(summary.data)
  }, [summary.data, publish])

  const View = isAdmin ? OfficerDashboard : EmployeeDashboard
  return <View user={user} summary={summary} />
}
