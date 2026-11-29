import { delay } from '../../utils/motion.js'

/**
 * Horizontal bars for comparing categories. One series, so one colour; every bar
 * is labelled with its value, so nothing depends on colour or hovering.
 */
export default function BarList({ items, emptyMessage = 'No data yet.' }) {
  const largest = Math.max(1, ...items.map((item) => item.total))
  const sum = items.reduce((total, item) => total + item.total, 0)
  if (sum === 0) return <p className="py-6 text-center text-sm text-muted">{emptyMessage}</p>

  return (
    <ul className="group/list space-y-1">
      {items.map((item, index) => {
        const share = Math.round((item.total / sum) * 100)
        return (
          <li key={item.name} title={`${item.name}: ${item.total} (${share}%)`} className="group -mx-2 rounded-lg px-2 py-1.5 transition-all duration-200 hover:bg-brand-50 group-hover/list:opacity-60 hover:!opacity-100">
            <div className="mb-1.5 flex items-baseline justify-between gap-3 text-sm">
              <span className="min-w-0 truncate font-medium text-ink">{item.name}</span>
              <span className="flex items-baseline gap-2">
                <span className="text-xs text-muted opacity-0 transition-opacity group-hover:opacity-100">{share}%</span>
                <span className="font-bold tabular-nums text-ink">{item.total}</span>
              </span>
            </div>
            <div aria-hidden className="h-2 rounded-r bg-canvas">
              <div
                className="animate-grow-x h-2 rounded-r bg-series"
                style={{ width: `${(item.total / largest) * 100}%`, ...delay(150 + index * 70) }}
              />
            </div>
          </li>
        )
      })}
    </ul>
  )
}
