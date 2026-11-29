import { useId, useState } from 'react'
import { Eye, EyeOff } from 'lucide-react'

const CONTROL = 'w-full min-h-11 rounded-xl border bg-canvas px-3.5 py-2.5 text-sm text-ink transition-all duration-200 placeholder:text-muted hover:border-accent focus:border-accent focus:outline-none focus:ring-4 focus:ring-accent/25 disabled:cursor-not-allowed disabled:bg-raised disabled:text-muted'

/**
 * Label, control, hint and error wired together for screen readers.
 * `children` receives the attributes the control needs.
 */
export function Field({ label, error, hint, required, className = '', children }) {
  const fieldId = useId()
  const describedBy = error ? `${fieldId}-error` : hint ? `${fieldId}-hint` : undefined
  return (
    <div className={`flex flex-col gap-2 ${className}`}>
      <label htmlFor={fieldId} className="text-sm font-medium text-ink">
        {label}
        {required && <span aria-hidden className="text-danger"> *</span>}
      </label>
      {children({
        id: fieldId,
        required,
        'aria-invalid': error ? true : undefined,
        'aria-describedby': describedBy,
        className: `${CONTROL} ${error ? 'border-danger' : 'border-control'}`,
      })}
      {error
        ? <p id={`${fieldId}-error`} className="text-xs font-medium text-danger">{error}</p>
        : hint && <p id={`${fieldId}-hint`} className="text-xs text-muted">{hint}</p>}
    </div>
  )
}

/** A text input with an optional leading icon. Passwords get a reveal button and a Caps Lock hint. */
export function TextField({ label, error, hint, required, className, icon: Icon, type = 'text', ...input }) {
  const secret = type === 'password'
  const [revealed, setRevealed] = useState(false)
  const [capsLock, setCapsLock] = useState(false)
  const watchCapsLock = (event) => setCapsLock(Boolean(event.getModifierState?.('CapsLock')))

  return (
    <Field label={label} error={error} hint={hint} required={required} className={className}>
      {(attributes) => (
        <>
          <div className="group relative">
            <input
              type={secret && revealed ? 'text' : type}
              {...attributes}
              {...input}
              {...(secret ? { onKeyDown: watchCapsLock, onKeyUp: watchCapsLock } : {})}
              className={`${attributes.className} ${Icon ? 'pl-10' : ''} ${secret ? 'pr-12' : ''}`}
            />
            {Icon && <Icon aria-hidden className="pointer-events-none absolute left-3.5 top-1/2 size-4 -translate-y-1/2 text-muted transition-colors group-focus-within:text-primary" />}
            {secret && (
              <button
                type="button" onClick={() => setRevealed((value) => !value)}
                aria-label={revealed ? 'Hide characters' : 'Show characters'} aria-pressed={revealed}
                className="absolute right-1.5 top-1/2 -translate-y-1/2 rounded-lg p-2 text-muted transition-colors hover:bg-raised hover:text-primary"
              >
                {revealed ? <Eye aria-hidden className="size-4" /> : <EyeOff aria-hidden className="size-4" />}
              </button>
            )}
          </div>
          {secret && capsLock && <p role="status" className="animate-slide-down text-xs font-semibold text-warning">Caps Lock is on</p>}
        </>
      )}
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
  return <p role="alert" className="animate-shake rounded-xl border border-danger/40 bg-danger/10 px-3.5 py-2.5 text-sm font-medium text-danger">{message}</p>
}
