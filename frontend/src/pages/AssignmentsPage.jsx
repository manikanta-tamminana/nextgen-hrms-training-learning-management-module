import { useSearchParams } from 'react-router-dom'
import { PageHeader } from '../components/ui/display.jsx'
import Compliance from '../features/assignments/Compliance.jsx'
import Rules from '../features/assignments/Rules.jsx'

const TABS = [{ id: 'compliance', label: 'Compliance' }, { id: 'rules', label: 'Mandatory rules' }]

export default function AssignmentsPage() {
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') === 'rules' ? 'rules' : 'compliance'
  return (
    <>
      <PageHeader title="Assignments" description="Required training and how far it has got. Assign individuals from their employee profile." />
      <div role="group" aria-label="Section" className="mb-4 flex flex-wrap gap-1">
        {TABS.map((item) => (
          <button
            key={item.id} type="button" aria-pressed={item.id === tab}
            onClick={() => setParams({ tab: item.id }, { replace: true })}
            className={`rounded-lg px-3.5 py-2 text-sm font-semibold transition-all ${item.id === tab ? 'bg-gradient-to-r from-brand-700 to-brand-600 text-white shadow-md' : 'bg-white text-muted hover:text-ink'}`}
          >
            {item.label}
          </button>
        ))}
      </div>
      {tab === 'rules' ? <Rules /> : <Compliance />}
    </>
  )
}
