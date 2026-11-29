import { BadgeCheck, Bot, UploadCloud } from 'lucide-react'
import { delay } from '../utils/motion.js'

const HIGHLIGHTS = [
  { icon: UploadCloud, title: 'Upload certificates', text: 'PDF or image, safely stored.' },
  { icon: BadgeCheck, title: 'Get them verified', text: 'Follow every review decision.' },
  { icon: Bot, title: 'Ask the assistant', text: 'Answers about your training.' },
]

/** Moves the soft light on the brand panel under the pointer. */
function followPointer(event) {
  const box = event.currentTarget.getBoundingClientRect()
  event.currentTarget.style.setProperty('--mx', `${event.clientX - box.left}px`)
  event.currentTarget.style.setProperty('--my', `${event.clientY - box.top}px`)
}

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <div className="grid min-h-screen lg:grid-cols-[1.1fr_1fr]">
      <aside onPointerMove={followPointer} className="relative hidden overflow-hidden bg-gradient-to-br from-brand-950 via-brand-900 to-brand-700 p-10 text-white lg:flex lg:flex-col lg:justify-between xl:p-14">
        <div aria-hidden className="grid-pattern absolute inset-0" />
        <div aria-hidden className="animate-drift absolute -left-24 top-1/4 size-96 rounded-full bg-accent-400/25 blur-3xl" />
        <div aria-hidden className="animate-drift absolute -right-20 -top-16 size-80 rounded-full bg-brand-500/40 blur-3xl" style={delay(-6000)} />
        <div aria-hidden className="animate-drift absolute -bottom-24 right-1/4 size-80 rounded-full bg-emerald-400/15 blur-3xl" style={delay(-11000)} />
        <div aria-hidden className="spotlight pointer-events-none absolute inset-0" />

        <p className="animate-rise relative text-sm font-bold tracking-wide">NextGen HRMS</p>

        <div className="relative flex flex-col items-center text-center">
          <div className="animate-pop relative mb-8">
            <span aria-hidden className="animate-ping-soft absolute inset-3 rounded-[2rem] bg-accent-400/30" />
            <div className="animate-float relative rounded-[2rem] bg-white p-5 shadow-2xl ring-4 ring-white/15">
              <img src="/emblem.png" alt="Government of Tripura emblem" className="size-36 object-contain mix-blend-multiply xl:size-44" />
            </div>
          </div>
          <p className="animate-rise text-4xl font-extrabold leading-tight tracking-tight xl:text-5xl" style={delay(120)}>
            Training &amp;{' '}
            <span className="bg-gradient-to-r from-accent-300 via-accent-400 to-orange-400 bg-clip-text text-transparent">Learning</span>
            <br />Management
          </p>
          <p className="animate-rise mt-4 max-w-md text-base text-white/75" style={delay(220)}>
            Record training, upload certificates and follow every submission from in progress to approved.
          </p>
        </div>

        <ul className="relative grid grid-cols-3 gap-3">
          {HIGHLIGHTS.map(({ icon: Icon, title: name, text }, index) => (
            <li key={name} className="animate-rise group rounded-2xl border border-white/10 bg-white/[0.07] p-4 backdrop-blur transition-all duration-300 hover:-translate-y-1.5 hover:border-accent-400/50 hover:bg-white/[0.12]" style={delay(320 + index * 110)}>
              <span className="flex size-9 items-center justify-center rounded-xl bg-accent-400/20 text-accent-300 transition-transform duration-300 group-hover:-rotate-6 group-hover:scale-110">
                <Icon aria-hidden className="size-5" />
              </span>
              <p className="mt-3 text-sm font-bold">{name}</p>
              <p className="mt-1 text-xs text-white/60">{text}</p>
            </li>
          ))}
        </ul>
      </aside>

      <main className="relative flex flex-col items-center justify-center overflow-hidden p-5 sm:p-8">
        <div aria-hidden className="animate-drift absolute -right-24 -top-24 size-72 rounded-full bg-brand-300/25 blur-3xl" />
        <div aria-hidden className="animate-drift absolute -bottom-28 -left-20 size-72 rounded-full bg-accent-300/25 blur-3xl" style={delay(-8000)} />
        <div className="relative w-full max-w-md">
          <div className="animate-pop mx-auto mb-5 w-fit rounded-3xl bg-white p-3 shadow-card lg:hidden">
            <img src="/emblem.png" alt="Government of Tripura emblem" className="size-24 object-contain mix-blend-multiply" />
          </div>
          <div className="animate-rise rounded-3xl border border-white bg-white/85 p-6 shadow-lift backdrop-blur-xl sm:p-8" style={delay(80)}>
            <span aria-hidden className="mb-5 block h-1.5 w-12 rounded-full bg-gradient-to-r from-accent-400 to-accent-300" />
            <h1 className="text-3xl font-extrabold tracking-tight">{title}</h1>
            <p className="mt-1.5 text-sm text-muted">{subtitle}</p>
            <div className="mt-6">{children}</div>
          </div>
          {footer && <p className="animate-fade mt-6 text-center text-sm text-muted" style={delay(350)}>{footer}</p>}
          <p className="mt-3 text-center text-xs text-muted/70">HRMS internship project</p>
        </div>
      </main>
    </div>
  )
}
