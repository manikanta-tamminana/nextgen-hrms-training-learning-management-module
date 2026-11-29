import { ArrowDown, ArrowUp, ArrowUpDown, ChevronLeft, ChevronRight } from 'lucide-react'
import Button from './Button.jsx'

/** Wide tables scroll inside their card; on phones each row becomes a card. */
export function Table({ caption, head, children }) {
  return (
    // "relative" keeps visually hidden cell text inside the scrolling area.
    <div className="relative overflow-x-auto">
      <table className="data-table w-full min-w-[40rem] border-collapse text-left text-sm max-sm:min-w-0">
        <caption className="sr-only">{caption}</caption>
        <thead className="border-b border-line text-xs text-muted">
          <tr>{head}</tr>
        </thead>
        <tbody className="divide-y divide-line">{children}</tbody>
      </table>
    </div>
  )
}

export function Th({ children, className = '' }) {
  return <th scope="col" className={`px-5 py-3.5 font-medium ${className}`}>{children}</th>
}

/** @param label the column name, shown beside the value on phones */
export function Td({ children, label, className = '' }) {
  return (
    <td data-label={label} className={`px-5 py-3.5 align-top ${className}`}>
      <div className="data-cell">{children}</div>
    </td>
  )
}

export function SortableTh({ field, sort, direction, onSort, children }) {
  const active = sort === field
  const Icon = !active ? ArrowUpDown : direction === 'asc' ? ArrowUp : ArrowDown
  return (
    <th
      scope="col"
      aria-sort={active ? (direction === 'asc' ? 'ascending' : 'descending') : 'none'}
      className="px-5 py-3.5 font-medium"
    >
      <button
        type="button"
        onClick={() => onSort(field, active && direction === 'asc' ? 'desc' : 'asc')}
        className={`inline-flex items-center gap-1.5 transition-colors hover:text-ink ${active ? 'text-primary' : ''}`}
      >
        {children}
        <Icon aria-hidden className="size-3" />
      </button>
    </th>
  )
}

export function Pagination({ page, totalPages, totalElements, onChange }) {
  if (totalElements === 0) return null
  return (
    <nav aria-label="Pagination" className="flex flex-wrap items-center justify-between gap-2 border-t border-line px-5 py-3.5 text-sm text-muted">
      <span>{totalElements} result{totalElements === 1 ? '' : 's'}</span>
      <div className="flex items-center gap-3">
        <Button variant="secondary" size="sm" icon={ChevronLeft} disabled={page <= 0} onClick={() => onChange(page - 1)}>Previous</Button>
        <span>Page {page + 1} of {Math.max(totalPages, 1)}</span>
        <Button variant="secondary" size="sm" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
          Next <ChevronRight aria-hidden className="size-4" />
        </Button>
      </div>
    </nav>
  )
}
