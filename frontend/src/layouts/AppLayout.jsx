import { useEffect, useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import {
  BookOpen, CalendarCheck, ClipboardCheck, ClipboardList, FileText, HelpCircle, LayoutDashboard, ListChecks, LogOut, Menu, Search, Target, Users, X,
} from 'lucide-react'
import { useAuth } from '../context/auth-context.js'
import { ROLE_LABEL } from '../utils/constants.js'
import { delay } from '../utils/motion.js'
import AssistantWidget from '../features/assistant/AssistantWidget.jsx'
import CommandPalette from '../components/CommandPalette.jsx'
import Avatar from '../components/ui/Avatar.jsx'

const NAVIGATION = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/records', label: 'Training records', icon: FileText },
  { to: '/training', label: 'My training', icon: CalendarCheck },
  { to: '/skills', label: 'My skills', icon: Target },
  { to: '/review', label: 'Review queue', icon: ClipboardCheck, adminOnly: true },
  { to: '/employees', label: 'Employees', icon: Users, adminOnly: true },
  { to: '/requirements', label: 'Skill requirements', icon: ListChecks, adminOnly: true },
  { to: '/assignments', label: 'Assignments', icon: ClipboardList, adminOnly: true },
  { to: '/catalog', label: 'Training catalog', icon: BookOpen },
  { to: '/help', label: 'Help', icon: HelpCircle },
]

function Sidebar({ pages, onNavigate }) {
  return (
    <div className="relative flex h-full flex-col overflow-hidden bg-gradient-to-b from-brand-950 via-brand-900 to-brand-700 text-white">
      <div aria-hidden className="grid-pattern absolute inset-0" />
      <div aria-hidden className="animate-drift absolute -bottom-20 -left-16 size-60 rounded-full bg-accent-400/20 blur-3xl" />

      <div className="relative flex flex-col items-center border-b border-white/10 px-5 pb-5 pt-6 text-center">
        <div className="rounded-2xl bg-white p-2 shadow-xl ring-4 ring-white/10 transition-transform duration-300 hover:-rotate-3 hover:scale-105">
          <img src="/emblem.png" alt="Government of Tripura emblem" className="size-20 object-contain mix-blend-multiply" />
        </div>
        <p className="mt-3 text-base font-extrabold tracking-wide">NextGen HRMS</p>
        <p className="text-xs font-medium text-accent-300">Training &amp; Learning</p>
      </div>

      <nav aria-label="Main" className="relative grow space-y-1.5 overflow-y-auto p-3">
        {pages.map(({ to, label, icon: Icon, end }, index) => (
          <NavLink
            key={to} to={to} end={end} onClick={onNavigate} style={delay(80 + index * 50)}
            className={({ isActive }) =>
              `animate-rise group relative flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-semibold transition-all duration-200 ${
                isActive ? 'bg-white text-brand-900 shadow-lg' : 'text-white/75 hover:translate-x-1 hover:bg-white/10 hover:text-white'
              }`
            }
          >
            {({ isActive }) => (
              <>
                {isActive && <span aria-hidden className="animate-pop absolute -left-3 h-7 w-1.5 rounded-r-full bg-accent-400" />}
                <span className={`flex size-8 items-center justify-center rounded-lg transition-all duration-200 ${isActive ? 'bg-gradient-to-br from-accent-300 to-accent-400 text-brand-950' : 'bg-white/10 group-hover:scale-110 group-hover:bg-white/20'}`}>
                  <Icon aria-hidden className="size-4" />
                </span>
                {label}
              </>
            )}
          </NavLink>
        ))}
      </nav>
      <p className="relative px-5 py-4 text-center text-xs text-white/45">HRMS internship project</p>
    </div>
  )
}

