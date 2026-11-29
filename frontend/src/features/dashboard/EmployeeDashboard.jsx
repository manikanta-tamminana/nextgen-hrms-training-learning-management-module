import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, Bot, CalendarDays, ChartColumn, FileText, Plus, Target } from 'lucide-react'
import { assignmentsApi, skillGapsApi } from '../../api/index.js'
import { useAsync } from '../../hooks/useAsync.js'
import BarList from '../../components/charts/BarList.jsx'
import MonthlyBars from '../../components/charts/MonthlyBars.jsx'
import { StatusBadge } from '../../components/ui/display.jsx'
import { AsyncContent, Skeleton } from '../../components/ui/feedback.jsx'
import { ASSIGNMENT_STATUS, STATUS } from '../../utils/constants.js'
import { formatDate } from '../../utils/format.js'
import { delay, openAssistant } from '../../utils/motion.js'
import EmployeeSchedule from './EmployeeSchedule.jsx'
import { assignmentStep, monthColumns } from './shared.js'

const FILTERS = [
  { id: 'all', label: 'All', match: () => true },
  { id: 'mandatory', label: 'Mandatory', match: (item) => item.mandatory },
  { id: 'enrolled', label: 'Enrolled', match: (item) => Boolean(item.enrollmentId) },
  { id: 'completed', label: 'Completed', match: (item) => item.status === 'COMPLETED' },
]

const NEXT_STEP = {
  OVERDUE: 'This is past its due date. Finish it and submit your certificate.',
  CORRECTION_NEEDED: 'Read the officer’s remarks, then submit a corrected certificate.',
  IN_PROGRESS: 'When you have finished, submit your certificate on the record.',
  NOT_STARTED: 'Add a training record when you start this course.',
  UNDER_REVIEW: 'Your certificate is waiting for a reporting officer.',
}

/** A card for data that loads on its own, so a failure here does not hide the rest. */
function Loaded({ state, what, children }) {
  if (state.error) {
    return (
      <div className="py-8 text-center text-sm text-muted">
        <p>Could not load {what}. {state.error.message}</p>
        <button type="button" className="pill mt-3" onClick={state.reload}>Reload {what}</button>
      </div>
    )
  }
  return state.data === undefined ? <Skeleton rows={3} /> : children(state.data)
}

function Panel({ title, icon: Icon, action, className = '', order = 0, children }) {
  return (
    <section className={`panel animate-rise ${className}`} style={delay(order * 60)}>
      <header className="panel-title">
        <h2>{title}</h2>
        {action ?? (Icon && <Icon aria-hidden className="size-[1.35rem] shrink-0" />)}
      </header>
      {children}
    </section>
  )
}

function Figure({ label, value, note, to, filled, order }) {
  const Box = to ? Link : 'div'
  return (
    <Box to={to} className={`panel figure animate-rise ${to ? 'lift' : ''} ${filled ? 'filled' : ''}`} style={delay(order * 60)}>
      <span className="figure-label">
        <span>{label}</span>
        {to && <ArrowUpRight aria-hidden className="size-5 shrink-0" />}
      </span>
      <span className="figure-value">
        <strong>{value}</strong>
        <span>{note}</span>
      </span>
    </Box>
  )
}

function CourseCard({ item }) {
  const status = ASSIGNMENT_STATUS[item.status]
  const step = assignmentStep(item)
  const to = item.recordId ? `/records/${item.recordId}` : `/records/new?moduleId=${item.moduleId}`
  return (
    <Link to={item.status === 'COMPLETED' && !item.recordId ? '/training' : to} className="course lift">
      <span className="pill pill-small">
        <CalendarDays aria-hidden className="size-4" />
        {item.dueDate ? `Due date: ${formatDate(item.dueDate)}` : 'No due date'}
      </span>
      <h3>{item.module}</h3>
      <p>{item.trainingType} · {status.label}</p>
      <span className="course-progress">
        Progress
        <span aria-hidden="true" className="course-track"><span className="animate-grow-x" style={{ width: `${(step / 3) * 100}%` }} /></span>
        <span>{step}/3<span className="sr-only"> steps done</span></span>
      </span>
    </Link>
  )
}

function Courses({ items, modules }) {
  const [filter, setFilter] = useState('all')
  const shown = items.filter(FILTERS.find((f) => f.id === filter).match).slice(0, 2)
  return (
    <>
      <div role="group" aria-label="Filter my training" className="mt-5 flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button key={f.id} type="button" className="pill" aria-pressed={f.id === filter} onClick={() => setFilter(f.id)}>{f.label}</button>
        ))}
      </div>
      {shown.length === 0 ? (
        <p className="course-empty">
          {items.length === 0 ? 'Nothing is assigned to you yet.' : 'No training matches this filter.'}
        </p>
      ) : (
        <div className="courses-pair">{shown.map((item) => <CourseCard key={item.moduleId} item={item} />)}</div>
      )}
      <p className="mt-4 flex flex-wrap justify-between gap-2 text-sm text-muted">
        <Link to="/training" className="text-primary hover:underline">See my whole training plan</Link>
        <Link to="/catalog" className="hover:text-ink">{modules} modules offered · Browse the catalog</Link>
      </p>
    </>
  )
}

