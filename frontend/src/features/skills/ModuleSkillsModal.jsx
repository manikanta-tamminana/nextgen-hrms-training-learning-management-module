import { useRef, useState } from 'react'
import { Plus, Trash2 } from 'lucide-react'
import { catalogApi, skillsApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { AsyncContent } from '../../components/ui/feedback.jsx'
import { FormError, SelectField } from '../../components/ui/form.jsx'
import { SKILL_LEVELS } from '../../utils/constants.js'

function Editor({ module, skills, current, onClose }) {
  const toast = useToast()
  const nextKey = useRef(current.length)
  const [rows, setRows] = useState(() => current.map((link, index) => ({ key: index, skillId: String(link.skillId), level: String(link.level) })))
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const taught = new Set(current.map((link) => link.skillId))

  const change = (key, field, value) => setRows(rows.map((row) => (row.key === key ? { ...row, [field]: value } : row)))
  const add = () => {
    setRows([...rows, { key: nextKey.current, skillId: '', level: '3' }])
    nextKey.current += 1
  }

  const submit = async (event) => {
    event.preventDefault()
    if (rows.some((row) => !row.skillId)) {
      setError('Choose a skill in every row, or remove the row')
      return
    }
    if (new Set(rows.map((row) => row.skillId)).size !== rows.length) {
      setError('Each skill can be listed only once')
      return
    }
    setBusy(true)
    try {
      await skillsApi.setModuleSkills(module.id, rows.map((row) => ({ skillId: Number(row.skillId), level: Number(row.level) })))
      toast.success('Module skills saved')
      onClose()
    } catch (failure) {
      setError(failure.message)
      setBusy(false)
    }
  }

  const options = skills.filter((s) => s.active || taught.has(s.id)).map((s) => ({ value: s.id, label: s.name }))

  return (
    <form onSubmit={submit} noValidate className="space-y-4">
      <FormError message={error} />
      <p className="text-sm text-muted">An approved, unexpired certificate for this module gives these levels.</p>
      {rows.length === 0 && <p className="rounded-xl bg-raised p-3 text-sm text-muted">This module teaches no skills yet.</p>}
      {rows.map((row, index) => (
        <div key={row.key} className="animate-rise flex flex-wrap items-end gap-2 sm:flex-nowrap">
          <SelectField className="min-w-0 grow basis-full sm:basis-0" label={`Skill ${index + 1}`} value={row.skillId} onChange={(e) => change(row.key, 'skillId', e.target.value)} placeholder="Select skill" options={options} />
          <SelectField className="w-40" label={`Level ${index + 1}`} value={row.level} onChange={(e) => change(row.key, 'level', e.target.value)} options={SKILL_LEVELS} />
          <Button variant="secondary" size="sm" icon={Trash2} aria-label={`Remove skill ${index + 1}`} className="mb-1" onClick={() => setRows(rows.filter((r) => r.key !== row.key))} />
        </div>
      ))}
      <Button variant="ghost" size="sm" icon={Plus} onClick={add} disabled={options.length === 0}>Add a skill</Button>
      {options.length === 0 && <p className="text-xs text-muted">Create skills in the catalog first.</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>Cancel</Button>
        <Button type="submit" loading={busy}>Save skills</Button>
      </div>
    </form>
  )
}

export default function ModuleSkillsModal({ item, onClose }) {
  const state = useAsync(async (signal) => {
    const [skills, current] = await Promise.all([catalogApi.skills.list(signal), skillsApi.moduleSkills(item.id, signal)])
    return { skills, current }
  }, item.id)

  return (
    <Modal title={`Skills taught by ${item.name}`} onClose={onClose}>
      <AsyncContent state={state} skeletonRows={3}>
        {(data) => <Editor module={item} skills={data.skills} current={data.current} onClose={onClose} />}
      </AsyncContent>
    </Modal>
  )
}
