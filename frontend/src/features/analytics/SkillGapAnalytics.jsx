import { Link } from 'react-router-dom'
import BarList from '../../components/charts/BarList.jsx'
import { Card } from '../../components/ui/display.jsx'
import { EmptyState } from '../../components/ui/feedback.jsx'
import { Table, Td, Th } from '../../components/ui/table.jsx'
import { percent } from './format.js'

const PEOPLE_SHOWN = 10

/** The organisation's skill gaps, as the server calculated them. */
export default function SkillGapAnalytics({ data }) {
  const { totals } = data
  if (totals.employeesScored === 0) {
    return (
      <Card>
        <EmptyState title="No skill gaps to show" message="Nobody in this selection has skill requirements yet." />
      </Card>
    )
  }
  const departments = data.departments
    .filter((d) => d.averageScore !== null)
    .map((d) => ({ name: d.department ?? 'No department', total: d.averageScore }))

  return (
    <div className="space-y-5">
      <dl className="exec-three">
        {[
          ['Average gap score', percent(totals.averageScore), '0% means every requirement is met'],
          ['Skills assessed', percent(totals.coverage), 'Required skills with verified or training evidence'],
          ['People scored', `${totals.employeesScored} of ${totals.employees}`, `${totals.employeesWithoutRequirements} have no requirements`],
        ].map(([label, value, note]) => (
          <div key={label} className="exec-stat">
            <dt className="exec-stat-label">{label}</dt>
            <dd><strong className="font-display text-3xl font-semibold">{value}</strong></dd>
            <dd className="exec-stat-note">{note}</dd>
          </div>
        ))}
      </dl>

      <div className="exec-two">
        <Card title="Average gap score by department" description="Higher means further from the requirement.">
          <BarList items={departments} maximum={100} format={(v) => `${v}%`} />
        </Card>
        <Card title="Skills needing attention" description="Gap points are missing levels multiplied by importance.">
          <BarList items={data.skills.slice(0, 6).map((s) => ({ name: s.skill, total: s.gapPoints }))} emptyMessage="Every requirement is met." />
        </Card>
      </div>

      <Card title="Skills" bodyClassName="p-0">
        <Table caption="Skill gaps by skill" head={<><Th>Skill</Th><Th>Required of</Th><Th>Below level</Th><Th>Not assessed</Th><Th>Assessed</Th></>}>
          {data.skills.map((s) => (
            <tr key={s.skillId}>
              <Td label="Skill"><span className="font-medium">{s.skill}</span><span className="block text-xs text-muted">{s.category ?? 'Uncategorised'}</span></Td>
              <Td label="Required of" className="tabular-nums">{s.employeesRequired}</Td>
              <Td label="Below level" className="tabular-nums">{s.employeesBelow}</Td>
              <Td label="Not assessed" className="tabular-nums">{s.employeesUnassessed}</Td>
              <Td label="Assessed" className="tabular-nums">{percent(s.coverage)}</Td>
            </tr>
          ))}
        </Table>
      </Card>

      <Card title="People with the largest gaps" description={`Up to ${PEOPLE_SHOWN}, highest score first.`} bodyClassName="p-0">
        <Table caption="People with the largest skill gaps" head={<><Th>Employee</Th><Th>Job role</Th><Th>Gap score</Th><Th>Assessed</Th><Th>Skills below</Th></>}>
          {data.employees.slice(0, PEOPLE_SHOWN).map((person) => (
            <tr key={person.employeeId}>
              <Td label="Employee">
                <Link className="font-medium text-primary hover:underline" to={`/employees/${encodeURIComponent(person.employeeId)}`}>{person.name}</Link>
                <span className="block text-xs text-muted">{person.department ?? 'No department'}</span>
              </Td>
              <Td label="Job role">{person.jobRole ?? '—'}</Td>
              <Td label="Gap score" className="tabular-nums">{percent(person.score)}</Td>
              <Td label="Assessed" className="tabular-nums">{percent(person.coverage)}</Td>
              <Td label="Skills below" className="tabular-nums">{person.skillsBelow}</Td>
            </tr>
          ))}
        </Table>
      </Card>
    </div>
  )
}
