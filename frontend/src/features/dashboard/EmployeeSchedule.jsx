import { Link } from 'react-router-dom'
import { CalendarDays } from 'lucide-react'
import { ASSIGNMENT_STATUS } from '../../utils/constants.js'
import { formatDate, todayIso } from '../../utils/format.js'

const weekday = new Intl.DateTimeFormat('en-IN', { weekday: 'narrow' })
const dayName = new Intl.DateTimeFormat('en-IN', { weekday: 'long', day: 'numeric', month: 'long' })

function nextSevenDays() {
  const [year, month, day] = todayIso().split('-').map(Number)
  return Array.from({ length: 7 }, (_, offset) => {
    const date = new Date(year, month - 1, day + offset)
    const pad = (n) => String(n).padStart(2, '0')
    return { date, iso: `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}` }
  })
}

/** The coming week, and the assigned courses that fall due first. */
export default function EmployeeSchedule({ items }) {
  const open = items.filter((item) => item.status !== 'COMPLETED' && item.dueDate)
  const soonest = [...open].sort((a, b) => a.dueDate.localeCompare(b.dueDate)).slice(0, 3)

  return (
    <>
      <ol className="week" aria-label="The next seven days">
        {nextSevenDays().map(({ date, iso }, index) => {
          const due = open.filter((item) => item.dueDate === iso).length
          return (
            <li key={iso} aria-label={`${dayName.format(date)}${due ? `, ${due} due` : ''}`}>
              <span aria-hidden="true">{weekday.format(date)}</span>
              <span aria-hidden="true" className="week-day" data-today={index === 0 || undefined} data-due={due > 0 || undefined}>
                {date.getDate()}
              </span>
            </li>
          )
        })}
      </ol>
      {soonest.length === 0 ? (
        <p className="mt-8 text-center text-sm text-muted">Nothing with a due date is waiting for you.</p>
      ) : (
        <ul className="mt-2">
          {soonest.map((item) => {
            const status = ASSIGNMENT_STATUS[item.status]
            const Icon = status.icon ?? CalendarDays
            return (
              <li key={item.moduleId}>
                <Link to={item.recordId ? `/records/${item.recordId}` : '/training'} className="agenda">
                  <span aria-hidden="true" className="agenda-icon"><Icon className="size-5" /></span>
                  <span className="min-w-0 grow">
                    <span className="agenda-title">{item.module}</span>
                    <span className="agenda-note">{item.mandatory ? 'Mandatory' : 'Enrolled'} · {status.label}</span>
                  </span>
                  <span className="agenda-when">
                    <span>{formatDate(item.dueDate).slice(0, 6)}</span>
                    <span className="agenda-note">due</span>
                  </span>
                </Link>
              </li>
            )
          })}
        </ul>
      )}
    </>
  )
}
