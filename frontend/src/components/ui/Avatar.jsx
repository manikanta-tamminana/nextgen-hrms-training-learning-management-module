const FILLS = [
  'bg-primary text-on-primary',
  'bg-accent text-on-primary',
  'bg-raised text-primary',
  'bg-raised text-success',
  'bg-raised text-info',
]
const SIZES = { sm: 'size-8 rounded-lg text-xs', md: 'size-10 rounded-xl text-sm', lg: 'size-16 rounded-2xl text-xl' }

/** Initials on a colour that stays the same for the same name. Decorative: the name is shown beside it. */
export default function Avatar({ name = '?', size = 'md' }) {
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('')
  const index = [...name].reduce((sum, char) => sum + char.charCodeAt(0), 0) % FILLS.length
  return (
    <span aria-hidden className={`inline-flex shrink-0 items-center justify-center font-semibold ${FILLS[index]} ${SIZES[size]}`}>
      {initials}
    </span>
  )
}
