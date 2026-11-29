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
    <div role="group" aria-label={label} className="animate-rise rounded-2xl border border-line bg-white p-5 shadow-card">
      <p className="text-sm font-medium text-muted">{label}</p>
      <p className="mt-1 text-3xl font-extrabold tabular-nums">{value === null ? '—' : `${value}%`}</p>
      <p className="mt-1 text-xs text-muted">{part} of {whole} {unit}</p>
      <div aria-hidden className="mt-3 h-2 rounded-full bg-canvas">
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
          <Td className="font-semibold">{group.name}</Td>
          <Td className="tabular-nums">{group.completed} of {group.assigned}</Td>
          <Td className="tabular-nums">{percent(group.completed, group.assigned)}%</Td>
          <Td className="tabular-nums">{group.overdue}</Td>
        </tr>
      ))}
    </Table>
  )
}

/** Completion across active employees and those without a login. */
export default function Compliance() {
  const state = useAsync(assignmentsApi.compliance)
  return (
    <AsyncContent state={state}>
      {(data) => (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
            <Figure label="Mandatory courses completed" part={data.mandatoryCompleted} whole={data.mandatoryAssignments} unit="mandatory assignments" />
            <Figure label="Employees fully compliant" part={data.employeesCompliant} whole={data.employeesWithMandatory} unit="people with mandatory training" />
            <Figure label="All assigned training completed" part={data.completed} whole={data.assignments} unit="assignments" />
          </div>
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
                    <Td>
                      <Link className="font-semibold text-brand-700 hover:underline" to={`/employees/${encodeURIComponent(item.employeeId)}`}>{item.name}</Link>
                      <span className="block text-xs text-muted">{item.department}</span>
                    </Td>
                    <Td>{item.module}</Td>
                    <Td className="whitespace-nowrap">{formatDate(item.dueDate)}</Td>
                    <Td><Badge tone={item.mandatory ? 'serious' : 'neutral'}>{item.mandatory ? 'Mandatory' : 'Assigned'}</Badge></Td>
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
