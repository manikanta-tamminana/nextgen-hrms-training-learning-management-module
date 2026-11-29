import { useParams } from 'react-router-dom'
import { ArrowLeft, Plus } from 'lucide-react'
import { catalogApi, employeesApi } from '../api/index.js'
import { useAsync } from '../hooks/useAsync.js'
import Button from '../components/ui/Button.jsx'
import { Badge, Card, PageHeader } from '../components/ui/display.jsx'
import { AsyncContent } from '../components/ui/feedback.jsx'
import EmployeeActions from '../features/employees/EmployeeActions.jsx'
import RecordList from '../features/records/RecordList.jsx'
import SkillProfile from '../features/skills/SkillProfile.jsx'
import SkillGapSummary from '../features/skills/SkillGapSummary.jsx'
import TrainingPlan from '../features/assignments/TrainingPlan.jsx'
import { ACCOUNT_STATUS, ROLE_LABEL } from '../utils/constants.js'
import { formatDate } from '../utils/format.js'

export default function EmployeeDetailPage() {
  const { employeeId } = useParams()
  const state = useAsync(async (signal) => {
    const [employee, departments] = await Promise.all([
      employeesApi.get(employeeId, signal),
      catalogApi.departments.list(signal),
    ])
    return { employee, departments }
  }, employeeId)

  return (
    <>
      <PageHeader title="Employee profile" actions={<Button to="/employees" variant="secondary" icon={ArrowLeft}>All employees</Button>} />
      <AsyncContent state={state}>
        {({ employee, departments }) => (
          <div className="space-y-6">
            <Card
              title={employee.name}
              description={employee.employeeId}
              actions={<EmployeeActions employee={employee} departments={departments} onChanged={state.reload} />}
            >
              <dl className="grid grid-cols-2 gap-4 text-sm lg:grid-cols-5">
                <div><dt className="mb-1 text-xs text-muted">Department</dt><dd>{employee.department ?? '—'}</dd></div>
                <div><dt className="mb-1 text-xs text-muted">Job role</dt><dd>{employee.jobRole ?? '—'}</dd></div>
                <div><dt className="mb-1 text-xs text-muted">Access</dt><dd>{ROLE_LABEL[employee.role]}</dd></div>
                <div><dt className="mb-1 text-xs text-muted">Account</dt><dd><Badge tone={ACCOUNT_STATUS[employee.accountStatus].tone}>{ACCOUNT_STATUS[employee.accountStatus].label}</Badge></dd></div>
                <div><dt className="mb-1 text-xs text-muted">Added</dt><dd>{formatDate(employee.createdAt)}</dd></div>
              </dl>
            </Card>
            <SkillGapSummary key={`gaps-${employee.departmentId}-${employee.jobRoleId}`} employeeId={employee.employeeId} />
            <SkillProfile key={`${employee.departmentId}-${employee.jobRoleId}`} employeeId={employee.employeeId} />
            <TrainingPlan key={`plan-${employee.departmentId}-${employee.jobRoleId}-${employee.accountStatus}`} employeeId={employee.employeeId} />
            {['ACTIVE', 'NO_ACCOUNT'].includes(employee.accountStatus) && (
              <div className="flex justify-end">
                <Button to={`/records/new?employeeId=${encodeURIComponent(employee.employeeId)}`} icon={Plus}>Add training record</Button>
              </div>
            )}
            <RecordList fixed={{ employeeId: employee.employeeId }} showEmployee={false} emptyTitle="This employee has no training records" />
          </div>
        )}
      </AsyncContent>
    </>
  )
}
