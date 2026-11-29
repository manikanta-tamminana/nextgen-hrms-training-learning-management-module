import { useEffect, useMemo, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/auth-context.js'
import { SummaryContext } from '../context/summary-context.js'
import { DATA_CHANGED_EVENT } from '../api/client.js'
import AssistantWidget from '../features/assistant/AssistantWidget.jsx'
import CommandPalette from '../components/CommandPalette.jsx'
import NavDrawer from './NavDrawer.jsx'
import Sidebar from './Sidebar.jsx'
import Topbar from './Topbar.jsx'
import { NAVIGATION } from './navigation.js'
import '../styles/shell.css'

const COLLAPSED_KEY = 'hrms.sidebar-collapsed'

// Storage can be unavailable, for example when the browser blocks it.
function readCollapsed() {
  try {
    return window.localStorage?.getItem(COLLAPSED_KEY) === 'yes'
  } catch {
    return false
  }
}

export default function AppLayout() {
  const { isAdmin } = useAuth()
  const location = useLocation()
  const [collapsed, setCollapsed] = useState(readCollapsed)
  const [menuOpen, setMenuOpen] = useState(false)
  const [searching, setSearching] = useState(false)
  const [summary, setSummary] = useState(null)
  const shared = useMemo(() => ({ summary, publish: setSummary }), [summary])
  const pages = NAVIGATION.filter((item) => !item.adminOnly || isAdmin)

  useEffect(() => {
    const onKey = (event) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setSearching((open) => !open)
      }
    }
    // After a change, show no counts until the dashboard has loaded them again.
    const forget = () => setSummary(null)
    window.addEventListener('keydown', onKey)
    window.addEventListener(DATA_CHANGED_EVENT, forget)
    return () => {
      window.removeEventListener('keydown', onKey)
      window.removeEventListener(DATA_CHANGED_EVENT, forget)
    }
  }, [])

  const toggle = () => {
    setCollapsed(!collapsed)
    try {
      window.localStorage?.setItem(COLLAPSED_KEY, collapsed ? 'no' : 'yes')
    } catch {
      // The choice then lasts until the page is reloaded.
    }
  }

  // The officer dashboard follows a different reference, with its own surfaces.
  const theme = isAdmin && ['/', '/analytics'].includes(location.pathname) ? 'executive' : undefined

  return (
    <SummaryContext.Provider value={shared}>
      <div className="shell" data-theme={theme} data-collapsed={collapsed || undefined}>
        <a href="#content" className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-[70] focus:rounded-lg focus:bg-primary focus:px-3 focus:py-2 focus:text-on-primary">
          Skip to content
        </a>

        <aside className="shell-sidebar">
          <Sidebar pages={pages} collapsed={collapsed} onToggle={toggle} />
        </aside>
        {menuOpen && <NavDrawer pages={pages} onClose={() => setMenuOpen(false)} />}

        <div className="shell-body">
          <Topbar menuOpen={menuOpen} onMenu={() => setMenuOpen(true)} onSearch={() => setSearching(true)} />
          <main id="content" className="shell-main">
            {/* Keyed by path: page state does not leak between routes, and each arrival fades in. */}
            <div key={location.pathname} className="animate-page">
              <Outlet />
            </div>
          </main>
        </div>

        {searching && <CommandPalette pages={pages} onClose={() => setSearching(false)} />}
        <AssistantWidget />
      </div>
    </SummaryContext.Provider>
  )
}
