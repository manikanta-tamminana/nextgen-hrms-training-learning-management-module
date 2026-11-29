import { useEffect, useId, useRef, useState } from 'react'
import { X } from 'lucide-react'
import { prefersReducedMotion } from '../../utils/motion.js'

/** Matches the pop-out animation in styles/index.css. */
const EXIT_MS = 180

/** Native <dialog>: focus is trapped, Escape closes it and focus returns afterwards. */
export default function Modal({ title, onClose, children }) {
  const ref = useRef(null)
  const exit = useRef(null)
  const titleId = useId()
  const [closing, setClosing] = useState(false)

  useEffect(() => {
    const dialog = ref.current
    if (!dialog.open) dialog.showModal()
    return () => {
      clearTimeout(exit.current)
      dialog.close()
    }
  }, [])

  /** Closing from the dialog itself plays the exit animation first. */
  const dismiss = () => {
    if (prefersReducedMotion()) {
      onClose()
      return
    }
    if (exit.current) return
    setClosing(true)
    exit.current = setTimeout(() => {
      exit.current = null
      setClosing(false)
      onClose()
    }, EXIT_MS)
  }

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      data-closing={closing || undefined}
      onCancel={(event) => {
        event.preventDefault()
        dismiss()
      }}
      className="max-h-[calc(100dvh-2rem)] w-[min(32rem,calc(100vw-2rem))] flex-col overflow-hidden rounded-3xl border border-control/60 bg-surface p-0 text-ink shadow-2xl open:flex"
    >
      <header className="flex shrink-0 items-center justify-between gap-3 border-b border-line px-6 py-4">
        <h2 id={titleId} className="text-base font-semibold">{title}</h2>
        <button type="button" onClick={dismiss} aria-label="Close" className="rounded-lg p-2 text-muted transition-colors hover:bg-raised hover:text-ink">
          <X aria-hidden className="size-4" />
        </button>
      </header>
      {/* Tall forms scroll here; the title stays in view. */}
      <div className="min-h-0 overflow-y-auto p-6">{children}</div>
    </dialog>
  )
}
