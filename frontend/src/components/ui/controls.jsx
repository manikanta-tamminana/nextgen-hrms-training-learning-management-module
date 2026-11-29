import { Search } from 'lucide-react'

/** Filters above a list. Labelled for screen readers; the value is visible. */
const CONTROL = 'min-h-11 rounded-xl border border-control bg-canvas px-3.5 text-sm text-ink transition-colors placeholder:text-muted hover:border-accent focus:border-accent focus:outline-none focus:ring-4 focus:ring-accent/25 disabled:cursor-not-allowed disabled:opacity-60'

export function SearchInput({ label, value, onChange, className = '', ...input }) {
  return (
    <div className={`relative min-w-0 grow basis-56 ${className}`}>
      <Search aria-hidden className="pointer-events-none absolute left-3.5 top-1/2 size-4 -translate-y-1/2 text-muted" />
      <input type="search" aria-label={label} value={value} onChange={onChange} className={`${CONTROL} w-full pl-10`} {...input} />
    </div>
  )
}

export function FilterSelect({ label, className = '', children, ...select }) {
  return (
    <select aria-label={label} className={`${CONTROL} w-full sm:w-auto sm:max-w-[16rem] ${className}`} {...select}>
      {children}
    </select>
  )
}

/**
 * A row of pills where one is chosen.
 *
 * @param options [{ value, label, count }]
 */
export function Tabs({ label, options, value, onChange, className = '' }) {
  return (
    <div role="group" aria-label={label} className={`flex flex-wrap gap-2 ${className}`}>
      {options.map((option) => (
        <button
          key={option.value} type="button" aria-pressed={option.value === value} onClick={() => onChange(option.value)}
          className={`inline-flex min-h-10 items-center gap-2 rounded-full border px-4 text-sm transition-colors ${
            option.value === value ? 'border-primary bg-primary font-semibold text-on-primary' : 'border-edge text-ink hover:border-accent hover:bg-raised'
          }`}
        >
          {option.label}
          {option.count !== undefined && <span className="text-xs opacity-75">{option.count}</span>}
        </button>
      ))}
    </div>
  )
}
