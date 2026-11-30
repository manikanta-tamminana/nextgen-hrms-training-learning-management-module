import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { earliestDueDate, latestIssueDate, todayIso } from '../utils/format.js'
import { recordErrors } from '../utils/validation.js'

/** Pretends the browser is in one time zone at one moment. */
function browserAt(zone, instant) {
  vi.stubEnv('TZ', zone)
  vi.setSystemTime(new Date(instant))
}

describe('dates when the browser and the organisation are on different days', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllEnvs()
  })

  it('accepts the organisation’s today from a browser that is still on yesterday', () => {
    // 21:21 UTC on 29 November is already 30 November in India.
    browserAt('UTC', '2026-11-29T21:21:00Z')

    expect(todayIso()).toBe('2026-11-29')
    expect(recordErrors({ issueDate: '2026-11-30' }, {}).issueDate).toBeUndefined()
  })

  it('still refuses a date two days ahead', () => {
    browserAt('UTC', '2026-11-29T21:21:00Z')

    expect(latestIssueDate()).toBe('2026-11-30')
    expect(recordErrors({ issueDate: '2026-12-01' }, {}).issueDate).toMatch(/future/)
  })

  it('offers the organisation’s today as a due date to a browser that is already on tomorrow', () => {
    // 15:00 UTC on 29 November: 30 November in Auckland, still 29 November in India.
    browserAt('Pacific/Auckland', '2026-11-29T15:00:00Z')

    expect(todayIso()).toBe('2026-11-30')
    expect(earliestDueDate()).toBe('2026-11-29')
  })

  it('moves correctly across the end of a month and a year', () => {
    browserAt('UTC', '2026-12-31T20:00:00Z')
    expect(latestIssueDate()).toBe('2027-01-01')

    browserAt('UTC', '2027-03-01T08:00:00Z')
    expect(earliestDueDate()).toBe('2027-02-28')
  })
})