/** The most urgent course that still needs something from the employee. */
function NextUp({ items }) {
  const item = items.find((i) => i.status !== 'COMPLETED' && i.status !== 'UNDER_REVIEW') ?? items.find((i) => i.status !== 'COMPLETED')
  return (
    <>
      <p className="feature-top">
        <span>Next up</span>
        {item && <span className="feature-tag">{item.mandatory ? 'Mandatory' : 'Enrolled'}</span>}
      </p>
      <h2>{item ? item.module : 'You are all caught up'}</h2>
      <p>{item ? NEXT_STEP[item.status] : 'Nothing assigned is waiting. Look through the catalog for your next course.'}</p>
      {item && (
        <p className="flex flex-wrap gap-2">
          <span className="pill pill-small">{item.trainingType}</span>
          <span className="pill pill-small">
            <CalendarDays aria-hidden className="size-4" />
            {item.dueDate ? `Due date: ${formatDate(item.dueDate)}` : 'No due date'}
          </span>
        </p>
      )}
      <Link
        className="feature-main"
        to={!item ? '/catalog' : item.recordId ? `/records/${item.recordId}` : `/records/new?moduleId=${item.moduleId}`}
      >
        {!item ? 'Browse the catalog' : item.recordId ? 'Open the record' : 'Add a record'}
      </Link>
      <button type="button" className="feature-second" onClick={openAssistant}><Bot aria-hidden className="size-4" />Open assistant</button>
    </>
  )
}

function SkillSnapshot({ report }) {
  const { score, coverage, requiredSkills, skillsBelow } = report.summary
  if (score === null) {
    return <p className="mt-6 text-sm text-muted">No skills are required of you yet. <Link to="/skills" className="text-primary underline">See my skills</Link></p>
  }
  return (
    <>
      <div className="mt-5">
        <BarList maximum={100} format={(v) => `${v}%`} items={[{ name: 'Requirements met', total: Math.round((100 - score) * 10) / 10 }, { name: 'Skills assessed', total: coverage }]} />
      </div>
      <p className="mt-4 text-sm text-muted">
        {skillsBelow} of {requiredSkills} required skills are below the target level.
      </p>
      <Link to="/skills" className="mt-3 inline-block text-sm text-primary hover:underline">See my skills</Link>
    </>
  )
}

export default function EmployeeDashboard({ user, summary }) {
  const plan = useAsync((signal) => assignmentsApi.plan(user.employeeId, signal), user.employeeId)
  const gaps = useAsync((signal) => skillGapsApi.person(user.employeeId, signal), user.employeeId)

  return (
    <div className="learn">
      <div className="learn-head animate-rise">
        <h1>Welcome, {user.name}</h1>
        <p>Your training at a glance.</p>
      </div>
      <AsyncContent state={summary} skeletonRows={8}>
        {(data) => (
          <div className="bento">
            <div className="figures">
              <Figure order={0} filled label="Training completed" value={data.byStatus.COMPLETED} note={`of ${data.totalRecords} records`} to="/records?status=COMPLETED" />
              <Figure order={1} label="My records" value={data.totalRecords} note="in total" to="/records" />
              <Figure order={2} label="Under review" value={data.byStatus.UNDER_REVIEW} note="with an officer" to="/records?status=UNDER_REVIEW" />
              <Figure order={3} label="Expiring soon" value={data.expiringSoon} note="within 60 days" />
            </div>

            <Panel title="My progress" icon={ChartColumn} className="bento-chart" order={2}>
              {data.monthlySubmissions.length === 0
                ? <p className="mt-6 text-sm text-muted">No monthly figures yet.</p>
                : <MonthlyBars items={monthColumns(data.monthlySubmissions)} label="Training records you added in each of the last six months" unit="record" />}
            </Panel>

            <Panel title="My schedule" icon={CalendarDays} className="bento-side" order={3}>
              <Loaded state={plan} what="your schedule">{(p) => <EmployeeSchedule items={p.items} />}</Loaded>
            </Panel>

            <Panel
              title="My training" className="bento-courses" order={4}
              action={<Link to="/records/new" className="pill pill-solid"><Plus aria-hidden className="size-4" />New record</Link>}
            >
              <Loaded state={plan} what="your training">{(p) => <Courses items={p.items} modules={data.activeModules} />}</Loaded>
            </Panel>

            <section className="panel filled feature bento-side animate-rise" style={delay(300)}>
              <Loaded state={plan} what="your next course">{(p) => <NextUp items={p.items} />}</Loaded>
            </section>

            <Panel title="Recent records" icon={FileText} className="bento-recent" order={6}>
              {data.recentRecords.length === 0 ? (
                <p className="mt-6 text-sm text-muted">Your training records will appear here.</p>
              ) : (
                <ul className="mt-2 divide-y divide-line">
                  {data.recentRecords.map((record) => (
                    <li key={record.id}>
                      <Link to={`/records/${record.id}`} className="flex flex-wrap items-center justify-between gap-2 py-3 hover:text-primary">
                        <span className="min-w-0">
                          <span className="block truncate text-sm">{record.moduleName}</span>
                          <span className="block text-xs text-muted">Added {formatDate(record.createdAt)}</span>
                        </span>
                        <StatusBadge status={record.displayStatus} />
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </Panel>

            <Panel title="Skill development" icon={Target} className="bento-chart" order={7}>
              <Loaded state={gaps} what="your skills">{(report) => <SkillSnapshot report={report} />}</Loaded>
            </Panel>

            <Panel title="By status" className="bento-side" order={8}>
              <ul className="circles">
                {Object.entries(STATUS).map(([key, meta]) => (
                  <li key={key}>
                    <Link to={`/records?status=${key}`}>
                      <span className="circle">{data.byStatus[key]}</span>
                      <span>{meta.label}</span>
                    </Link>
                  </li>
                ))}
              </ul>
            </Panel>

            <Panel title="By training type" className="bento-wide" order={9}>
              <div className="mt-5"><BarList items={data.byType} /></div>
            </Panel>
            <Panel title="Most recorded modules" className="bento-side" order={10}>
              <div className="mt-5"><BarList items={data.topModules} /></div>
            </Panel>
          </div>
        )}
      </AsyncContent>
    </div>
  )
}
