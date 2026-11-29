/** Treats environments without matchMedia (tests) as preferring no motion. */
export function prefersReducedMotion() {
  return window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? true
}

/** CSS variable used to stagger entrance animations. */
export function delay(milliseconds) {
  return { '--delay': `${milliseconds}ms` }
}

export const OPEN_ASSISTANT_EVENT = 'hrms:open-assistant'

export function openAssistant() {
  window.dispatchEvent(new Event(OPEN_ASSISTANT_EVENT))
}
