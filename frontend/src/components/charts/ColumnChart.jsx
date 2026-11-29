/** Vertical columns for a short time series, with the value printed above each. */
export default function ColumnChart({ items, label }) {
  const largest = Math.max(1, ...items.map((item) => item.total))
  return (
    <figure>
      <figcaption className="sr-only">{label}</figcaption>
      <ol className="flex h-44 items-stretch gap-2">
        {items.map((item) => (
          <li key={item.name} title={`${item.name}: ${item.total}`} className="group flex min-w-0 flex-1 flex-col items-center gap-1">
            <div className="flex w-full grow flex-col items-center justify-end gap-1 border-b border-line">
              <span className="text-xs font-semibold tabular-nums text-ink">{item.total}</span>
              <div
                aria-hidden
                className="w-full max-w-10 rounded-t bg-series transition-opacity group-hover:opacity-80"
                style={{ height: `${(item.total / largest) * 80}%` }}
              />
            </div>
            <span className="text-xs text-muted">{item.name}</span>
          </li>
        ))}
      </ol>
    </figure>
  )
}
