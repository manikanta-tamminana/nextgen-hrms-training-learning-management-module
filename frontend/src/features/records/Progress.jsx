import { Check, FileCheck2, Gavel, PlusCircle, X } from 'lucide-react'
import { formatDate } from '../../utils/format.js'
import { delay } from '../../utils/motion.js'

const STATES = {
  done: { circle: 'border-primary bg-primary text-on-primary', icon: Check },
  failed: { circle: 'border-danger bg-danger text-on-primary', icon: X },
  current: { circle: 'border-primary bg-surface text-primary' },
  waiting: { circle: 'border-control bg-surface text-muted' },
}

function steps(record) {
  const submitted = record.status === 'COMPLETED'
  const rejected = record.displayStatus === 'REJECTED'
  const decided = submitted && record.approvalStatus !== 'WAITING'
  return [
    { title: 'Added', note: formatDate(record.createdAt), state: 'done', icon: PlusCircle },
    {
      title: 'Certificate', icon: FileCheck2,
      note: submitted ? (record.certificateNumber ?? 'Submitted') : 'Not submitted yet',
      state: submitted ? 'done' : 'current',
    },
    {
      title: 'Decision', icon: Gavel,
      note: !decided ? (submitted ? 'With a reporting officer' : 'After submission') : rejected ? 'Correction needed' : 'Verified',
      state: !decided ? (submitted ? 'current' : 'waiting') : rejected ? 'failed' : 'done',
    },
  ]
}

/** Where a record is on its way from added to verified. */
export default function Progress({ record }) {
  return (
    <ol aria-label="Progress" className="animate-rise mb-5 grid grid-cols-3 rounded-card border border-edge bg-surface p-5">
      {steps(record).map((step, index, all) => {
        const look = STATES[step.state]
        const Icon = look.icon ?? step.icon
        return (
          <li key={step.title} aria-current={step.state === 'current' ? 'step' : undefined} className="relative flex flex-col items-center px-1 text-center">
            {index > 0 && (
              <span aria-hidden className="absolute right-1/2 top-5 h-1 w-full bg-raised">
                {all[index - 1].state === 'done' && <span className="animate-grow-x block h-full bg-primary" style={delay(index * 250)} />}
              </span>
            )}
            <span className={`animate-pop relative z-10 flex size-11 items-center justify-center rounded-full border-2 ${look.circle}`} style={delay(index * 180)}>
              <Icon aria-hidden className="size-5" />
            </span>
            <span className="mt-2 text-sm font-semibold">{step.title}</span>
            <span className="mt-0.5 max-w-full break-words text-xs text-muted">{step.note}</span>
          </li>
        )
      })}
    </ol>
  )
}
