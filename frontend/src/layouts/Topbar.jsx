import { Link } from 'react-router-dom'
import { Bot, CircleHelp, LogOut, Menu, Search } from 'lucide-react'
import { useAuth } from '../context/auth-context.js'
import Avatar from '../components/ui/Avatar.jsx'
import { ROLE_LABEL } from '../utils/constants.js'
import { openAssistant } from '../utils/motion.js'

export default function Topbar({ menuOpen, onMenu, onSearch }) {
  const { user, logout } = useAuth()
  return (
    <header className="topbar">
      <button type="button" className="topbar-menu" aria-label="Open menu" aria-expanded={menuOpen} onClick={onMenu}>
        <Menu aria-hidden className="size-5" />
      </button>
      <button type="button" className="topbar-search" aria-label="Search or jump to" onClick={onSearch}>
        <Search aria-hidden className="size-[1.15rem] shrink-0" />
        <span className="grow text-left">Search or jump to…</span>
        <kbd aria-hidden className="topbar-key">⌘K</kbd>
      </button>

      <div className="topbar-tools">
        <button type="button" className="topbar-icon" aria-label="Open assistant" title="Assistant" onClick={openAssistant}>
          <Bot aria-hidden className="size-[1.15rem]" />
        </button>
        <Link to="/help" className="topbar-icon topbar-help" aria-label="Help page" title="Help">
          <CircleHelp aria-hidden className="size-[1.15rem]" />
        </Link>
        <Link to="/profile" className="topbar-user">
          <Avatar name={user.name} size="sm" />
          <span className="topbar-who">
            <span className="block truncate text-sm font-medium">{user.name}</span>
            <span className="block truncate text-[0.7rem] text-muted">{ROLE_LABEL[user.role]} · {user.employeeId}</span>
          </span>
          <span className="sr-only">Profile</span>
        </Link>
        <button type="button" className="topbar-icon" aria-label="Sign out" title="Sign out" onClick={logout}>
          <LogOut aria-hidden className="size-[1.15rem]" />
        </button>
      </div>
    </header>
  )
}
