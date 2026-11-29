/** Five steps: filled up to the current level; a dashed outline shows what is still required. */
export default function LevelMeter({ current, required }) {
  const label = required ? `Current level ${current} of 5, required ${required}` : `Current level ${current} of 5`
  return (
    <div role="img" aria-label={label} className="flex gap-1">
      {[1, 2, 3, 4, 5].map((step) => (
        <span
          key={step}
          className={`h-2.5 grow rounded-full transition-colors duration-500 ${
            step <= current
              ? 'bg-series'
              : step <= (required ?? 0) ? 'border border-dashed border-brand-500 bg-brand-50' : 'bg-canvas'
          }`}
        />
      ))}
    </div>
  )
}
