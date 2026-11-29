import { Link } from 'react-router-dom'
import { assignmentsApi } from '../../api/index.js'
import { useAsync } from '../../hooks/useAsync.js'
import { Badge, Card } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { Table, Td, Th } from '../../components/ui/table.jsx'
import { formatDate } from '../../utils/format.js'

const percent = (part, whole) => (whole === 0 ? null : Math.round((part / whole) * 100))

function Figure({ label, part, whole, unit }) {
  const value = percent(part, whole)
  return (
    <div role="group" aria-label={label} className="animate-rise rounded-card border border-edge bg-surface p-5">
      <p className="text-sm font-medium text-muted">{label}</p>
      <p className="mt-1 font-display text-3xl font-semibold tabular-nums">{value === null ? '—' : `${value}%`}</p>
      <p className="mt-1 text-xs text-muted">{part} of {whole} {unit}</p>
      <div aria-hidden className="mt-3 h-2 rounded-full bg-raised">
        <div className="animate-grow-x h-2 rounded-full bg-series" style={{ width: `${value ?? 0}%` }} />
      </div>
    </div>
  )
}

function Rates({ caption, first, groups }) {
  if (groups.length === 0) return <EmptyState title="Nothing assigned yet" />
  return (
    <Table caption={caption} head={<><Th>{first}</Th><Th>Completed</Th><Th>Rate</Th><Th>Overdue</Th></>}>
      {groups.map((group) => (
        <tr key={group.name}>
          <Td label={first} className="font-semibold">{group.name}</Td>
          <Td label="Completed" className="tabular-nums">{group.completed} of {group.assigned}</Td>
          <Td label="Rate" className="tabular-nums">{percent(group.completed, group.assigned)}%</Td>
          <Td label="Overdue" className="tabular-nums">{group.overdue}</Td>
        </tr>
      ))}
    </Table>
  )
}

/** The three headline completion rates. */
export function CompletionFigures({ data }) {
  return (
    <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
      <Figure label="Mandatory courses completed" part={data.mandatoryCompleted} whole={data.mandatoryAssignments} unit="mandatory assignments" />
      <Figure label="Employees fully compliant" part={data.employeesCompliant} whole={data.employeesWithMandatory} unit="people with mandatory training" />
      <Figure label="All assigned training completed" part={data.completed} whole={data.assignments} unit="assignments" />
    </div>
  )
}

/** Completion across active employees and those without a login. */
export default function Compliance() {
  const state = useAsync(assignmentsApi.compliance)
  return (
    <AsyncContent state={state}>
      {(data) => (
        <div className="space-y-6">
          <CompletionFigures data={data} />
          <Card title="By module" description="Lowest rates show where to act." bodyClassName="p-0">
            <Rates caption="Completion by module" first="Module" groups={[...data.byModule].sort((a, b) => a.completed / a.assigned - b.completed / b.assigned)} />
          </Card>
          <Card title="By department" bodyClassName="p-0">
            <Rates caption="Completion by department" first="Department" groups={data.byDepartment} />
          </Card>
          <Card title={`Overdue (${data.overdue})`} bodyClassName="p-0">
            {data.overdueList.length === 0 ? <EmptyState title="Nothing is overdue" /> : (
              <Table caption="Overdue training" head={<><Th>Employee</Th><Th>Module</Th><Th>Due</Th><Th>Kind</Th></>}>
                {data.overdueList.map((item) => (
                  <tr key={`${item.employeeId}-${item.module}`}>
                    <Td label="Employee">
                      <Link className="font-semibold text-primary hover:underline" to={`/employees/${encodeURIComponent(item.employeeId)}`}>{item.name}</Link>
                      <span className="block text-xs text-muted">{item.department}</span>
                    </Td>
                    <Td label="Module">{item.module}</Td>
                    <Td label="Due" className="whitespace-nowrap">{formatDate(item.dueDate)}</Td>
                    <Td label="Kind"><Badge tone={item.mandatory ? 'serious' : 'neutral'}>{item.mandatory ? 'Mandatory' : 'Assigned'}</Badge></Td>
                  </tr>
                ))}
              </Table>
            )}
            {data.overdue > data.overdueList.length && <p className="border-t border-line px-5 py-3 text-xs text-muted">Showing the {data.overdueList.length} oldest.</p>}
          </Card>
        </div>
      )}
    </AsyncContent>
  )
}
