import { useId } from 'react'

const CONTROL = 'w-full rounded-md border bg-white px-3 py-2 text-sm text-ink placeholder:text-muted/60 disabled:cursor-not-allowed disabled:bg-canvas'

/**
 * Label, control, hint and error wired together for screen readers.
 * `children` receives the attributes the control needs.
 */
export function Field({ label, error, hint, required, className = '', children }) {
  const fieldId = useId()
  const describedBy = error ? `${fieldId}-error` : hint ? `${fieldId}-hint` : undefined
  return (
    <div className={`flex flex-col gap-1.5 ${className}`}>
      <label htmlFor={fieldId} className="text-sm font-semibold text-ink">
        {label}
        {required && <span aria-hidden className="text-rose-700"> *</span>}
      </label>
      {children({
        id: fieldId,
        required,
        'aria-invalid': error ? true : undefined,
        'aria-describedby': describedBy,
        className: `${CONTROL} ${error ? 'border-rose-500' : 'border-line'}`,
      })}
      {error
        ? <p id={`${fieldId}-error`} className="text-xs font-medium text-rose-700">{error}</p>
        : hint && <p id={`${fieldId}-hint`} className="text-xs text-muted">{hint}</p>}
    </div>
  )
}

export function TextField({ label, error, hint, required, className, ...input }) {
  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      {(attributes) => <input type="text" {...attributes} {...input} />}
    </Field>
  )
}

export function TextArea({ label, error, hint, required, className, rows = 3, ...input }) {
  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      {(attributes) => <textarea rows={rows} {...attributes} {...input} />}
    </Field>
  )
}

/** options: [{ value, label }] */
export function SelectField({ label, error, hint, required, className, options, placeholder, ...input }) {
  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      {(attributes) => (
        <select {...attributes} {...input}>
          {placeholder !== undefined && <option value="">{placeholder}</option>}
          {options.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
        </select>
      )}
    </Field>
  )
}

export function FormError({ message }) {
  if (!message) return null
  return <p role="alert" className="rounded-md border border-rose-300 bg-rose-50 px-3 py-2 text-sm font-medium text-rose-900">{message}</p>
}
