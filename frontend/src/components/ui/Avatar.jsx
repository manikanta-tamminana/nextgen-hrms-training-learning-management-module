const GRADIENTS = [
  'from-brand-500 to-brand-900',
  'from-accent-400 to-orange-600',
  'from-emerald-500 to-teal-700',
  'from-violet-500 to-indigo-700',
  'from-rose-400 to-pink-700',
]
const SIZES = { sm: 'size-8 text-xs', md: 'size-9 text-sm', lg: 'size-16 text-xl' }

/** Initials on a colour that stays the same for the same name. Decorative: the name is shown beside it. */
export default function Avatar({ name = '?', size = 'md' }) {
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('')
  const index = [...name].reduce((sum, char) => sum + char.charCodeAt(0), 0) % GRADIENTS.length
  return (
    <span aria-hidden className={`inline-flex shrink-0 items-center justify-center rounded-full bg-gradient-to-br font-bold text-white shadow-sm ring-2 ring-white ${GRADIENTS[index]} ${SIZES[size]}`}>
      {initials}
    </span>
  )
}
