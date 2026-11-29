import { formatMonth } from '../../utils/format.js'

const longMonth = new Intl.DateTimeFormat('en-IN', { month: 'long', year: 'numeric' })

/** The server's [{ name: "2026-01", total }] as chart columns. */
export function monthColumns(months) {
  return months.map(({ name, total }) => {
    const [year, month] = name.split('-').map(Number)
    return { key: name, short: formatMonth(name), long: longMonth.format(new Date(year, month - 1, 1)), total }
  })
}

/** How far a training record is: added (1), certificate sent (2), decided (3). */
export const RECORD_STEP = { IN_PROGRESS: 1, UNDER_REVIEW: 2, REJECTED: 2, COMPLETED: 3, EXPIRED: 3 }

/** The same three steps for an assigned course, which may not have a record yet. */
export function assignmentStep(item) {
  if (item.status === 'COMPLETED') return 3
  if (item.status === 'UNDER_REVIEW' || item.status === 'CORRECTION_NEEDED') return 2
  return item.recordId ? 1 : 0
}
