import { Link } from 'react-router-dom'
import {
  AlertTriangle, ArrowUpRight, BookOpen, Bot, Building2, CalendarDays, CheckCircle2, ClipboardCheck, Clock,
  FileText, GraduationCap, History, Layers, PieChart, Plus, TrendingUp, UserPlus, Users,
} from 'lucide-react'
import { dashboardApi } from '../api/index.js'
import { useAuth } from '../context/auth-context.js'
import { useAsync } from '../hooks/useAsync.js'
import { useCountUp } from '../hooks/useCountUp.js'
import BarList from '../components/charts/BarList.jsx'
import DonutChart from '../components/charts/DonutChart.jsx'
import TrendChart from '../components/charts/TrendChart.jsx'
import Avatar from '../components/ui/Avatar.jsx'
import Button from '../components/ui/Button.jsx'
import { Card, StatusBadge } from '../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../components/ui/feedback.jsx'
import { ROLE_LABEL, STATUS } from '../utils/constants.js'
import { formatDate, formatMonth } from '../utils/format.js'
import { delay, openAssistant } from '../utils/motion.js'

const TILE_TONES = {
  blue: 'from-brand-500 to-brand-700 shadow-brand-500/30',
  amber: 'from-accent-300 to-accent-500 shadow-accent-400/40',
  green: 'from-emerald-400 to-emerald-700 shadow-emerald-500/30',
  orange: 'from-orange-400 to-rose-500 shadow-orange-500/30',
  violet: 'from-violet-400 to-indigo-600 shadow-violet-500/30',
  teal: 'from-teal-400 to-cyan-700 shadow-teal-500/30',
}

function greeting(hour) {
  if (hour < 12) return 'Good morning'
  return hour < 17 ? 'Good afternoon' : 'Good evening'
}

