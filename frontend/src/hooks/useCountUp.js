import { useEffect, useState } from 'react'
import { prefersReducedMotion } from '../utils/motion.js'

/** Counts from zero to `target` once, easing out. */
export function useCountUp(target, duration = 900) {
  const [still] = useState(prefersReducedMotion)
  const [value, setValue] = useState(0)

  useEffect(() => {
    if (still) return undefined
    let frame
    const started = performance.now()
    const tick = (now) => {
      const progress = Math.min(1, Math.max(0, (now - started) / duration))
      setValue(Math.round(target * (1 - (1 - progress) ** 3)))
      if (progress < 1) frame = requestAnimationFrame(tick)
    }
    frame = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frame)
  }, [target, duration, still])

  return still ? target : value
}
