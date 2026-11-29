import { Plus } from 'lucide-react'
import { useAuth } from '../context/auth-context.js'
import Button from '../components/ui/Button.jsx'
import { PageHeader } from '../components/ui/display.jsx'
import RecordList from '../features/records/RecordList.jsx'

export default function RecordsPage() {
  const { isAdmin } = useAuth()
  const add = <Button to="/records/new" icon={Plus}>New record</Button>
  return (
    <>
      <PageHeader
        title="Training records"
        description={isAdmin ? 'All employees’ training and certificates.' : 'Your training and certificates.'}
        actions={add}
      />
      <RecordList showEmployee={isAdmin} emptyAction={add} />
    </>
  )
}
