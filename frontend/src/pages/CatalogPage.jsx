import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../context/auth-context.js'
import { PageHeader } from '../components/ui/display.jsx'
import { Tabs } from '../components/ui/controls.jsx'
import CatalogSection from '../features/catalog/CatalogSection.jsx'
import { SECTIONS } from '../features/catalog/sections.js'

export default function CatalogPage() {
  const { isAdmin } = useAuth()
  const [params, setParams] = useSearchParams()
  const section = SECTIONS.find((s) => s.id === params.get('tab')) ?? SECTIONS[0]

  return (
    <>
      <PageHeader title="Training catalog" description={isAdmin ? 'Manage what employees can choose from.' : 'Modules, skills, job roles and other reference lists.'} />
      <Tabs
        label="Catalog section" className="mb-4" value={section.id}
        options={SECTIONS.map((s) => ({ value: s.id, label: s.title }))}
        onChange={(value) => setParams({ tab: value }, { replace: true })}
      />
      <CatalogSection key={section.id} section={section} />
    </>
  )
}
