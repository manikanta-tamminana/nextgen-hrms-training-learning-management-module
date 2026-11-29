import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Plus, Search } from 'lucide-react'
import { catalogApi, employeesApi } from '../api/index.js'
import { useAsync } from '../hooks/useAsync.js'
import { useDebouncedValue } from '../hooks/useDebouncedValue.js'
import Button from '../components/ui/Button.jsx'
import { Badge, Card, PageHeader } from '../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../components/ui/feedback.jsx'
import { Pagination, SortableTh, Table, Td, Th } from '../components/ui/table.jsx'
import Avatar from '../components/ui/Avatar.jsx'
import EmployeeActions from '../features/employees/EmployeeActions.jsx'
import EmployeeFormModal from '../features/employees/EmployeeFormModal.jsx'
import { ACCOUNT_STATUS, ROLE_LABEL } from '../utils/constants.js'

const CONTROL = 'rounded-lg border border-line bg-white px-3 py-2 text-sm shadow-sm transition-all hover:border-brand-300 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/15'

export default function EmployeesPage() {
  const [params, setParams] = useSearchParams()
  const [search, setSearch] = useState('')
  const q = useDebouncedValue(search).trim()
  const [departmentId, setDepartmentId] = useState('')
  const [direction, setDirection] = useState('asc')
  const [pageChoice, setPageChoice] = useState({ filters: '', page: 0 })
  const [adding, setAdding] = useState(false)
  const accountStatus = params.get('accountStatus') ?? ''

  // The page number only applies to the filters it was chosen for.
  const filters = JSON.stringify([q, departmentId, accountStatus, direction])
  const page = pageChoice.filters === filters ? pageChoice.page : 0
  const query = { q, departmentId, accountStatus, direction, page, size: 10 }

  const employees = useAsync((signal) => employeesApi.search(query, signal), JSON.stringify(query))
  const departments = useAsync(catalogApi.departments.list)
  const departmentList = departments.data ?? []

  return (
    <>
      <PageHeader
        title="Employees"
        description="Directory, registrations and sign-in access."
        actions={<Button icon={Plus} onClick={() => setAdding(true)} disabled={!departments.data}>Add employee</Button>}
      />
      <Card bodyClassName="p-0">
        <div role="group" aria-label="Account status" className="flex flex-wrap gap-1 border-b border-line p-3">
          {[['', 'All'], ...Object.entries(ACCOUNT_STATUS).map(([key, meta]) => [key, meta.label])].map(([value, label]) => (
            <button
              key={value} type="button" aria-pressed={accountStatus === value}
              onClick={() => setParams(value ? { accountStatus: value } : {}, { replace: true })}
              className={`rounded-lg px-3.5 py-2 text-sm font-semibold transition-all duration-200 hover:-translate-y-0.5 ${accountStatus === value ? 'bg-gradient-to-r from-brand-700 to-brand-600 text-white shadow-md' : 'text-muted hover:bg-canvas'}`}
            >
              {label}
            </button>
          ))}
        </div>
        <div className="flex flex-wrap gap-2 border-b border-line p-4">
          <div className="relative min-w-[14rem] grow">
            <Search aria-hidden className="pointer-events-none absolute left-3 top-2.5 size-4 text-muted" />
            <input type="search" aria-label="Search employees" placeholder="Search name or ID" value={search} onChange={(e) => setSearch(e.target.value)} className={`${CONTROL} w-full pl-9`} />
          </div>
          <select aria-label="Filter by department" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)} className={CONTROL}>
            <option value="">All departments</option>
            {departmentList.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
        </div>

        <AsyncContent state={employees}>
          {(result) => result.items.length === 0 ? (
            <EmptyState title={accountStatus === 'PENDING' ? 'No registrations are waiting' : 'No employees found'} />
          ) : (
            <>
              <Table
                caption="Employees"
                head={(
                  <>
                    <SortableTh field="name" sort="name" direction={direction} onSort={(_, next) => setDirection(next)}>Employee</SortableTh>
                    <Th>Department</Th><Th>Role</Th><Th>Account</Th><Th><span className="sr-only">Actions</span></Th>
                  </>
                )}
              >
                {result.items.map((employee) => {
                  const account = ACCOUNT_STATUS[employee.accountStatus]
                  return (
                    <tr key={employee.employeeId} className="hover:bg-canvas/60">
                      <Td>
                        <span className="flex items-center gap-3">
                          <Avatar name={employee.name} />
                          <span>
                            <Link to={`/employees/${encodeURIComponent(employee.employeeId)}`} className="font-semibold text-brand-700 hover:underline">{employee.name}</Link>
                            <span className="block text-xs text-muted">{employee.employeeId}</span>
                          </span>
                        </span>
                      </Td>
                      <Td>
                        {employee.department ?? '—'}
                        {employee.jobRole && <span className="block text-xs text-muted">{employee.jobRole}</span>}
                      </Td>
                      <Td>{employee.accountStatus === 'ACTIVE' ? ROLE_LABEL[employee.role] : '—'}</Td>
                      <Td><Badge tone={account.tone}>{account.label}</Badge></Td>
                      <Td><EmployeeActions employee={employee} departments={departmentList} onChanged={employees.reload} /></Td>
                    </tr>
                  )
                })}
              </Table>
              <Pagination page={result.page} totalPages={result.totalPages} totalElements={result.totalElements} onChange={(next) => setPageChoice({ filters, page: next })} />
            </>
          )}
        </AsyncContent>
      </Card>
      {adding && <EmployeeFormModal departments={departmentList} onClose={() => setAdding(false)} onSaved={employees.reload} />}
    </>
  )
}
