import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Bot, CornerDownLeft, Plus, Search } from 'lucide-react'
import { openAssistant } from '../utils/motion.js'

/**
 * Keyboard quick search: jump to a page, start a record, open the assistant or
 * search records for whatever was typed.
 */
export default function CommandPalette({ pages, onClose }) {
  const navigate = useNavigate()
  const dialog = useRef(null)
  const [query, setQuery] = useState('')
  const [highlight, setHighlight] = useState(0)

  useEffect(() => {
    const element = dialog.current
    if (!element.open) element.showModal()
    return () => element.close()
  }, [])

  const text = query.trim()
  const commands = [
    ...pages.map(({ to, label, icon }) => ({ id: to, label, icon, hint: 'Go to', run: () => navigate(to) })),
    { id: 'new', label: 'New training record', icon: Plus, hint: 'Action', run: () => navigate('/records/new') },
    { id: 'assistant', label: 'Chat with the assistant', icon: Bot, hint: 'Action', run: openAssistant },
  ].filter((command) => command.label.toLowerCase().includes(text.toLowerCase()))
  if (text) {
    commands.push({
      id: 'search', label: `Find records matching “${text}”`, icon: Search, hint: 'Search',
      run: () => navigate(`/records?q=${encodeURIComponent(text)}`),
    })
  }
  const selected = Math.min(highlight, commands.length - 1)

  const run = (command) => {
    onClose()
    command.run()
  }

  const onKeyDown = (event) => {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      const step = event.key === 'ArrowDown' ? 1 : -1
      setHighlight((selected + step + commands.length) % commands.length)
    } else if (event.key === 'Enter' && commands[selected]) {
      event.preventDefault()
      run(commands[selected])
    }
  }

  return (
    <dialog
      ref={dialog} aria-label="Quick search"
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      onClick={(event) => event.target === dialog.current && onClose()}
      className="mt-[12vh] w-[min(36rem,calc(100vw-2rem))] overflow-hidden rounded-3xl border border-edge bg-surface p-0 text-ink shadow-2xl"
    >
      <div className="flex items-center gap-3 border-b border-line px-4">
        <Search aria-hidden className="size-5 text-primary" />
        <input
          autoFocus value={query} placeholder="Type a page, action or search…" aria-label="Quick search"
          role="combobox" aria-expanded="true" aria-controls="quick-results" aria-activedescendant={commands[selected] && `quick-${commands[selected].id}`}
          onChange={(event) => {
            setQuery(event.target.value)
            setHighlight(0)
          }}
          onKeyDown={onKeyDown}
          className="min-w-0 grow bg-transparent py-4 text-base outline-none"
        />
        <kbd className="rounded border border-control bg-raised px-1.5 py-0.5 text-xs text-muted">Esc</kbd>
      </div>
      <ul id="quick-results" role="listbox" aria-label="Results" className="max-h-80 overflow-y-auto p-2">
        {commands.map(({ id, label, icon: Icon, hint }, index) => (
          <li key={id} id={`quick-${id}`} role="option" aria-selected={index === selected}>
            <button
              type="button" tabIndex={-1} onPointerMove={() => setHighlight(index)} onClick={() => run(commands[index])}
              className={`flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left text-sm transition-colors ${index === selected ? 'bg-primary text-on-primary' : ''}`}
            >
              <Icon aria-hidden className="size-4" />
              <span className="grow font-medium">{label}</span>
              <span className="text-xs opacity-60">{hint}</span>
              <CornerDownLeft aria-hidden className={`size-3.5 ${index === selected ? '' : 'invisible'}`} />
            </button>
          </li>
        ))}
      </ul>
    </dialog>
  )
}
