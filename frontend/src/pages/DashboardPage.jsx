import { Link } from 'react-router-dom'
import { AlertTriangle, BookOpen, CheckCircle2, Clock, FileText, Plus, UserPlus, Users } from 'lucide-react'
import { dashboardApi } from '../api/index.js'
import { useAuth } from '../context/auth-context.js'
import { useAsync } from '../hooks/useAsync.js'
import BarList from '../components/charts/BarList.jsx'
import ColumnChart from '../components/charts/ColumnChart.jsx'
import Button from '../components/ui/Button.jsx'
import { Card, PageHeader, StatusBadge } from '../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../components/ui/feedback.jsx'
import { STATUS } from '../utils/constants.js'
import { formatDate, formatMonth } from '../utils/format.js'

function StatTile({ label, value, icon: Icon, to, hint }) {
  // A tile links somewhere only when that page shows exactly what the number counts.
  const Tile = to ? Link : 'div'
  return (
    <Tile to={to} className={`rounded-xl border border-line bg-white p-5 shadow-sm ${to ? 'transition-shadow hover:shadow-md' : ''}`}>
      <div className="flex items-center justify-between text-muted">
        <span className="text-sm font-medium">{label}</span>
        <Icon aria-hidden className="size-4" />
      </div>
      <p className="mt-2 text-3xl font-bold tabular-nums">{value}</p>
      {hint && <p className="mt-1 text-xs text-muted">{hint}</p>}
    </Tile>
  )
}

function Dashboard({ data }) {
  const { organisationWide, byStatus } = data
  const tiles = [
    { label: organisationWide ? 'Training records' : 'My records', value: data.totalRecords, icon: FileText, to: '/records' },
    { label: 'Under review', value: byStatus.UNDER_REVIEW, icon: Clock, to: organisationWide ? '/review' : '/records?status=UNDER_REVIEW' },
    { label: 'Completed', value: byStatus.COMPLETED, icon: CheckCircle2, to: '/records?status=COMPLETED' },
    { label: 'Expiring soon', value: data.expiringSoon, icon: AlertTriangle, hint: 'Within 60 days' },
    ...(organisationWide
      ? [
          { label: 'Active employees', value: data.activeEmployees, icon: Users, to: '/employees' },
          { label: 'Pending registrations', value: data.pendingRegistrations, icon: UserPlus, to: '/employees?accountStatus=PENDING' },
        ]
      : [{ label: 'Modules offered', value: data.activeModules, icon: BookOpen, to: '/catalog' }]),
  ]
  const statusItems = Object.entries(STATUS).map(([key, meta]) => ({
    name: meta.label, total: byStatus[key], icon: meta.icon, color: meta.color,
  }))

  return (
    <div className="space-y-6">
      <div className={`grid grid-cols-2 gap-4 ${organisationWide ? 'xl:grid-cols-6 md:grid-cols-3' : 'lg:grid-cols-5 md:grid-cols-3'}`}>
        {tiles.map((tile) => <StatTile key={tile.label} {...tile} />)}
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card title="Records by status">
          <BarList items={statusItems} colorOf={(item) => item.color} emptyMessage="No training records yet." />
        </Card>
        <Card title="New records per month" description="Last six months">
          <ColumnChart
            label="Training records created in each of the last six months"
            items={data.monthlySubmissions.map((m) => ({ name: formatMonth(m.name), total: m.total }))}
          />
        </Card>
        {organisationWide && (
          <Card title="Records by department">
            <BarList items={data.byDepartment.map((d) => ({ ...d, name: d.name ?? 'No department' }))} />
          </Card>
        )}
        <Card title="Records by training type">
          <BarList items={data.byType} />
        </Card>
        <Card title="Most recorded modules">
          <BarList items={data.topModules} />
        </Card>
        <Card
          title="Recent records"
          actions={<Button to="/records" variant="ghost" size="sm">View all</Button>}
          bodyClassName="p-0"
          className={organisationWide ? '' : 'lg:col-span-2'}
        >
          {data.recentRecords.length === 0 ? (
            <EmptyState title="No records yet" message="Training records will appear here." />
          ) : (
            <ul className="divide-y divide-line">
              {data.recentRecords.map((record) => (
                <li key={record.id}>
                  <Link to={`/records/${record.id}`} className="flex items-center justify-between gap-3 px-5 py-3 hover:bg-canvas">
                    <span className="min-w-0">
                      <span className="block truncate text-sm font-semibold">{record.moduleName}</span>
                      <span className="block truncate text-xs text-muted">{record.employeeName} · {formatDate(record.createdAt)}</span>
                    </span>
                    <StatusBadge status={record.displayStatus} />
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>
    </div>
  )
}

export default function DashboardPage() {
  const { user, isAdmin } = useAuth()
  const summary = useAsync(dashboardApi.summary)

  return (
    <>
      <PageHeader
        title={`Welcome, ${user.name}`}
        description={isAdmin ? 'Training activity across the organisation.' : 'Your training at a glance.'}
        actions={<Button to="/records/new" icon={Plus}>New record</Button>}
      />
      <AsyncContent state={summary} skeletonRows={8}>{(data) => <Dashboard data={data} />}</AsyncContent>
    </>
  )
}
