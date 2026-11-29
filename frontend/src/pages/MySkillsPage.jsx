import { useAuth } from '../context/auth-context.js'
import { PageHeader } from '../components/ui/display.jsx'
import SkillGapSummary from '../features/skills/SkillGapSummary.jsx'
import SkillProfile from '../features/skills/SkillProfile.jsx'

export default function MySkillsPage() {
  const { user } = useAuth()
  return (
    <>
      <PageHeader title="My skills" description="What your job needs, what you can show, and where it comes from." />
      <div className="space-y-5">
        <SkillGapSummary employeeId={user.employeeId} />
        <SkillProfile employeeId={user.employeeId} />
      </div>
    </>
  )
}
