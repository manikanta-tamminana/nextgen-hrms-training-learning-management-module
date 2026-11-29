import { useCallback, useMemo, useRef, useState } from 'react'
import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react'
import { ToastContext } from './toast-context.js'

const STYLES = {
  success: { icon: CheckCircle2, className: 'border-emerald-300 bg-emerald-50 text-emerald-900' },
  error: { icon: AlertCircle, className: 'border-rose-300 bg-rose-50 text-rose-900' },
  info: { icon: Info, className: 'border-brand-100 bg-brand-50 text-brand-900' },
}

const DURATION = { success: 4500, error: 8000, info: 4500 }

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const nextId = useRef(0)

  const dismiss = useCallback((toastId) => {
    setToasts((current) => current.filter((toast) => toast.id !== toastId))
  }, [])

  const show = useCallback((kind, message) => {
    nextId.current += 1
    const toastId = nextId.current
    setToasts((current) => [...current.slice(-2), { id: toastId, kind, message }])
    setTimeout(() => dismiss(toastId), DURATION[kind])
  }, [dismiss])

  const api = useMemo(() => ({
    success: (message) => show('success', message),
    error: (message) => show('error', message),
    info: (message) => show('info', message),
  }), [show])

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div aria-live="polite" className="pointer-events-none fixed inset-x-0 top-3 z-[60] flex flex-col items-center gap-2 px-3">
        {toasts.map((toast) => {
          const { icon: Icon, className } = STYLES[toast.kind]
          return (
            <div
              key={toast.id}
              role={toast.kind === 'error' ? 'alert' : 'status'}
              className={`animate-slide-down pointer-events-auto relative flex w-full max-w-md items-start gap-3 overflow-hidden rounded-xl border p-3.5 text-sm font-semibold shadow-lift ${className}`}
            >
              <Icon aria-hidden className="mt-0.5 size-4 shrink-0" />
              <span className="grow">{toast.message}</span>
              <button type="button" onClick={() => dismiss(toast.id)} aria-label="Dismiss notification" className="rounded p-0.5 hover:bg-black/5">
                <X aria-hidden className="size-4" />
              </button>
              {/* Shows how long the message will stay. */}
              <span aria-hidden className="animate-countdown absolute inset-x-0 bottom-0 h-1 bg-current opacity-25" style={{ animationDuration: `${DURATION[toast.kind]}ms` }} />
            </div>
          )
        })}
      </div>
    </ToastContext.Provider>
  )
}
