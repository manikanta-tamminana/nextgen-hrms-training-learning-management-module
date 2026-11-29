import { useCallback, useEffect, useRef, useState } from 'react'
import { Bot, MessageCircle, RotateCcw, Send, X } from 'lucide-react'
import { assistantApi } from '../../api/index.js'
import { useAuth } from '../../context/auth-context.js'
import { delay, OPEN_ASSISTANT_EVENT } from '../../utils/motion.js'
import AssistantMessage from './AssistantMessage.jsx'
import '../../styles/assistant.css'

const HISTORY_LIMIT = 20
const MESSAGE_LIMIT = 2000
const HISTORY_CHARS = 4000

/** What the header says for each mode the server reports. */
function describe(status) {
  if (status === null) return 'Training questions'
  if (status.mode === 'ai') return `AI model: ${status.model}`
  return status.mode === 'mock' ? 'Test stand-in (not AI)' : 'Basic mode: no AI model connected'
}

const PRIVACY = {
  ai: 'Messages and the data needed to answer them are sent to the AI provider. Check important facts.',
  mock: 'Test mode: replies are placeholder text, not AI.',
}

/* Questions the server can answer in both modes, for each role. */
function suggestions(isAdmin) {
  return isAdmin
    ? [
        'How many training records are there?',
        'Which employees have completed their training?',
        'Which skills need the most attention?',
        'What is the mandatory training completion rate?',
      ]
    : [
        'Show my completed training',
        'What are my skill gaps?',
        'What training do I need to complete?',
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
      setMessages((current) => [...current, {
        role: 'assistant', content: answer.reply, notice: answer.notice, mode: answer.mode, toolsUsed: answer.toolsUsed,
      }])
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
      <button ref={launcher} type="button" onClick={() => setOpen(true)} className="chat-launcher animate-pop">
        <MessageCircle aria-hidden className="size-5" /> <span className="sr-only sm:not-sr-only">Ask the assistant</span>
      </button>
    )
  }

  return (
    <section role="dialog" aria-label="HRMS assistant" onKeyDown={(event) => event.key === 'Escape' && close()} className="chat-panel">
      <header className="chat-header">
        <span className="chat-avatar"><Bot aria-hidden className="size-5" /></span>
        <div className="min-w-0 grow leading-tight">
          <h2 className="text-sm font-semibold">HRMS assistant</h2>
          <p className="truncate text-xs text-muted">{describe(status)}</p>
        </div>
        <button type="button" onClick={reset} aria-label="Clear conversation" disabled={messages.length === 0} className="chat-icon">
          <RotateCcw aria-hidden className="size-4" />
        </button>
        <button type="button" onClick={close} aria-label="Close assistant" className="chat-icon">
          <X aria-hidden className="size-4" />
        </button>
      </header>

      <div ref={log} role="log" aria-live="polite" className="grow space-y-3 overflow-y-auto p-4">
        {messages.length === 0 && (
          <div className="space-y-2">
            <p className="text-sm text-muted">Ask about training, skills or how to use the HRMS. Try:</p>
            {suggestions(isAdmin).map((text, index) => (
              <button key={text} type="button" onClick={() => send(text, [])} style={delay(80 + index * 60)} className="chat-suggestion animate-rise">
                {text}
              </button>
            ))}
          </div>
        )}
        {messages.map((message, index) => (
          <AssistantMessage
            key={index} message={message}
            onRetry={message.retry && !sending && index === messages.length - 1 ? () => send(message.retry, messages.slice(0, -2)) : undefined}
          />
        ))}
        {sending && (
          <p role="status" className="chat-bubble chat-reply animate-pop flex w-fit items-center gap-1.5">
            {[0, 1, 2].map((dot) => <span key={dot} aria-hidden className="animate-dot size-2 rounded-full bg-primary" style={delay(dot * 150)} />)}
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
            aria-label="Message the assistant" placeholder="Type your question…" className="chat-input"
          />
          <button type="submit" disabled={!draft.trim() || sending} aria-label="Send message" className="chat-send">
            <Send aria-hidden className="size-4" />
          </button>
        </div>
        <p className="mt-1.5 text-xs text-muted">{PRIVACY[status?.mode] ?? 'Read-only: the assistant cannot change any data.'}</p>
      </form>
    </section>
  )
}
