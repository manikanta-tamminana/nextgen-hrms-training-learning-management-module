import { useAuth } from '../context/auth-context.js'
import { PageHeader } from '../components/ui/display.jsx'
import TrainingPlan from '../features/assignments/TrainingPlan.jsx'

export default function MyTrainingPage() {
  const { user } = useAuth()
  return (
    <>
      <PageHeader title="My training" description="What you need to complete, and by when." />
      <TrainingPlan employeeId={user.employeeId} />
    </>
  )
}
