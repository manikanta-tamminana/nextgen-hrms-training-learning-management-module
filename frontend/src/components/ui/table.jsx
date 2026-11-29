import { ArrowDown, ArrowUp, ArrowUpDown, ChevronLeft, ChevronRight } from 'lucide-react'
import Button from './Button.jsx'

/** Wraps wide tables so only the table scrolls on small screens. */
export function Table({ caption, head, children }) {
  return (
    // "relative" keeps visually hidden cell text inside the scrolling area.
    <div className="relative overflow-x-auto">
      <table className="w-full min-w-[40rem] border-collapse text-left text-sm">
        <caption className="sr-only">{caption}</caption>
        <thead className="border-b border-line bg-canvas/70 text-xs uppercase tracking-wide text-muted">
          <tr>{head}</tr>
        </thead>
        <tbody className="divide-y divide-line">{children}</tbody>
      </table>
    </div>
  )
}

export function Th({ children, className = '' }) {
  return <th scope="col" className={`px-4 py-3 font-semibold ${className}`}>{children}</th>
}

export function Td({ children, className = '' }) {
  return <td className={`px-4 py-3 align-top ${className}`}>{children}</td>
}

export function SortableTh({ field, sort, direction, onSort, children }) {
  const active = sort === field
  const Icon = !active ? ArrowUpDown : direction === 'asc' ? ArrowUp : ArrowDown
  return (
    <th
      scope="col"
      aria-sort={active ? (direction === 'asc' ? 'ascending' : 'descending') : 'none'}
      className="px-4 py-3 font-semibold"
    >
      <button
        type="button"
        onClick={() => onSort(field, active && direction === 'asc' ? 'desc' : 'asc')}
        className={`inline-flex items-center gap-1 uppercase tracking-wide hover:text-ink ${active ? 'text-ink' : ''}`}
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
    <nav aria-label="Pagination" className="flex flex-wrap items-center justify-between gap-2 border-t border-line px-4 py-3 text-sm text-muted">
      <span>{totalElements} result{totalElements === 1 ? '' : 's'}</span>
      <div className="flex items-center gap-2">
        <Button variant="secondary" size="sm" icon={ChevronLeft} disabled={page <= 0} onClick={() => onChange(page - 1)}>Previous</Button>
        <span>Page {page + 1} of {Math.max(totalPages, 1)}</span>
        <Button variant="secondary" size="sm" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
          Next <ChevronRight aria-hidden className="size-4" />
        </Button>
      </div>
    </nav>
  )
}
