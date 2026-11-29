import { useState } from 'react'
import { delay } from '../../utils/motion.js'

/**
 * One value per month. Pointing at, or tabbing to, a month shows its figure; the
 * latest month is shown to begin with.
 *
 * @param items [{ key, short, long, total }]
 * @param variant "pill": thin rounded bars on tracks; "block": wide shaded bars
 * @param unit what is counted, in the singular
 */
export default function MonthlyBars({ items, label, variant = 'pill', unit = 'record' }) {
  const [pointed, setPointed] = useState(null)
  const active = pointed ?? items.length - 1
  const largest = Math.max(1, ...items.map((item) => item.total))
  // A round number at the top of the scale, divisible into equal steps.
  const steps = variant === 'block' ? 3 : 2
  const top = Math.max(steps, Math.ceil(largest / steps) * steps)
  const scale = Array.from({ length: steps + 1 }, (_, i) => (top / steps) * (steps - i))

  return (
    <figure className={`bars bars-${variant}`}>
      <figcaption className="sr-only">{label}</figcaption>
      <div aria-hidden="true" className="bars-scale">
        {scale.map((value) => <span key={value}>{value}</span>)}
      </div>
      <ol className="bars-months" style={{ '--count': items.length }}>
        {items.map((item, index) => {
          const share = item.total / top
          return (
            <li
              key={item.key} tabIndex={0} className="bars-month" data-active={index === active || undefined}
              aria-label={`${item.long}: ${item.total} ${unit}${item.total === 1 ? '' : 's'}`}
              onPointerEnter={() => setPointed(index)} onPointerLeave={() => setPointed(null)}
              onFocus={() => setPointed(index)} onBlur={() => setPointed(null)}
              style={{ '--share': share }}
            >
              <span aria-hidden="true" className="bars-tip" data-side={index >= items.length - 2 ? 'left' : undefined}>
                <strong>{item.long}</strong>
                {item.total} {unit}{item.total === 1 ? '' : 's'}
              </span>
              <span aria-hidden="true" className="bars-track">
                <span className="bars-bar animate-grow-y" style={{ height: `${Math.max(share * 100, 1)}%`, ...delay(250 + index * 70) }} />
              </span>
              <span aria-hidden="true" className="bars-name">{item.short}</span>
            </li>
          )
        })}
      </ol>
    </figure>
  )
}
