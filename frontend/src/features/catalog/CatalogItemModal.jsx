import { useState } from 'react'
import { catalogApi } from '../../api/index.js'
import { useToast } from '../../context/toast-context.js'
import { useAsync } from '../../hooks/useAsync.js'
import Button from '../../components/ui/Button.jsx'
import Modal from '../../components/ui/Modal.jsx'
import { FormError, SelectField, TextArea, TextField } from '../../components/ui/form.jsx'

function TypeSelect({ field, value, error, onChange }) {
  const types = useAsync(catalogApi.trainingTypes.list)
  const options = (types.data ?? [])
    .filter((type) => type.active || type.id === Number(value))
    .map((type) => ({ value: type.id, label: type.name }))
  return (
    <SelectField label={field.label} name={field.name} value={value} onChange={onChange} error={error ?? types.error?.message} placeholder={types.loading ? 'Loading…' : 'Select type'} options={options} required />
  )
}

export default function CatalogItemModal({ section, item, onClose, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState(() => {
    const initial = Object.fromEntries(section.fields.map((f) => [f.name, item?.[f.name] ?? '']))
    if (section.hasActive) initial.active = item?.active ?? true
    return initial
  })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [busy, setBusy] = useState(false)
  const change = (event) => {
    const { name, type, checked, value } = event.target
    setValues({ ...values, [name]: type === 'checkbox' ? checked : value })
  }

  const submit = async (event) => {
    event.preventDefault()
    const found = {}
    section.fields.forEach((f) => {
      if (f.required && !String(values[f.name]).trim()) found[f.name] = `${f.label} is required`
    })
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return
    setBusy(true)
    try {
      if (item) await section.api.update(item.id, values)
      else await section.api.create(values)
      toast.success(`Saved ${section.singular}`)
      onSaved()
      onClose()
    } catch (failure) {
      setErrors(failure.fieldErrors ?? {})
      setFormError(failure.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={`${item ? 'Edit' : 'Add'} ${section.singular}`} onClose={onClose}>
      <form onSubmit={submit} noValidate className="space-y-4">
        <FormError message={formError} />
        {section.fields.map((field) => {
          const props = { name: field.name, value: values[field.name], onChange: change, error: errors[field.name] }
          if (field.type === 'type') return <TypeSelect key={field.name} field={field} {...props} />
          const Control = field.type === 'textarea' ? TextArea : TextField
          return (
            <Control key={field.name} label={field.label} required={field.required} maxLength={field.maxLength} {...props} {...(field.type === 'email' ? { type: 'email' } : {})} />
          )
        })}
        {section.hasActive && (
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" name="active" checked={values.active} onChange={change} className="size-4" />
            Active (available for new records)
          </label>
        )}
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={busy}>Save</Button>
        </div>
      </form>
    </Modal>
  )
}