function Hero({ user, isAdmin, pending }) {
  const now = new Date()
  return (
    <section className="animate-rise relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-brand-950 via-brand-700 to-brand-500 p-6 text-white shadow-lift sm:p-8">
      <div aria-hidden className="grid-pattern absolute inset-0" />
      <div aria-hidden className="animate-drift absolute -right-10 -top-24 size-72 rounded-full bg-accent-400/35 blur-3xl" />
      <div aria-hidden className="animate-drift absolute -bottom-32 left-1/3 size-72 rounded-full bg-emerald-300/20 blur-3xl" style={delay(-7000)} />
      <div className="relative flex items-center justify-between gap-6">
        <div>
          <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm font-semibold text-accent-300">
            <span>{greeting(now.getHours())}</span>
            <span className="flex items-center gap-1.5 text-white/65">
              <CalendarDays aria-hidden className="size-4" />
              {now.toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long' })}
            </span>
          </p>
          <h1 className="mt-2 text-2xl font-extrabold tracking-tight sm:text-4xl">Welcome, {user.name}</h1>
          <p className="mt-2 max-w-xl text-sm text-white/75">
            {isAdmin ? 'Training activity across the organisation.' : 'Your training at a glance.'} Signed in as {ROLE_LABEL[user.role].toLowerCase()}.
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            <Button to="/records/new" variant="accent" icon={Plus}>New record</Button>
            {isAdmin && pending > 0 && (
              <Button to="/review" variant="glass" icon={ClipboardCheck}>Review {pending} certificate{pending === 1 ? '' : 's'}</Button>
            )}
            <Button variant="glass" icon={Bot} onClick={openAssistant}>Chat with assistant</Button>
          </div>
        </div>
        <div className="animate-pop hidden shrink-0 md:block" style={delay(200)}>
          <div className="animate-float rounded-3xl bg-white p-3 shadow-2xl ring-4 ring-white/15">
            <img src="/emblem.png" alt="" className="size-32 object-contain mix-blend-multiply" />
          </div>
        </div>
      </div>
    </section>
  )
}

function StatTile({ label, value, icon: Icon, tone, to, hint, order }) {
  const shown = useCountUp(value)
  // A tile links somewhere only when that page shows exactly what the number counts.
  const Tile = to ? Link : 'div'
  return (
    <Tile
      to={to} style={delay(100 + order * 70)}
      className="animate-rise group relative overflow-hidden rounded-2xl border border-line bg-white p-5 shadow-card transition-all duration-300 hover:-translate-y-1.5 hover:shadow-lift"
    >
      <span aria-hidden className={`absolute -right-8 -top-8 size-24 rounded-full bg-gradient-to-br opacity-10 transition-transform duration-500 group-hover:scale-[2.2] ${TILE_TONES[tone]}`} />
      <div className="relative flex items-start justify-between">
        <span className={`flex size-11 items-center justify-center rounded-xl bg-gradient-to-br text-white shadow-lg transition-transform duration-300 group-hover:-rotate-6 group-hover:scale-110 ${TILE_TONES[tone]}`}>
          <Icon aria-hidden className="size-5" />
        </span>
        {to && <ArrowUpRight aria-hidden className="size-4 -translate-x-1 translate-y-1 text-muted opacity-0 transition-all group-hover:translate-x-0 group-hover:translate-y-0 group-hover:opacity-100" />}
      </div>
      <p className="relative mt-4 text-3xl font-extrabold tabular-nums">
        <span aria-hidden>{shown}</span>
        <span className="sr-only">{value}</span>
      </p>
      <p className="relative mt-0.5 text-sm font-medium text-muted">{label}</p>
      {hint && <p className="relative text-xs text-muted/80">{hint}</p>}
    </Tile>
  )
}

function Dashboard({ data }) {
  const { organisationWide, byStatus } = data
  const tiles = [
    { label: organisationWide ? 'Training records' : 'My records', value: data.totalRecords, icon: FileText, tone: 'blue', to: '/records' },
    { label: 'Under review', value: byStatus.UNDER_REVIEW, icon: Clock, tone: 'amber', to: organisationWide ? '/review' : '/records?status=UNDER_REVIEW' },
    { label: 'Completed', value: byStatus.COMPLETED, icon: CheckCircle2, tone: 'green', to: '/records?status=COMPLETED' },
    { label: 'Expiring soon', value: data.expiringSoon, icon: AlertTriangle, tone: 'orange', hint: 'Within 60 days' },
    ...(organisationWide
      ? [
          { label: 'Active employees', value: data.activeEmployees, icon: Users, tone: 'violet', to: '/employees' },
          { label: 'Pending registrations', value: data.pendingRegistrations, icon: UserPlus, tone: 'teal', to: '/employees?accountStatus=PENDING' },
        ]
      : [{ label: 'Modules offered', value: data.activeModules, icon: BookOpen, tone: 'violet', to: '/catalog' }]),
  ]
  const statusItems = Object.entries(STATUS).map(([key, meta]) => ({
    key, name: meta.label, total: byStatus[key], icon: meta.icon, color: meta.color, to: `/records?status=${key}`,
  }))

  return (
    <div className="space-y-6">
      <div className={`grid grid-cols-2 gap-4 ${organisationWide ? 'md:grid-cols-3 xl:grid-cols-6' : 'md:grid-cols-3 lg:grid-cols-5'}`}>
        {tiles.map((tile, order) => <StatTile key={tile.label} order={order} {...tile} />)}
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card title="Records by status" description="Select a status to see its records" icon={PieChart} style={delay(250)}>
          <DonutChart items={statusItems} totalLabel="records" emptyMessage="No training records yet." />
        </Card>
        <Card title="New records per month" description="Last six months" icon={TrendingUp} style={delay(320)}>
          <TrendChart
            label="Training records created in each of the last six months"
            items={data.monthlySubmissions.map((m) => ({ name: formatMonth(m.name), total: m.total }))}
          />
        </Card>
        {organisationWide && (
          <Card title="Records by department" icon={Building2} style={delay(390)}>
            <BarList items={data.byDepartment.map((d) => ({ ...d, name: d.name ?? 'No department' }))} />
          </Card>
        )}
        <Card title="Records by training type" icon={Layers} style={delay(460)}>
          <BarList items={data.byType} />
        </Card>
        <Card title="Most recorded modules" icon={GraduationCap} style={delay(530)}>
          <BarList items={data.topModules} />
        </Card>
        <Card
          title="Recent records" icon={History} style={delay(600)}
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
                  <Link to={`/records/${record.id}`} className="group flex items-center gap-3 px-5 py-3 transition-colors hover:bg-brand-50">
                    <Avatar name={record.employeeName} />
                    <span className="min-w-0 grow transition-transform group-hover:translate-x-1">
                      <span className="block truncate text-sm font-bold">{record.moduleName}</span>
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
      <Hero user={user} isAdmin={isAdmin} pending={summary.data?.byStatus.UNDER_REVIEW ?? 0} />
      <AsyncContent state={summary} skeletonRows={8}>{(data) => <Dashboard data={data} />}</AsyncContent>
    </>
  )
}
