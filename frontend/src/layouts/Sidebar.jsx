import { useId } from 'react'
import { NavLink } from 'react-router-dom'
import { PanelLeftClose, PanelLeftOpen, X } from 'lucide-react'
import { useAuth } from '../context/auth-context.js'
import { useSummary } from '../context/summary-context.js'
import { ROLE_LABEL } from '../utils/constants.js'

/**
 * Brand, who is signed in, and the pages their role may open. Used both as the
 * fixed desktop sidebar and inside the phone drawer.
 */
export default function Sidebar({ pages, collapsed = false, onToggle, onClose, onNavigate }) {
  const { user } = useAuth()
  const { summary } = useSummary()
  const countId = useId()
  const unit = user.department ?? 'NextGen HRMS'
  const Toggle = collapsed ? PanelLeftOpen : PanelLeftClose

  return (
    <div className="side" data-collapsed={collapsed || undefined}>
      <div className="side-brand">
        <span className="side-emblem">
          <img src="/emblem.png" alt="Government of Tripura emblem" />
        </span>
        <span className="side-text side-name">
          NextGen HRMS
          <span className="side-subtitle">Training and Learning Management Module</span>
        </span>
        {onToggle && (
          <button
            type="button" onClick={onToggle} className="side-button" aria-expanded={!collapsed}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            <Toggle aria-hidden className="size-5" />
          </button>
        )}
        {onClose && (
          <button type="button" autoFocus onClick={onClose} className="side-button" aria-label="Close menu">
            <X aria-hidden className="size-5" />
          </button>
        )}
      </div>

      <div className="side-unit" title={`${unit} · ${ROLE_LABEL[user.role]}`}>
        <span aria-hidden className="side-initial">{unit.charAt(0).toUpperCase()}</span>
        <span className="side-text">
          <span className="block truncate text-sm text-ink">{unit}</span>
          <span className="block truncate text-xs text-muted">{ROLE_LABEL[user.role]}</span>
        </span>
      </div>

      <nav aria-label="Main" className="side-nav">
        {pages.map(({ to, label, icon: Icon, end, count, countLabel }) => {
          const value = summary && count ? count(summary) : 0
          const describedBy = value ? `${countId}${to}` : undefined
          return (
            <NavLink
              key={to} to={to} end={end} onClick={onNavigate} className="side-link"
              title={collapsed ? label : undefined} aria-describedby={describedBy}
            >
              <Icon aria-hidden className="size-[1.15rem] shrink-0" />
              <span className="side-text grow">{label}</span>
              {value > 0 && (
                <>
                  <span aria-hidden className="side-count">{value}</span>
                  <span id={describedBy} hidden>{value} {countLabel}</span>
                </>
              )}
            </NavLink>
          )
        })}
      </nav>

      <p className="side-foot side-text">HRMS internship project</p>
    </div>
  )
}
