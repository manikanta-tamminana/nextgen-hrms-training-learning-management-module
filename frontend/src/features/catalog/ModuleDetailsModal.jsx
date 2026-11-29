import { useState } from 'react'
import { catalogApi, prerequisitesApi, skillsApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { Badge } from '../../components/ui/display.jsx'
import { AsyncContent } from '../../components/ui/feedback.jsx'
import { FormError } from '../../components/ui/form.jsx'
import { SKILL_LEVELS } from '../../utils/constants.js'

/** The server allows at most this many courses before one module. */
const MOST = 10

function PrerequisiteEditor({ module, current, modules, onSaved, onCancel }) {
  const toast = useToast()
  const [chosen, setChosen] = useState(() => new Set(current.map((p) => p.moduleId)))
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const options = modules.filter((m) => m.id !== module.id && (m.active || chosen.has(m.id)))

  const toggle = (id) => {
    const next = new Set(chosen)
    if (next.has(id)) next.delete(id)
    else next.add(id)
    setChosen(next)
  }

  const submit = async (event) => {
    event.preventDefault()
    if (chosen.size > MOST) {
      setError(`Choose at most ${MOST} courses`)
      return
    }
    setBusy(true)
    setError(null)
    try {
      const saved = await prerequisitesApi.save(module.id, [...chosen])
      toast.success('Advised courses saved')
      onSaved(saved)
    } catch (failure) {
      setError(failure.message)
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-3">
      <FormError message={error} />
      {options.length === 0 ? <p className="text-sm text-muted">There are no other active modules.</p> : (
        <fieldset className="max-h-56 space-y-1 overflow-y-auto rounded-xl border border-line p-3">
          <legend className="sr-only">Courses advised before {module.name}</legend>
          {options.map((m) => (
            <label key={m.id} className="flex items-center gap-3 rounded-lg px-2 py-2 text-sm hover:bg-raised">
              <input type="checkbox" className="size-4 accent-primary" checked={chosen.has(m.id)} onChange={() => toggle(m.id)} />
              {m.name}
            </label>
          ))}
        </fieldset>
      )}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" size="sm" onClick={onCancel}>Cancel</Button>
        <Button type="submit" size="sm" loading={busy}>Save advised courses</Button>
      </div>
    </form>
  )
}

/** What a module is, what it teaches, and which courses are advised first. */
export default function ModuleDetailsModal({ item, onClose }) {
  const { isAdmin } = useAuth()
  const [editing, setEditing] = useState(false)
  const state = useAsync(async (signal) => {
    const [prerequisites, skills, modules] = await Promise.all([
      prerequisitesApi.list(item.id, signal),
      skillsApi.moduleSkills(item.id, signal),
      isAdmin ? catalogApi.modules.list(signal) : Promise.resolve([]),
    ])
    return { prerequisites, skills, modules }
  }, item.id)

  return (
    <Modal title={item.name} onClose={onClose}>
      <div className="flex flex-wrap gap-2">
        <Badge tone="info">{item.type}</Badge>
        <Badge tone={item.active ? 'success' : 'neutral'}>{item.active ? 'Active' : 'Inactive'}</Badge>
      </div>
      <p className="mt-4 whitespace-pre-wrap text-sm text-muted">{item.description || 'No description has been written.'}</p>
      <AsyncContent state={state} skeletonRows={3}>
        {(data) => (
          <>
            <h3 className="mt-6 text-sm font-semibold">Advised before this course</h3>
            <p className="mt-1 text-xs text-muted">Advice only: nothing is blocked.</p>
            <div className="mt-3">
              {editing ? (
                <PrerequisiteEditor
                  module={item} current={data.prerequisites} modules={data.modules} onCancel={() => setEditing(false)}
                  onSaved={(prerequisites) => {
                    state.setData({ ...data, prerequisites })
                    setEditing(false)
                  }}
                />
              ) : (
                <>
                  {data.prerequisites.length === 0 ? <p className="text-sm">No courses are advised first.</p> : (
                    <ul className="space-y-2">
                      {data.prerequisites.map((p) => (
                        <li key={p.moduleId} className="flex items-center justify-between gap-3 rounded-xl bg-raised px-3 py-2.5 text-sm">
                          {p.module}
                          {!p.active && <Badge>No longer offered</Badge>}
                        </li>
                      ))}
                    </ul>
                  )}
                  {isAdmin && <Button variant="secondary" size="sm" className="mt-3" onClick={() => setEditing(true)}>Change advised courses</Button>}
                </>
              )}
            </div>
            <h3 className="mt-6 text-sm font-semibold">Skills taught</h3>
            {data.skills.length === 0 ? <p className="mt-2 text-sm text-muted">This module teaches no listed skills.</p> : (
              <ul className="mt-2 flex flex-wrap gap-2">
                {data.skills.map((skill) => (
                  <li key={skill.skillId} className="rounded-full border border-edge px-3 py-1.5 text-xs">
                    {skill.skill} · {SKILL_LEVELS[skill.level - 1]?.label ?? skill.level}
                  </li>
                ))}
              </ul>
            )}
          </>
        )}
      </AsyncContent>
    </Modal>
  )
}
