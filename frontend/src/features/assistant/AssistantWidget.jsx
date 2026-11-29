import { useCallback, useEffect, useRef, useState } from 'react'
import { Bot, MessageCircle, RotateCcw, Send, X } from 'lucide-react'
import { assistantApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'

const HISTORY_LIMIT = 20
const MESSAGE_LIMIT = 2000
const HISTORY_CHARS = 8000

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
        className="fixed bottom-4 right-4 z-40 flex items-center gap-2 rounded-full bg-accent-400 p-3.5 text-sm font-bold text-ink shadow-lg hover:bg-accent-500 sm:bottom-5 sm:right-5 sm:px-5 sm:py-3"
      >
        <MessageCircle aria-hidden className="size-5" /> <span className="sr-only sm:not-sr-only">Ask the assistant</span>
      </button>
    )
  }

  return (
    <section
      role="dialog" aria-label="HRMS assistant"
      onKeyDown={(event) => event.key === 'Escape' && close()}
      className="fixed inset-x-2 bottom-2 top-2 z-50 flex flex-col overflow-hidden rounded-xl border border-line bg-white shadow-2xl sm:inset-auto sm:bottom-5 sm:right-5 sm:h-[min(36rem,calc(100vh-2.5rem))] sm:w-[24rem]"
    >
      <header className="flex items-center gap-3 bg-brand-900 px-4 py-3 text-white">
        <Bot aria-hidden className="size-5" />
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
            {suggestions(isAdmin).map((text) => (
              <button key={text} type="button" onClick={() => send(text, [])} className="block w-full rounded-lg border border-line bg-white px-3 py-2 text-left text-sm hover:border-brand-500">
                {text}
              </button>
            ))}
          </div>
        )}
        {messages.map((message, index) => (
          <div key={index} className={`flex ${message.role === 'user' ? 'justify-end' : 'justify-start'}`}>
            <div
              className={`max-w-[85%] rounded-lg px-3 py-2 text-sm ${
                message.role === 'user'
                  ? 'bg-brand-700 text-white'
                  : message.failed ? 'border border-rose-300 bg-rose-50 text-rose-900' : 'border border-line bg-white'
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
        {sending && <p role="status" className="text-xs text-muted">The assistant is thinking…</p>}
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
            className="grow resize-none rounded-md border border-line px-3 py-2 text-sm"
          />
          <button type="submit" disabled={!draft.trim() || sending} aria-label="Send message" className="rounded-md bg-brand-700 p-2.5 text-white disabled:opacity-50">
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
