import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ChevronRight } from 'lucide-react'
import { useCountUp } from '../../hooks/useCountUp.js'
import { delay } from '../../utils/motion.js'

const RADIUS = 70
const CIRCUMFERENCE = 2 * Math.PI * RADIUS
const GAP = 3

/**
 * Parts of a whole. The legend carries icon, name and value, so colour is never
 * the only clue, and each legend row links to the matching list.
 *
 * @param items [{ key, name, total, color, icon, to }]
 */
export default function DonutChart({ items, totalLabel, emptyMessage }) {
  const [active, setActive] = useState(null)
  const sum = items.reduce((total, item) => total + item.total, 0)
  const counted = useCountUp(sum)
  if (sum === 0) return <p className="py-6 text-center text-sm text-muted">{emptyMessage}</p>

  const visible = items.filter((item) => item.total > 0)
  const gap = visible.length > 1 ? GAP : 0
  const segments = visible.map((item, index) => {
    const start = visible.slice(0, index).reduce((total, earlier) => total + earlier.total, 0) / sum
    return { ...item, offset: start * CIRCUMFERENCE, length: Math.max(1, (item.total / sum) * CIRCUMFERENCE - gap) }
  })
  const focused = items.find((item) => item.key === active)

  return (
    <div className="flex flex-col items-center gap-6 sm:flex-row">
      <div className="animate-pop relative size-48 shrink-0">
        <svg aria-hidden viewBox="0 0 180 180" className="size-full -rotate-90">
          {segments.map((segment) => (
            <circle
              key={segment.key} cx="90" cy="90" r={RADIUS} fill="none" stroke={segment.color}
              strokeWidth={active === segment.key ? 28 : 20}
              strokeDasharray={`${segment.length} ${CIRCUMFERENCE - segment.length}`}
              strokeDashoffset={-segment.offset}
              onPointerEnter={() => setActive(segment.key)} onPointerLeave={() => setActive(null)}
              className="transition-all duration-300"
              opacity={active && active !== segment.key ? 0.3 : 1}
            />
          ))}
        </svg>
        <div aria-hidden className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
          <span className="text-4xl font-extrabold tabular-nums text-ink">{focused ? focused.total : counted}</span>
          <span className="max-w-24 text-center text-xs font-medium text-muted">
            {focused ? `${focused.name} · ${Math.round((focused.total / sum) * 100)}%` : totalLabel}
          </span>
        </div>
      </div>
      <ul className="w-full space-y-1">
        {items.map(({ key, name, total, color, icon: Icon, to }, index) => (
          <li key={key} className="animate-rise" style={delay(200 + index * 60)}>
            <Link
              to={to}
              onPointerEnter={() => setActive(key)} onPointerLeave={() => setActive(null)}
              onFocus={() => setActive(key)} onBlur={() => setActive(null)}
              className="group flex items-center gap-3 rounded-lg px-3 py-2 text-sm transition-colors hover:bg-brand-50"
            >
              <span aria-hidden className="size-3 shrink-0 rounded-full transition-transform group-hover:scale-125" style={{ background: color }} />
              {Icon && <Icon aria-hidden className="size-4 text-muted" />}
              <span className="grow font-medium">{name}</span>
              <span className="font-bold tabular-nums">{total}</span>
              <ChevronRight aria-hidden className="size-4 -translate-x-1 text-muted opacity-0 transition-all group-hover:translate-x-0 group-hover:opacity-100" />
            </Link>
          </li>
        ))}
      </ul>
    </div>
  )
}
