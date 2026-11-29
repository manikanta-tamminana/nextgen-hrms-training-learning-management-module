import { useState } from 'react'
import { Link } from 'react-router-dom'
import { delay } from '../../utils/motion.js'

const RADIUS = 78
const LENGTH = 2 * Math.PI * RADIUS

/**
 * Parts of a whole. The legend carries names and values, so colour is never the
 * only clue, and each entry opens the matching list.
 *
 * @param items [{ key, name, total, color, to }]
 */
export default function StatusDonut({ items, totalLabel, emptyMessage = 'No data yet.' }) {
  const [pointed, setPointed] = useState(null)
  const sum = items.reduce((total, item) => total + item.total, 0)
  if (sum === 0) return <p className="py-10 text-center text-sm text-muted">{emptyMessage}</p>

  const shown = items.filter((item) => item.total > 0)
  // Round ends overlap the next segment, so leave room for them.
  const gap = shown.length > 1 ? 22 : 0
  const segments = shown.map((item, index) => {
    const start = shown.slice(0, index).reduce((total, earlier) => total + earlier.total, 0) / sum
    return { ...item, offset: start * LENGTH + gap / 2, length: Math.max(0.1, (item.total / sum) * LENGTH - gap) }
  })
  const focused = items.find((item) => item.key === pointed)

  return (
    <div className="donut">
      <div className="donut-ring">
        <svg aria-hidden="true" viewBox="0 0 190 190">
          <g transform="rotate(-90 95 95)">
            {segments.map((segment) => (
              <circle
                key={segment.key} cx="95" cy="95" r={RADIUS} fill="none" stroke={segment.color} strokeLinecap="round"
                strokeWidth={pointed === segment.key ? 22 : 17} opacity={pointed && pointed !== segment.key ? 0.35 : 1}
                strokeDasharray={`${segment.length} ${LENGTH}`} strokeDashoffset={-segment.offset}
                className="animate-sweep transition-[stroke-width,opacity]" style={delay(250)}
              />
            ))}
          </g>
        </svg>
        <div aria-hidden="true" className="donut-centre">
          <strong>{focused ? focused.total : sum}</strong>
          <span>{focused ? `${focused.name} · ${Math.round((focused.total / sum) * 100)}%` : totalLabel}</span>
        </div>
      </div>
      <ul className="donut-legend">
        {items.map((item) => (
          <li key={item.key}>
            <Link
              to={item.to} onPointerEnter={() => setPointed(item.key)} onPointerLeave={() => setPointed(null)}
              onFocus={() => setPointed(item.key)} onBlur={() => setPointed(null)}
            >
              <span className="donut-name">
                <span aria-hidden="true" className="donut-key" style={{ background: item.color }} />
                {item.name}
              </span>
              <strong>{item.total}</strong>
            </Link>
          </li>
        ))}
      </ul>
    </div>
  )
}
