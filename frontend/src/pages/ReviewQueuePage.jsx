import { PageHeader } from '../components/ui/display.jsx'
import RecordList from '../features/records/RecordList.jsx'

export default function ReviewQueuePage() {
  return (
    <>
      <PageHeader title="Review queue" description="Certificates waiting for a reporting officer’s decision." />
      <RecordList fixed={{ status: 'UNDER_REVIEW' }} showEmployee emptyTitle="Nothing is waiting for review" />
    </>
  )
}
