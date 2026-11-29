import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, CalendarDays, ClipboardCheck, Plus, Sparkles } from 'lucide-react'
import BarList from '../../components/charts/BarList.jsx'
import MonthlyBars from '../../components/charts/MonthlyBars.jsx'
import StatusDonut from '../../components/charts/StatusDonut.jsx'
import Avatar from '../../components/ui/Avatar.jsx'
import Button from '../../components/ui/Button.jsx'
import { Card, StatusBadge } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { FilterSelect } from '../../components/ui/controls.jsx'
import { Table, Td, Th } from '../../components/ui/table.jsx'
import { STATUS } from '../../utils/constants.js'
import { formatDate, todayIso } from '../../utils/format.js'
import { delay, openAssistant } from '../../utils/motion.js'
import { monthColumns, RECORD_STEP } from './shared.js'

function StatCard({ label, value, note, to, order }) {
  const Box = to ? Link : 'div'
  return (
    <Box to={to} className={`exec-stat animate-rise ${to ? 'lift' : ''}`} style={delay(order * 60)}>
      <span className="exec-stat-label">{label}</span>
      <strong>{value}</strong>
      <span className="exec-stat-note">
        {to && <ArrowUpRight aria-hidden className="size-3.5 shrink-0" />}
        {note}
      </span>
    </Box>
  )
}

function RecentRecords({ records }) {
  const [status, setStatus] = useState('')
  const shown = status ? records.filter((record) => record.displayStatus === status) : records
  return (
    <Card
      title="Recent records" bodyClassName="p-0" style={delay(300)}
      actions={(
        <div className="flex flex-wrap items-center gap-2">
          <FilterSelect label="Show recent records with status" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All statuses</option>
            {Object.entries(STATUS).map(([value, meta]) => <option key={value} value={value}>{meta.label}</option>)}
          </FilterSelect>
          <Button to="/records" variant="secondary" size="sm">View all</Button>
        </div>
      )}
    >
      {shown.length === 0 ? (
        <EmptyState
          title={status ? 'None of the recent records has this status' : 'No records yet'}
          message={status ? undefined : 'Training records will appear here.'}
        />
      ) : (
        <Table
          caption="Recent training records"
          head={<><Th>ID</Th><Th>Employee</Th><Th>Module</Th><Th>Added</Th><Th>Status</Th><Th>Progress</Th></>}
        >
          {shown.map((record) => (
            <tr key={record.id}>
              <Td label="ID"><Link to={`/records/${record.id}`} className="text-primary hover:underline" aria-label={`Open record ${record.id}`}>#{record.id}</Link></Td>
              <Td label="Employee">
                <span className="inline-flex items-center gap-2.5"><Avatar name={record.employeeName} size="sm" />{record.employeeName}</span>
              </Td>
              <Td label="Module">{record.moduleName}</Td>
              <Td label="Added" className="whitespace-nowrap">{formatDate(record.createdAt)}</Td>
              <Td label="Status"><StatusBadge status={record.displayStatus} /></Td>
              <Td label="Progress">
                <span className="exec-progress">
                  <span aria-hidden="true"><span style={{ width: `${(RECORD_STEP[record.displayStatus] / 3) * 100}%` }} /></span>
                  {RECORD_STEP[record.displayStatus]}/3
                </span>
              </Td>
            </tr>
          ))}
        </Table>
      )}
    </Card>
  )
}

function Overview({ data }) {
  const months = monthColumns(data.monthlySubmissions)
  const latest = months.at(-1)
  const before = months.at(-2)
  return (
    <div className="space-y-5">
      <div className="exec-stats">
        <StatCard
          order={0} label="Training records" value={data.totalRecords} to="/records"
          note={latest ? `${latest.total} added in ${latest.short}${before ? `, ${before.total} in ${before.short}` : ''}` : 'All records'}
        />
        <StatCard order={1} label="Active employees" value={data.activeEmployees} to="/employees" note="Open the directory" />
        <StatCard order={2} label="Pending registrations" value={data.pendingRegistrations} to="/employees?accountStatus=PENDING" note="Waiting for approval" />
        <StatCard order={3} label="Expiring soon" value={data.expiringSoon} note="Certificates ending within 60 days" />
      </div>

      <div className="exec-two">
        <Card title="New records per month" style={delay(200)} actions={<span className="chip">Last six months</span>}>
          {months.length === 0
            ? <EmptyState title="No monthly figures yet" />
            : <MonthlyBars variant="block" items={months} label="Training records created in each of the last six months" unit="new record" />}
        </Card>
        <Card title="Records by status" style={delay(250)}>
          <StatusDonut
            totalLabel="Total records" emptyMessage="No training records yet."
            items={Object.entries(STATUS).map(([key, meta]) => ({
              key, name: meta.label, total: data.byStatus[key], color: meta.color, to: `/records?status=${key}`,
            }))}
          />
          <Button to="/records" variant="secondary" className="mt-5 w-full">View all records</Button>
        </Card>
      </div>

      <RecentRecords records={data.recentRecords} />

      <div className="exec-three">
        <Card title="Records by department" style={delay(340)}>
          <BarList items={data.byDepartment.map((d) => ({ ...d, name: d.name ?? 'No department' }))} />
        </Card>
        <Card title="Records by training type" style={delay(390)}><BarList items={data.byType} /></Card>
        <Card title="Most recorded modules" style={delay(440)}><BarList items={data.topModules} /></Card>
      </div>
    </div>
  )
}

export default function OfficerDashboard({ user, summary }) {
  const pending = summary.data?.byStatus.UNDER_REVIEW ?? 0
  return (
    <div className="exec">
      <div className="exec-head animate-rise">
        <div className="min-w-0">
          <h1>Welcome, {user.name}</h1>
          <p>Training activity across the organisation.</p>
        </div>
        <div className="exec-actions">
          <span className="chip"><CalendarDays aria-hidden className="size-4" />{formatDate(todayIso())}</span>
          <Button to="/records/new" variant="secondary" icon={Plus}>New record</Button>
          {pending > 0 && (
            <Button to="/review" variant="secondary" icon={ClipboardCheck}>Review {pending} certificate{pending === 1 ? '' : 's'}</Button>
          )}
          <button type="button" className="exec-assistant" onClick={openAssistant}>
            <Sparkles aria-hidden className="size-4" />Assistant
          </button>
        </div>
      </div>
      <AsyncContent state={summary} skeletonRows={8}>{(data) => <Overview data={data} />}</AsyncContent>
    </div>
  )
}
