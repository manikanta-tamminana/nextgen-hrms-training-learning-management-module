import { useSearchParams } from 'react-router-dom'
import { PageHeader } from '../components/ui/display.jsx'
import { Tabs } from '../components/ui/controls.jsx'
import Compliance from '../features/assignments/Compliance.jsx'
import Rules from '../features/assignments/Rules.jsx'

const TABS = [{ value: 'compliance', label: 'Compliance' }, { value: 'rules', label: 'Mandatory rules' }]

export default function AssignmentsPage() {
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') === 'rules' ? 'rules' : 'compliance'
  return (
    <>
      <PageHeader title="Assignments" description="Required training and how far it has got. Assign individuals from their employee profile." />
      <Tabs label="Section" className="mb-4" options={TABS} value={tab} onChange={(value) => setParams({ tab: value }, { replace: true })} />
      {tab === 'rules' ? <Rules /> : <Compliance />}
    </>
  )
}
