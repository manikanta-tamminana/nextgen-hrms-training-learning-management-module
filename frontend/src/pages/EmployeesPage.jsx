import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Plus } from 'lucide-react'
import { catalogApi, employeesApi } from '../api/index.js'
import { useAsync } from '../hooks/useAsync.js'
import { useDebouncedValue } from '../hooks/useDebouncedValue.js'
import Button from '../components/ui/Button.jsx'
import { Badge, Card, PageHeader } from '../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../components/ui/feedback.jsx'
import { Pagination, SortableTh, Table, Td, Th } from '../components/ui/table.jsx'
import Avatar from '../components/ui/Avatar.jsx'
import { FilterSelect, SearchInput, Tabs } from '../components/ui/controls.jsx'
import EmployeeActions from '../features/employees/EmployeeActions.jsx'
import EmployeeFormModal from '../features/employees/EmployeeFormModal.jsx'
import { ACCOUNT_STATUS, ROLE_LABEL } from '../utils/constants.js'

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
        <div className="border-b border-line p-4">
          <Tabs
            label="Account status" value={accountStatus}
            options={[{ value: '', label: 'All' }, ...Object.entries(ACCOUNT_STATUS).map(([value, meta]) => ({ value, label: meta.label }))]}
            onChange={(value) => setParams(value ? { accountStatus: value } : {}, { replace: true })}
          />
        </div>
        <div className="flex flex-wrap gap-2 border-b border-line p-4">
          <SearchInput label="Search employees" placeholder="Search name or ID" value={search} onChange={(e) => setSearch(e.target.value)} />
          <FilterSelect label="Filter by department" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
            <option value="">All departments</option>
            {departmentList.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </FilterSelect>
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
                    <tr key={employee.employeeId}>
                      <Td label="Employee">
                        <span className="flex items-center gap-3 max-sm:justify-end">
                          <Avatar name={employee.name} />
                          <span>
                            <Link to={`/employees/${encodeURIComponent(employee.employeeId)}`} className="font-semibold text-primary hover:underline">{employee.name}</Link>
                            <span className="block text-xs text-muted">{employee.employeeId}</span>
                          </span>
                        </span>
                      </Td>
                      <Td label="Department">
                        {employee.department ?? '—'}
                        {employee.jobRole && <span className="block text-xs text-muted">{employee.jobRole}</span>}
                      </Td>
                      <Td label="Role">{employee.accountStatus === 'ACTIVE' ? ROLE_LABEL[employee.role] : '—'}</Td>
                      <Td label="Account"><Badge tone={account.tone}>{account.label}</Badge></Td>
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
