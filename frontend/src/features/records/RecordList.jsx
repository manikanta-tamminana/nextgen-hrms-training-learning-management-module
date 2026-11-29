import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { LayoutGrid, Paperclip, Table2, X } from 'lucide-react'
import { catalogApi, recordsApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import { useDebouncedValue } from '../../hooks/useDebouncedValue.js'
import Button from '../../components/ui/Button.jsx'
import { Card, StatusBadge } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { Pagination, SortableTh, Table, Td, Th } from '../../components/ui/table.jsx'
import { STATUS } from '../../utils/constants.js'
import { formatDate } from '../../utils/format.js'
import { delay } from '../../utils/motion.js'
import Avatar from '../../components/ui/Avatar.jsx'
import { FilterSelect, SearchInput } from '../../components/ui/controls.jsx'

function RecordCards({ records, showEmployee }) {
  return (
    <ul className="grid grid-cols-1 gap-4 p-4 sm:grid-cols-2 xl:grid-cols-3">
      {records.map((record, index) => (
        <li key={record.id} className="animate-rise" style={delay(index * 45)}>
          <Link to={`/records/${record.id}`} className="lift flex h-full flex-col gap-2 rounded-2xl border border-edge bg-raised/40 p-4">
            <div className="flex items-start justify-between gap-2">
              <span className="text-xs font-semibold text-muted">#{record.id}</span>
              <StatusBadge status={record.displayStatus} />
            </div>
            <p className="text-sm font-semibold text-primary">{record.moduleName}</p>
            {showEmployee && <p className="text-sm">{record.employeeName} <span className="text-muted">· {record.employeeId}</span></p>}
            <p className="text-xs text-muted">{record.trainingType} · {record.instructorName ?? 'No instructor'}</p>
            <p className="mt-auto flex items-center justify-between text-xs text-muted">
              <span>Issued: {formatDate(record.issueDate)}</span>
              {record.hasCertificate && <span className="flex items-center gap-1"><Paperclip aria-hidden className="size-3" />Certificate</span>}
            </p>
          </Link>
        </li>
      ))}
    </ul>
  )
}

function RecordTable({ records, showEmployee, sort, direction, onSort }) {
  const sortProps = { sort, direction, onSort }
  return (
    <Table
      caption="Training records"
      head={(
        <>
          {showEmployee && <SortableTh field="employee" {...sortProps}>Employee</SortableTh>}
          <SortableTh field="module" {...sortProps}>Module</SortableTh>
          <Th>Instructor</Th>
          <SortableTh field="issueDate" {...sortProps}>Issued</SortableTh>
          <SortableTh field="status" {...sortProps}>Status</SortableTh>
          <SortableTh field="createdAt" {...sortProps}>Added</SortableTh>
          <Th><span className="sr-only">Actions</span></Th>
        </>
      )}
    >
      {records.map((record) => (
        <tr key={record.id}>
          {showEmployee && (
            <Td label="Employee">
              <span className="flex items-start gap-3 max-sm:justify-end">
                <Avatar name={record.employeeName} size="sm" />
                <span>
                  <span className="block font-semibold">{record.employeeName}</span>
                  <span className="block text-xs text-muted">{record.employeeId} · {record.department ?? 'No department'}</span>
                </span>
              </span>
            </Td>
          )}
          <Td label="Module">
            <span className="block font-medium">{record.moduleName}</span>
            <span className="block text-xs text-muted">{record.trainingType}</span>
          </Td>
          <Td label="Instructor">{record.instructorName ?? '—'}</Td>
          <Td label="Issued" className="whitespace-nowrap">{formatDate(record.issueDate)}</Td>
          <Td label="Status"><StatusBadge status={record.displayStatus} /></Td>
          <Td label="Added" className="whitespace-nowrap text-muted">{formatDate(record.createdAt)}</Td>
          <Td>
            <Button to={`/records/${record.id}`} variant="secondary" size="sm" aria-label={`Open record ${record.id}`}>Open</Button>
          </Td>
        </tr>
      ))}
    </Table>
  )
}

/**
 * Searchable, filterable, sortable and paginated records. Filters live in the
 * address bar, so a view can be bookmarked and survives going back.
 *
 * @param fixed filters the user cannot change (for example the review queue)
 */
export default function RecordList({ fixed = {}, showEmployee, emptyTitle = 'No training records found', emptyAction }) {
  const { isAdmin } = useAuth()
  const [params, setParams] = useSearchParams()
  const [view, setView] = useState('table')
  const [search, setSearch] = useState(params.get('q') ?? '')
  const debouncedSearch = useDebouncedValue(search)

  // Quick search can change the address while this list is open; the box follows it.
  const addressSearch = params.get('q') ?? ''
  const [seenSearch, setSeenSearch] = useState(addressSearch)
  if (addressSearch !== seenSearch) {
    setSeenSearch(addressSearch)
    if (addressSearch !== debouncedSearch.trim()) setSearch(addressSearch)
  }

  const options = useAsync(async (signal) => {
    const [modules, departments] = await Promise.all([
      catalogApi.modules.list(signal),
      isAdmin ? catalogApi.departments.list(signal) : Promise.resolve([]),
    ])
    return { modules, departments }
  })

  const read = (name, fallback = '') => params.get(name) ?? fallback
  const query = {
    q: debouncedSearch.trim(),
    status: read('status'),
    moduleId: read('moduleId'),
    departmentId: read('departmentId'),
    sort: read('sort', 'createdAt'),
    direction: read('direction', 'desc'),
    // A new search always starts at the first page.
    page: debouncedSearch.trim() === read('q').trim() ? Number(read('page', '0')) || 0 : 0,
    size: view === 'grid' ? 9 : 10,
    ...fixed,
  }
  const records = useAsync((signal) => recordsApi.search(query, signal), JSON.stringify(query))

  const setFilters = (changes) => {
    const next = new URLSearchParams(params)
    Object.entries({ q: debouncedSearch.trim(), page: '', ...changes }).forEach(([name, value]) => {
      if (value === '' || value === null) next.delete(name)
      else next.set(name, value)
    })
    setParams(next, { replace: true })
  }

  const filtered = Boolean(query.q || params.get('status') || params.get('moduleId') || params.get('departmentId'))
  const clear = () => {
    setSearch('')
    setParams({}, { replace: true })
  }

  return (
    <Card bodyClassName="p-0">
      <div className="flex flex-wrap items-center gap-2 border-b border-line p-4">
        <SearchInput
          label="Search records" value={search} onChange={(event) => setSearch(event.target.value)}
          placeholder={showEmployee ? 'Search name, ID, module or certificate no.' : 'Search module or certificate no.'}
        />
        {!fixed.status && (
          <FilterSelect label="Filter by status" value={query.status} onChange={(e) => setFilters({ status: e.target.value })}>
            <option value="">All statuses</option>
            {Object.entries(STATUS).map(([value, meta]) => <option key={value} value={value}>{meta.label}</option>)}
          </FilterSelect>
        )}
        <FilterSelect label="Filter by module" value={query.moduleId} onChange={(e) => setFilters({ moduleId: e.target.value })}>
          <option value="">All modules</option>
          {(options.data?.modules ?? []).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
        </FilterSelect>
        {isAdmin && !fixed.employeeId && (
          <FilterSelect label="Filter by department" value={query.departmentId} onChange={(e) => setFilters({ departmentId: e.target.value })}>
            <option value="">All departments</option>
            {(options.data?.departments ?? []).map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </FilterSelect>
        )}
        {filtered && <Button variant="ghost" size="sm" icon={X} onClick={clear}>Clear</Button>}
        <div role="group" aria-label="Layout" className="ml-auto flex rounded-full border border-edge p-1">
          {[{ id: 'table', icon: Table2, label: 'Table view' }, { id: 'grid', icon: LayoutGrid, label: 'Grid view' }].map(({ id, icon: Icon, label }) => (
            <button
              key={id} type="button" aria-label={label} aria-pressed={view === id}
              onClick={() => {
                setView(id)
                setFilters({})
              }}
              className={`flex size-9 items-center justify-center rounded-full transition-colors ${view === id ? 'bg-primary text-on-primary' : 'text-muted hover:bg-raised hover:text-ink'}`}
            >
              <Icon aria-hidden className="size-4" />
            </button>
          ))}
        </div>
      </div>

      <div aria-busy={records.loading} className={records.loading && records.data ? 'opacity-60' : ''}>
        <AsyncContent state={records}>
          {(page) => page.items.length === 0 ? (
            <EmptyState
              title={filtered ? 'Nothing matches these filters' : emptyTitle}
              action={filtered ? <Button variant="secondary" size="sm" onClick={clear}>Clear filters</Button> : emptyAction}
            />
          ) : (
            <>
              {view === 'grid'
                ? <RecordCards records={page.items} showEmployee={showEmployee} />
                : (
                  <RecordTable
                    records={page.items} showEmployee={showEmployee} sort={query.sort} direction={query.direction}
                    onSort={(sort, direction) => setFilters({ sort, direction })}
                  />
                )}
              <Pagination
                page={page.page} totalPages={page.totalPages} totalElements={page.totalElements}
                onChange={(next) => setFilters({ page: String(next) })}
              />
            </>
          )}
        </AsyncContent>
      </div>
    </Card>
  )
}
