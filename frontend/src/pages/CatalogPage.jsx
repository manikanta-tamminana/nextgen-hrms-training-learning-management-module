import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../context/auth-context.js'
import { PageHeader } from '../components/ui/display.jsx'
import CatalogSection from '../features/catalog/CatalogSection.jsx'
import { SECTIONS } from '../features/catalog/sections.js'

export default function CatalogPage() {
  const { isAdmin } = useAuth()
  const [params, setParams] = useSearchParams()
  const section = SECTIONS.find((s) => s.id === params.get('tab')) ?? SECTIONS[0]

  return (
    <>
      <PageHeader title="Training catalog" description={isAdmin ? 'Manage what employees can choose from.' : 'Modules, skills, job roles and other reference lists.'} />
      <div role="group" aria-label="Catalog section" className="mb-4 flex flex-wrap gap-1">
        {SECTIONS.map((s) => (
          <button
            key={s.id} type="button" aria-pressed={s.id === section.id}
            onClick={() => setParams({ tab: s.id }, { replace: true })}
            className={`rounded-lg px-3.5 py-2 text-sm font-semibold transition-all duration-200 hover:-translate-y-0.5 ${s.id === section.id ? 'bg-gradient-to-r from-brand-700 to-brand-600 text-white shadow-md' : 'bg-white text-muted hover:text-ink'}`}
          >
            {s.title}
          </button>
        ))}
      </div>
      <CatalogSection key={section.id} section={section} />
    </>
  )
}
