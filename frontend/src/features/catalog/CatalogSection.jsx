import { useState } from 'react'
import { Info, Pencil, Plus, Target, Trash2 } from 'lucide-react'
import { useAuth } from '../../context/auth-context.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx'
import { Badge, Card } from '../../components/ui/display.jsx'
import { AsyncContent, EmptyState } from '../../components/ui/feedback.jsx'
import { SearchInput } from '../../components/ui/controls.jsx'
import { Pagination, Table, Td, Th } from '../../components/ui/table.jsx'
import { delay } from '../../utils/motion.js'
import CatalogItemModal from './CatalogItemModal.jsx'

const PAGE_SIZE = 10
const CARDS_PER_PAGE = 9

function Active({ item }) {
  return <Badge tone={item.active ? 'success' : 'neutral'}>{item.active ? 'Active' : 'Inactive'}</Badge>
}

/** Buttons for one entry: details for everyone, changes for reporting officers. */
function Actions({ section, item, isAdmin, open }) {
  const Extra = section.extraAction
  return (
    <>
      {section.details && (
        <Button variant="secondary" size="sm" icon={Info} onClick={() => open.details(item)} aria-label={`Details of ${item.name}`}>Details</Button>
      )}
      {isAdmin && Extra && (
        <Button variant="secondary" size="sm" icon={Target} onClick={() => open.extra(item)} aria-label={Extra.describe(item.name)}>{Extra.label}</Button>
      )}
      {isAdmin && (
        <>
          <Button variant="secondary" size="sm" icon={Pencil} onClick={() => open.edit(item)} aria-label={`Edit ${item.name}`}>Edit</Button>
          <Button variant="secondary" size="sm" icon={Trash2} onClick={() => open.remove(item)} aria-label={`Delete ${item.name}`}>Delete</Button>
        </>
      )}
    </>
  )
}

function ModuleCards({ items, ...actions }) {
  return (
    <ul className="grid grid-cols-1 gap-4 p-4 md:grid-cols-2 xl:grid-cols-3">
      {items.map((item, index) => (
        <li key={item.id} className="lift animate-rise flex flex-col gap-3 rounded-2xl border border-edge bg-raised/40 p-5" style={delay(index * 45)}>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="rounded-full border border-accent/40 px-3 py-1 text-xs text-primary">{item.type}</span>
            <Active item={item} />
          </div>
          <h2 className="break-words text-lg font-medium">{item.name}</h2>
          <p className="line-clamp-3 text-sm text-muted">{item.description || 'No description has been written.'}</p>
          <div className="mt-auto flex flex-wrap gap-2 pt-2">
            <Actions item={item} {...actions} />
          </div>
        </li>
      ))}
    </ul>
  )
}

function ItemTable({ items, columns, section, isAdmin, open }) {
  const hasActions = isAdmin || section.details
  return (
    <Table
      caption={section.title}
      head={(
        <>
          {columns.map((c) => <Th key={c.key}>{c.label}</Th>)}
          {section.hasActive && <Th>State</Th>}
          {hasActions && <Th><span className="sr-only">Actions</span></Th>}
        </>
      )}
    >
      {items.map((item) => (
        <tr key={item.id}>
          {columns.map((c, i) => (
            <Td key={c.key} label={c.label} className={i === 0 ? 'font-semibold' : 'text-muted'}>{item[c.key] || '—'}</Td>
          ))}
          {section.hasActive && <Td label="State"><Active item={item} /></Td>}
          {hasActions && (
            <Td>
              <div className="flex flex-wrap justify-end gap-1.5">
                <Actions section={section} item={item} isAdmin={isAdmin} open={open} />
              </div>
            </Td>
          )}
        </tr>
      ))}
    </Table>
  )
}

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
  const [viewing, setViewing] = useState(null)
  const Extra = section.extraAction
  const Details = section.details
  const columns = section.columns.filter((c) => !c.adminOnly || isAdmin)
  const open = { details: setViewing, extra: setExtra, edit: setEditing, remove: setDeleting }
  const size = section.cards ? CARDS_PER_PAGE : PAGE_SIZE

  const remove = async () => {
    await section.api.remove(deleting.id)
    toast.success(`Deleted ${section.singular}`)
    items.reload()
  }

  return (
    <Card bodyClassName="p-0">
      <div className="flex flex-wrap gap-2 border-b border-line p-4">
        <SearchInput
          label={`Search ${section.title.toLowerCase()}`} placeholder={`Search ${section.title.toLowerCase()}`}
          value={search} onChange={(e) => { setSearch(e.target.value); setPage(0) }}
        />
        {isAdmin && <Button icon={Plus} onClick={() => setEditing('new')}>Add {section.singular}</Button>}
      </div>

      <AsyncContent state={items}>
        {(all) => {
          const needle = search.trim().toLowerCase()
          const matches = all.filter((item) => columns.some((c) => String(item[c.key] ?? '').toLowerCase().includes(needle)))
          const totalPages = Math.max(1, Math.ceil(matches.length / size))
          const current = Math.min(page, totalPages - 1)
          const shown = matches.slice(current * size, (current + 1) * size)
          if (matches.length === 0) {
            return <EmptyState title={needle ? 'Nothing matches your search' : `No ${section.title.toLowerCase()} yet`} />
          }
          return (
            <>
              {section.cards
                ? <ModuleCards items={shown} section={section} isAdmin={isAdmin} open={open} />
                : <ItemTable items={shown} columns={columns} section={section} isAdmin={isAdmin} open={open} />}
              <Pagination page={current} totalPages={totalPages} totalElements={matches.length} onChange={setPage} />
            </>
          )
        }}
      </AsyncContent>

      {viewing && <Details item={viewing} onClose={() => setViewing(null)} />}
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
