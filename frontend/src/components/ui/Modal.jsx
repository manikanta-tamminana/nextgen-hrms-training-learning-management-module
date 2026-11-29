import { useEffect, useId, useRef } from 'react'
import { X } from 'lucide-react'

/** Native <dialog>: focus is trapped, Escape closes it and focus returns afterwards. */
export default function Modal({ title, onClose, children }) {
  const ref = useRef(null)
  const titleId = useId()

  useEffect(() => {
    const dialog = ref.current
    if (!dialog.open) dialog.showModal()
    return () => dialog.close()
  }, [])

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      className="w-[min(32rem,calc(100vw-2rem))] overflow-hidden rounded-2xl border border-line bg-white p-0 text-ink shadow-2xl"
    >
      <header className="flex items-center justify-between border-b border-line bg-gradient-to-r from-brand-50 to-white px-5 py-4">
        <h2 id={titleId} className="text-base font-bold">{title}</h2>
        <button type="button" onClick={onClose} aria-label="Close" className="rounded p-1 text-muted hover:bg-canvas">
          <X aria-hidden className="size-4" />
        </button>
      </header>
      <div className="p-5">{children}</div>
    </dialog>
  )
}
