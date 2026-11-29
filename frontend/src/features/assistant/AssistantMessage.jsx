import { useState } from 'react'
import { Check, Copy } from 'lucide-react'

/** Says plainly where an answer came from, using what the server reported. */
const SOURCE = { ai: 'AI answer', mock: 'Test stand-in (not AI)', offline: 'Rule-based answer' }

function CopyButton({ text }) {
  const [state, setState] = useState('idle')
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(text)
      setState('copied')
    } catch {
      setState('failed')
    }
  }
  const Icon = state === 'copied' ? Check : Copy
  return (
    <button type="button" onClick={copy} className="chat-copy">
      <Icon aria-hidden className="size-3.5" />
      <span aria-live="polite">{state === 'copied' ? 'Copied' : state === 'failed' ? 'Could not copy' : 'Copy'}</span>
    </button>
  )
}

export default function AssistantMessage({ message, onRetry }) {
  const mine = message.role === 'user'
  const kind = mine ? 'user' : message.failed ? 'error' : 'reply'
  const tools = message.toolsUsed ?? []
  return (
    <div className={`animate-pop flex ${mine ? 'justify-end' : 'justify-start'}`}>
      <div className={`chat-bubble chat-${kind}`}>
        {message.notice && <p className="mb-1.5 text-xs font-semibold text-warning">{message.notice}</p>}
        {/* Rendered as plain text, never as HTML. */}
        <p className="whitespace-pre-wrap break-words">{message.content}</p>
        {onRetry && <button type="button" onClick={onRetry} className="mt-2 text-xs font-bold underline">Try again</button>}
        {kind === 'reply' && (
          <div className="chat-meta">
            {SOURCE[message.mode] && <span className="chat-source" data-mode={message.mode}>{SOURCE[message.mode]}</span>}
            {tools.length > 0 && <span title={`Data read: ${tools.join(', ')}`}>Used your HRMS data</span>}
            <CopyButton text={message.content} />
          </div>
        )}
      </div>
    </div>
  )
}
