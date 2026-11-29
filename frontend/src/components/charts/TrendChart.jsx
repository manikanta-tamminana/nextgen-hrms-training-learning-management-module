import { useState } from 'react'
import { delay } from '../../utils/motion.js'

const HEIGHT = 100
const TOP = 14

/**
 * A short time series as a line with a soft fill. Every point is labelled, and
 * pointing at (or tabbing to) a column highlights it.
 */
export default function TrendChart({ items, label }) {
  const [active, setActive] = useState(null)
  const largest = Math.max(1, ...items.map((item) => item.total))
  const width = items.length * 100
  const points = items.map((item, index) => ({
    ...item,
    x: index * 100 + 50,
    y: HEIGHT - (item.total / largest) * (HEIGHT - TOP),
  }))
  const line = points.map((p, i) => `${i ? 'L' : 'M'}${p.x},${p.y}`).join(' ')
  const area = `${line} L${points.at(-1).x},${HEIGHT} L${points[0].x},${HEIGHT} Z`

  return (
    <figure>
      <figcaption className="sr-only">{label}</figcaption>
      <div className="relative h-48">
        <svg aria-hidden viewBox={`0 0 ${width} ${HEIGHT}`} preserveAspectRatio="none" className="absolute inset-0 size-full overflow-visible">
          <defs>
            <linearGradient id="trend-fill" x1="0" x2="0" y1="0" y2="1">
              <stop offset="0%" stopColor="var(--color-series)" stopOpacity="0.28" />
              <stop offset="100%" stopColor="var(--color-series)" stopOpacity="0" />
            </linearGradient>
          </defs>
          {[0.25, 0.5, 0.75, 1].map((step) => (
            <line key={step} x1="0" x2={width} y1={HEIGHT * step} y2={HEIGHT * step} stroke="var(--color-line)" vectorEffect="non-scaling-stroke" />
          ))}
          {points.length > 1 && (
            <>
              <path d={area} fill="url(#trend-fill)" className="animate-fade" style={delay(500)} />
              <path d={line} pathLength="1" fill="none" stroke="var(--color-series)" strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round" vectorEffect="non-scaling-stroke" className="animate-fade" />
            </>
          )}
        </svg>
        <ol className="absolute inset-0 flex">
          {points.map((point, index) => (
            <li
              key={point.name} tabIndex={0} aria-label={`${point.name}: ${point.total}`}
              onPointerEnter={() => setActive(index)} onPointerLeave={() => setActive(null)}
              onFocus={() => setActive(index)} onBlur={() => setActive(null)}
              className="relative grow rounded-md"
            >
              <span aria-hidden className={`absolute inset-y-0 left-1/2 w-px bg-series transition-opacity ${active === index ? 'opacity-40' : 'opacity-0'}`} />
              <span aria-hidden className="animate-pop absolute left-1/2 -translate-x-1/2" style={{ top: `${(point.y / HEIGHT) * 100}%`, ...delay(300 + index * 90) }}>
                <span className={`absolute left-1/2 block -translate-x-1/2 -translate-y-1/2 rounded-full border-2 border-white bg-series shadow transition-all ${active === index ? 'size-4' : 'size-2.5'}`} />
                <span className={`absolute bottom-3 left-1/2 -translate-x-1/2 rounded-md px-1.5 py-0.5 text-xs font-bold tabular-nums transition-all ${active === index ? 'bg-brand-900 text-white shadow-lg' : 'text-ink'}`}>{point.total}</span>
              </span>
            </li>
          ))}
        </ol>
      </div>
      <div aria-hidden className="mt-2 flex border-t border-line pt-2">
        {points.map((point, index) => (
          <span key={point.name} className={`grow basis-0 text-center text-xs ${active === index ? 'font-bold text-ink' : 'text-muted'}`}>{point.name}</span>
        ))}
      </div>
    </figure>
  )
}
