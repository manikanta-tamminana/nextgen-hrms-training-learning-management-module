import { useState } from 'react'
import { Pencil, Plus, Search, Target, Trash2 } from 'lucide-react'
import { useAuth } from '../../context/auth-context.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx'
import { Badge, Card } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { Pagination, Table, Td, Th } from '../../components/ui/table.jsx'
import CatalogItemModal from './CatalogItemModal.jsx'

const PAGE_SIZE = 10

/** Reference lists are short, so searching and paging happen in the browser. */
export default function CatalogSection({ section }) {
  const { isAdmin } = useAuth()
  const toast = useToast()
  const items = useAsync(section.api.list, section.id)
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState(null) // an item, or 'new'
  const [deleting, setDeleting] = useState(null)
  const [extra, setExtra] = useState(null)
  const Extra = section.extraAction

  const remove = async () => {
    await section.api.remove(deleting.id)
    toast.success(`Deleted ${section.singular}`)
    items.reload()
  }

  return (
    <Card bodyClassName="p-0">
      <div className="flex flex-wrap gap-2 border-b border-line p-4">
        <div className="relative min-w-[14rem] grow">
          <Search aria-hidden className="pointer-events-none absolute left-3 top-2.5 size-4 text-muted" />
          <input
            type="search" aria-label={`Search ${section.title.toLowerCase()}`} placeholder={`Search ${section.title.toLowerCase()}`}
            value={search} onChange={(e) => { setSearch(e.target.value); setPage(0) }}
            className="w-full rounded-md border border-line py-2 pl-9 pr-3 text-sm"
          />
        </div>
        {isAdmin && <Button icon={Plus} onClick={() => setEditing('new')}>Add {section.singular}</Button>}
      </div>

      <AsyncContent state={items}>
        {(all) => {
          const needle = search.trim().toLowerCase()
          const matches = all.filter((item) => section.columns.some((c) => String(item[c.key] ?? '').toLowerCase().includes(needle)))
          const totalPages = Math.max(1, Math.ceil(matches.length / PAGE_SIZE))
          const current = Math.min(page, totalPages - 1)
          if (matches.length === 0) {
            return <EmptyState title={needle ? 'Nothing matches your search' : `No ${section.title.toLowerCase()} yet`} />
          }
          return (
            <>
              <Table
                caption={section.title}
                head={(
                  <>
                    {section.columns.map((c) => <Th key={c.key}>{c.label}</Th>)}
                    {section.hasActive && <Th>State</Th>}
                    {isAdmin && <Th><span className="sr-only">Actions</span></Th>}
                  </>
                )}
              >
                {matches.slice(current * PAGE_SIZE, (current + 1) * PAGE_SIZE).map((item) => (
                  <tr key={item.id} className="hover:bg-canvas/60">
                    {section.columns.map((c, i) => <Td key={c.key} className={i === 0 ? 'font-semibold' : 'text-muted'}>{item[c.key] || '—'}</Td>)}
                    {section.hasActive && <Td><Badge tone={item.active ? 'success' : 'neutral'}>{item.active ? 'Active' : 'Inactive'}</Badge></Td>}
                    {isAdmin && (
                      <Td>
                        <div className="flex justify-end gap-1.5">
                          {Extra && (
                            <Button variant="secondary" size="sm" icon={Target} onClick={() => setExtra(item)} aria-label={Extra.describe(item.name)}>{Extra.label}</Button>
                          )}
                          <Button variant="secondary" size="sm" icon={Pencil} onClick={() => setEditing(item)} aria-label={`Edit ${item.name}`}>Edit</Button>
                          <Button variant="secondary" size="sm" icon={Trash2} onClick={() => setDeleting(item)} aria-label={`Delete ${item.name}`}>Delete</Button>
                        </div>
                      </Td>
                    )}
                  </tr>
                ))}
              </Table>
              <Pagination page={current} totalPages={totalPages} totalElements={matches.length} onChange={setPage} />
            </>
          )
        }}
      </AsyncContent>

      {extra && <Extra.Dialog item={extra} onClose={() => setExtra(null)} />}
      {editing && (
        <CatalogItemModal section={section} item={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={items.reload} />
      )}
      {deleting && (
        <ConfirmDialog title={`Delete ${section.singular}?`} message={`"${deleting.name}" will be removed. Items already in use cannot be deleted.`} confirmLabel="Delete" onConfirm={remove} onClose={() => setDeleting(null)} />
      )}
    </Card>
  )
}
