const dateFormat = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
const monthFormat = new Intl.DateTimeFormat('en-IN', { month: 'short' })

/** Formats "2026-01-12" or a date-time string without time-zone surprises. */
export function formatDate(value) {
  if (!value) return '—'
  const [year, month, day] = value.slice(0, 10).split('-').map(Number)
  return dateFormat.format(new Date(year, month - 1, day))
}

/** "2026-01" -> "Jan" */
export function formatMonth(value) {
  const [year, month] = value.split('-').map(Number)
  return monthFormat.format(new Date(year, month - 1, 1))
}

/** Today as yyyy-mm-dd in the browser's own time zone. */
export function todayIso() {
  const now = new Date()
  const local = new Date(now.getTime() - now.getTimezoneOffset() * 60_000)
  return local.toISOString().slice(0, 10)
}

/*
 * The server decides what "today" is, in the organisation's time zone, and enforces
 * the date rules. That day can be one ahead of or behind this browser's, so date
 * fields allow one day of slack instead of refusing a date the server accepts.
 */
function daysFromToday(days) {
  const [year, month, day] = todayIso().split('-').map(Number)
  return new Date(Date.UTC(year, month - 1, day + days)).toISOString().slice(0, 10)
}

export const latestIssueDate = () => daysFromToday(1)

export const earliestDueDate = () => daysFromToday(-1)
