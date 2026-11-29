/**
 * Horizontal bars for comparing categories. One series, so one colour; every bar
 * is labelled with its value, so nothing depends on colour or hovering.
 */
export default function BarList({ items, emptyMessage = 'No data yet.', colorOf }) {
  const largest = Math.max(1, ...items.map((item) => item.total))
  const sum = items.reduce((total, item) => total + item.total, 0)
  if (sum === 0) return <p className="py-6 text-center text-sm text-muted">{emptyMessage}</p>

  return (
    <ul className="space-y-3">
      {items.map((item) => (
        <li key={item.name} title={`${item.name}: ${item.total} (${Math.round((item.total / sum) * 100)}%)`} className="group">
          <div className="mb-1 flex items-baseline justify-between gap-3 text-sm">
            <span className="flex min-w-0 items-center gap-2 truncate text-ink">
              {item.icon && <item.icon aria-hidden className="size-3.5 shrink-0 text-muted" />}
              {item.name}
            </span>
            <span className="font-semibold tabular-nums text-ink">{item.total}</span>
          </div>
          <div aria-hidden className="h-2 rounded-r bg-canvas">
            <div
              className="h-2 rounded-r transition-opacity group-hover:opacity-80"
              style={{ width: `${(item.total / largest) * 100}%`, background: colorOf?.(item) ?? 'var(--color-series)' }}
            />
          </div>
        </li>
      ))}
    </ul>
  )
}
