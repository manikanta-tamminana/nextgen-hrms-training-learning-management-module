import { delay } from '../../utils/motion.js'

/**
 * Horizontal bars for comparing categories. One series, so one colour; every bar
 * is labelled with its value, so nothing depends on colour or hovering.
 *
 * @param items [{ name, total }]
 * @param maximum the value of a full bar; the largest item when omitted
 * @param format how a value is written
 */
export default function BarList({ items, maximum, format = String, emptyMessage = 'No data yet.' }) {
  const largest = maximum ?? Math.max(1, ...items.map((item) => item.total))
  if (items.length === 0 || (maximum === undefined && items.every((item) => item.total === 0))) {
    return <p className="py-6 text-center text-sm text-muted">{emptyMessage}</p>
  }

  return (
    <ul className="space-y-4">
      {items.map((item, index) => (
        <li key={item.name}>
          <div className="mb-2 flex items-baseline justify-between gap-3 text-sm">
            <span className="min-w-0 truncate text-ink" title={item.name}>{item.name}</span>
            <span className="font-medium tabular-nums text-ink">{format(item.total)}</span>
          </div>
          <div aria-hidden className="h-2.5 rounded-full bg-raised">
            <div
              className="animate-grow-x h-2.5 rounded-full bg-series"
              style={{ width: `${Math.min(100, (item.total / largest) * 100)}%`, ...delay(150 + index * 60) }}
            />
          </div>
        </li>
      ))}
    </ul>
  )
}
