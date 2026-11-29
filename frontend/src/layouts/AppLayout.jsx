import { useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import {
  BookOpen, ClipboardCheck, FileText, HelpCircle, LayoutDashboard, LogOut, Menu, UserCircle, Users, X,
} from 'lucide-react'
import { useAuth } from '../context/auth-context.js'
import { ROLE_LABEL } from '../utils/constants.js'
import AssistantWidget from '../features/assistant/AssistantWidget.jsx'

const NAVIGATION = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/records', label: 'Training records', icon: FileText },
  { to: '/review', label: 'Review queue', icon: ClipboardCheck, adminOnly: true },
  { to: '/employees', label: 'Employees', icon: Users, adminOnly: true },
  { to: '/catalog', label: 'Training catalog', icon: BookOpen },
  { to: '/help', label: 'Help', icon: HelpCircle },
]

function Sidebar({ isAdmin, onNavigate }) {
  return (
    <div className="flex h-full flex-col bg-brand-900 text-white">
      <div className="flex items-center gap-3 border-b border-white/10 px-5 py-4">
        <img src="/emblem.png" alt="" className="size-10 rounded-full bg-white p-0.5" />
        <div className="leading-tight">
          <p className="text-sm font-bold">NextGen HRMS</p>
          <p className="text-xs text-white/65">Training &amp; Learning</p>
        </div>
      </div>
      <nav aria-label="Main" className="grow space-y-1 overflow-y-auto p-3">
        {NAVIGATION.filter((item) => !item.adminOnly || isAdmin).map(({ to, label, icon: Icon, end }) => (
          <NavLink
            key={to}
            to={to}
            end={end}
            onClick={onNavigate}
            className={({ isActive }) =>
              `flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium ${
                isActive ? 'bg-white/15 text-white' : 'text-white/75 hover:bg-white/10 hover:text-white'
              }`
            }
          >
            <Icon aria-hidden className="size-4" />
            {label}
          </NavLink>
        ))}
      </nav>
      <p className="px-5 py-4 text-xs text-white/50">HRMS internship project</p>
    </div>
  )
}

export default function AppLayout() {
  const { user, isAdmin, logout } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()

  return (
    <div className="min-h-screen lg:pl-64">
      <a href="#content" className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-[70] focus:rounded focus:bg-white focus:px-3 focus:py-2">
        Skip to content
      </a>

      <aside className="fixed inset-y-0 left-0 hidden w-64 lg:block">
        <Sidebar isAdmin={isAdmin} />
      </aside>

      {menuOpen && (
        <div className="fixed inset-0 z-40 lg:hidden" onKeyDown={(event) => event.key === 'Escape' && setMenuOpen(false)}>
          <button type="button" aria-label="Close menu" className="absolute inset-0 bg-black/50" onClick={() => setMenuOpen(false)} />
          <aside className="relative h-full w-64">
            <Sidebar isAdmin={isAdmin} onNavigate={() => setMenuOpen(false)} />
            <button type="button" autoFocus aria-label="Close menu" onClick={() => setMenuOpen(false)} className="absolute right-2 top-4 rounded p-1.5 text-white hover:bg-white/10">
              <X aria-hidden className="size-4" />
            </button>
          </aside>
        </div>
      )}

      <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-3 border-b border-line bg-white/95 px-4 backdrop-blur md:px-8">
        <button type="button" className="rounded-md p-2 hover:bg-canvas lg:hidden" aria-label="Open menu" aria-expanded={menuOpen} onClick={() => setMenuOpen(true)}>
          <Menu aria-hidden className="size-5" />
        </button>
        <div className="ml-auto flex items-center gap-2">
          <NavLink to="/profile" className="flex items-center gap-2 rounded-md px-2 py-1.5 hover:bg-canvas">
            <UserCircle aria-hidden className="size-7 text-brand-700" />
            <span className="hidden text-left leading-tight sm:block">
              <span className="block text-sm font-semibold">{user.name}</span>
              <span className="block text-xs text-muted">{ROLE_LABEL[user.role]} · {user.employeeId}</span>
            </span>
            <span className="sr-only sm:hidden">Profile</span>
          </NavLink>
          <button type="button" onClick={logout} className="flex items-center gap-1.5 rounded-md px-3 py-2 text-sm font-semibold text-muted hover:bg-canvas hover:text-ink">
            <LogOut aria-hidden className="size-4" />
            <span className="hidden sm:inline">Sign out</span>
            <span className="sr-only sm:hidden">Sign out</span>
          </button>
        </div>
      </header>

      <main id="content" className="mx-auto w-full max-w-7xl px-4 pb-28 pt-6 md:px-8">
        {/* Keyed by path so page state does not leak between routes. */}
        <Outlet key={location.pathname} />
      </main>

      <AssistantWidget />
    </div>
  )
}
