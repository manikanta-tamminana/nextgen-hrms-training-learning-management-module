import { useCallback, useEffect, useRef, useState } from 'react'
import { Bot, MessageCircle, RotateCcw, Send, X } from 'lucide-react'
import { assistantApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { delay, OPEN_ASSISTANT_EVENT } from '../../utils/motion.js'

const HISTORY_LIMIT = 20
const MESSAGE_LIMIT = 2000
const HISTORY_CHARS = 4000

function suggestions(isAdmin) {
  return [
    'How many training records are there?',
    isAdmin ? 'Which employees have completed their training?' : 'Show my completed training',
    'Show me the available training modules',
    'How do I create a training record?',
  ]
}

export default function AssistantWidget() {
  const { isAdmin } = useAuth()
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState([])
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [status, setStatus] = useState(null)
  const pending = useRef(null)
  const log = useRef(null)
  const input = useRef(null)
  const launcher = useRef(null)

  // Other screens (dashboard, quick search) can open the chat.
  useEffect(() => {
    const show = () => setOpen(true)
    window.addEventListener(OPEN_ASSISTANT_EVENT, show)
    return () => window.removeEventListener(OPEN_ASSISTANT_EVENT, show)
  }, [])

  // Stop an unfinished request when the user signs out.
  useEffect(() => () => pending.current?.abort(), [])

  useEffect(() => {
    if (!open) return undefined
    input.current?.focus()
    const controller = new AbortController()
    assistantApi.status(controller.signal).then(setStatus).catch(() => setStatus(null))
    return () => controller.abort()
  }, [open])

  useEffect(() => {
    if (log.current) log.current.scrollTop = log.current.scrollHeight
  }, [messages, sending, open])

  const close = () => {
    setOpen(false)
    // The launcher is rendered again after this update.
    setTimeout(() => launcher.current?.focus(), 0)
  }

  const send = useCallback(async (text, earlier) => {
    const history = earlier
      .filter((m) => !m.failed)
      .slice(-HISTORY_LIMIT)
      .map((m) => ({ role: m.role, content: m.content.slice(0, HISTORY_CHARS) }))
    const controller = new AbortController()
    pending.current = controller
    setMessages([...earlier, { role: 'user', content: text }])
    setSending(true)
    try {
      const answer = await assistantApi.chat({ message: text, history }, controller.signal)
      setMessages((current) => [...current, { role: 'assistant', content: answer.reply, notice: answer.notice }])
    } catch (error) {
      if (error.name === 'AbortError') return
      // Mark the question as failed so it is not sent again as history.
      setMessages((current) => [
        ...current.slice(0, -1),
        { ...current[current.length - 1], failed: true },
        { role: 'assistant', content: error.message, failed: true, retry: text },
      ])
    } finally {
      if (pending.current === controller) setSending(false)
    }
  }, [])

  const submit = (event) => {
    event?.preventDefault()
    const text = draft.trim()
    if (!text || sending) return
    setDraft('')
    send(text, messages)
  }

  const reset = () => {
    pending.current?.abort()
    pending.current = null
    setSending(false)
    setMessages([])
  }

  if (!open) {
    return (
      <button
        ref={launcher} type="button" onClick={() => setOpen(true)}
        className="animate-pop group fixed bottom-4 right-4 z-40 flex items-center gap-2 rounded-full bg-gradient-to-r from-accent-300 to-accent-400 p-4 text-sm font-bold text-brand-950 shadow-xl shadow-accent-500/40 transition-all duration-300 hover:-translate-y-1 hover:scale-105 hover:shadow-2xl sm:bottom-5 sm:right-5 sm:px-5 sm:py-3.5"
      >
        <span aria-hidden className="animate-ping-soft pointer-events-none absolute inset-0 rounded-full border-2 border-accent-400" />
        <MessageCircle aria-hidden className="size-5 transition-transform group-hover:-rotate-12" /> <span className="sr-only sm:not-sr-only">Ask the assistant</span>
      </button>
    )
  }

  return (
    <section
      role="dialog" aria-label="HRMS assistant"
      onKeyDown={(event) => event.key === 'Escape' && close()}
      className="animate-pop fixed inset-x-2 bottom-2 top-2 z-50 flex origin-bottom-right flex-col overflow-hidden rounded-2xl border border-line bg-white shadow-2xl sm:inset-auto sm:bottom-5 sm:right-5 sm:h-[min(38rem,calc(100vh-2.5rem))] sm:w-[25rem]"
    >
      <header className="flex items-center gap-3 bg-gradient-to-r from-brand-950 to-brand-600 px-4 py-3.5 text-white">
        <span className="relative flex size-10 items-center justify-center rounded-xl bg-gradient-to-br from-accent-300 to-accent-400 text-brand-950">
          <Bot aria-hidden className="size-5" />
          <span aria-hidden className="absolute -bottom-0.5 -right-0.5 size-3 rounded-full border-2 border-brand-900 bg-emerald-400" />
        </span>
        <div className="grow leading-tight">
          <h2 className="text-sm font-bold">HRMS assistant</h2>
          <p className="text-xs text-white/70">
            {status === null ? 'Training questions' : status.mode === 'ai' ? `AI model: ${status.model}` : 'Basic mode: no AI model connected'}
          </p>
        </div>
        <button type="button" onClick={reset} aria-label="Clear conversation" disabled={messages.length === 0} className="rounded p-1.5 hover:bg-white/10 disabled:opacity-40">
          <RotateCcw aria-hidden className="size-4" />
        </button>
        <button type="button" onClick={close} aria-label="Close assistant" className="rounded p-1.5 hover:bg-white/10">
          <X aria-hidden className="size-4" />
        </button>
      </header>

      <div ref={log} role="log" aria-live="polite" className="grow space-y-3 overflow-y-auto bg-canvas p-4">
        {messages.length === 0 && (
          <div className="space-y-2">
            <p className="text-sm text-muted">Ask about training records, modules or how to use the HRMS. Try:</p>
            {suggestions(isAdmin).map((text, index) => (
              <button key={text} type="button" onClick={() => send(text, [])} style={delay(100 + index * 70)} className="animate-rise block w-full rounded-xl border border-line bg-white px-3.5 py-2.5 text-left text-sm font-medium shadow-sm transition-all hover:translate-x-1 hover:border-accent-400 hover:shadow-md">
                {text}
              </button>
            ))}
          </div>
        )}
        {messages.map((message, index) => (
          <div key={index} className={`animate-pop flex ${message.role === 'user' ? 'justify-end' : 'justify-start'}`}>
            <div
              className={`max-w-[85%] rounded-2xl px-3.5 py-2.5 text-sm shadow-sm ${
                message.role === 'user'
                  ? 'rounded-br-md bg-gradient-to-br from-brand-600 to-brand-700 text-white'
                  : message.failed ? 'rounded-bl-md border border-rose-300 bg-rose-50 text-rose-900' : 'rounded-bl-md border border-line bg-white'
              }`}
            >
              {message.notice && <p className="mb-1 text-xs font-semibold text-amber-700">{message.notice}</p>}
              {/* Rendered as plain text, never as HTML. */}
              <p className="whitespace-pre-wrap break-words">{message.content}</p>
              {message.retry && !sending && index === messages.length - 1 && (
                <button type="button" onClick={() => send(message.retry, messages.slice(0, -2))} className="mt-2 text-xs font-bold underline">Try again</button>
              )}
            </div>
          </div>
        ))}
        {sending && (
          <p role="status" className="animate-pop flex w-fit items-center gap-1.5 rounded-2xl rounded-bl-md border border-line bg-white px-4 py-3">
            {[0, 1, 2].map((dot) => <span key={dot} aria-hidden className="animate-dot size-2 rounded-full bg-brand-500" style={delay(dot * 150)} />)}
            <span className="sr-only">The assistant is thinking…</span>
          </p>
        )}
      </div>

      <form onSubmit={submit} className="border-t border-line p-3">
        <div className="flex items-end gap-2">
          <textarea
            ref={input} rows={2} value={draft} maxLength={MESSAGE_LIMIT}
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) submit(event)
            }}
            aria-label="Message the assistant" placeholder="Type your question…"
            className="grow resize-none rounded-xl border border-line px-3 py-2 text-sm transition-all focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-500/15"
          />
          <button type="submit" disabled={!draft.trim() || sending} aria-label="Send message" className="rounded-xl bg-gradient-to-br from-brand-600 to-brand-700 p-3 text-white shadow-md transition-all hover:-translate-y-0.5 hover:shadow-lg active:scale-95 disabled:translate-y-0 disabled:opacity-50">
            <Send aria-hidden className="size-4" />
          </button>
        </div>
        <p className="mt-1.5 text-xs text-muted">
          {status?.mode === 'ai'
            ? 'Messages and the data needed to answer them are sent to the AI provider. Check important facts.'
            : 'Read-only: the assistant cannot change any data.'}
        </p>
      </form>
    </section>
  )
}