export default function AppLayout() {
  const { user, isAdmin, logout } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const [searching, setSearching] = useState(false)
  const [scrolled, setScrolled] = useState(false)
  const location = useLocation()
  const pages = NAVIGATION.filter((item) => !item.adminOnly || isAdmin)

  useEffect(() => {
    const onKey = (event) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setSearching((open) => !open)
      }
    }
    const onScroll = () => setScrolled(window.scrollY > 4)
    window.addEventListener('keydown', onKey)
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => {
      window.removeEventListener('keydown', onKey)
      window.removeEventListener('scroll', onScroll)
    }
  }, [])

  return (
    <div className="min-h-screen lg:pl-64">
      <a href="#content" className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-[70] focus:rounded focus:bg-white focus:px-3 focus:py-2">
        Skip to content
      </a>

      <aside className="fixed inset-y-0 left-0 hidden w-64 shadow-2xl shadow-brand-950/20 lg:block">
        <Sidebar pages={pages} />
      </aside>

      {menuOpen && (
        <div className="fixed inset-0 z-40 lg:hidden" onKeyDown={(event) => event.key === 'Escape' && setMenuOpen(false)}>
          <button type="button" aria-label="Close menu" className="animate-fade absolute inset-0 bg-brand-950/60 backdrop-blur-sm" onClick={() => setMenuOpen(false)} />
          <aside className="animate-slide-right relative h-full w-64">
            <Sidebar pages={pages} onNavigate={() => setMenuOpen(false)} />
            <button type="button" autoFocus aria-label="Close menu" onClick={() => setMenuOpen(false)} className="absolute right-2 top-3 rounded-lg p-1.5 text-white hover:bg-white/10">
              <X aria-hidden className="size-4" />
            </button>
          </aside>
        </div>
      )}

      <header className={`sticky top-0 z-30 flex h-16 items-center gap-3 border-b px-4 backdrop-blur-xl transition-all duration-300 md:px-8 ${scrolled ? 'border-line bg-white/90 shadow-card' : 'border-transparent bg-white/60'}`}>
        <button type="button" className="rounded-lg p-2 hover:bg-brand-50 lg:hidden" aria-label="Open menu" aria-expanded={menuOpen} onClick={() => setMenuOpen(true)}>
          <Menu aria-hidden className="size-5" />
        </button>
        <button
          type="button" onClick={() => setSearching(true)} aria-label="Search or jump to"
          className="group flex items-center gap-2 rounded-xl border border-line bg-white p-2 text-sm text-muted shadow-sm transition-all hover:border-brand-300 hover:shadow-md sm:w-72 sm:px-3"
        >
          <Search aria-hidden className="size-4 transition-transform group-hover:scale-110 group-hover:text-brand-500" />
          <span className="hidden grow text-left sm:block">Search or jump to…</span>
          <kbd className="hidden rounded border border-line bg-canvas px-1.5 py-0.5 text-xs sm:block">⌘K</kbd>
        </button>
        <div className="ml-auto flex items-center gap-2">
          <NavLink to="/profile" className="flex items-center gap-2.5 rounded-xl px-2 py-1.5 transition-colors hover:bg-brand-50">
            <Avatar name={user.name} />
            <span className="hidden text-left leading-tight md:block">
              <span className="block text-sm font-bold">{user.name}</span>
              <span className="block text-xs text-muted">{ROLE_LABEL[user.role]} · {user.employeeId}</span>
            </span>
            <span className="sr-only md:hidden">Profile</span>
          </NavLink>
          <button type="button" onClick={logout} className="group flex items-center gap-1.5 rounded-lg px-3 py-2 text-sm font-semibold text-muted transition-colors hover:bg-rose-50 hover:text-rose-700">
            <LogOut aria-hidden className="size-4 transition-transform group-hover:translate-x-0.5" />
            <span className="hidden sm:inline">Sign out</span>
            <span className="sr-only sm:hidden">Sign out</span>
          </button>
        </div>
      </header>

      <main id="content" className="mx-auto w-full max-w-7xl px-4 pb-28 pt-6 md:px-8">
        {/* Keyed by path so page state does not leak between routes. */}
        <Outlet key={location.pathname} />
      </main>

      {searching && <CommandPalette pages={pages} onClose={() => setSearching(false)} />}
      <AssistantWidget />
    </div>
  )
}
