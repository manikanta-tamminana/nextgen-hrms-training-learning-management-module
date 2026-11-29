import { useEffect, useRef } from 'react'
import Sidebar from './Sidebar.jsx'

/** The navigation on small screens: a native dialog, so focus stays inside it. */
export default function NavDrawer({ pages, onClose }) {
  const ref = useRef(null)

  useEffect(() => {
    const dialog = ref.current
    if (!dialog.open) dialog.showModal()
    return () => dialog.close()
  }, [])

  return (
    <dialog
      ref={ref} aria-label="Menu" className="nav-drawer"
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      // A click on the backdrop lands on the dialog itself.
      onClick={(event) => event.target === ref.current && onClose()}
    >
      <Sidebar pages={pages} onClose={onClose} onNavigate={onClose} />
    </dialog>
  )
}
