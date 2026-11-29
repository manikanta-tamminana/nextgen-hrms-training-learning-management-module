import { describe, expect, it, vi } from 'vitest'
import { request, SESSION_ENDED_EVENT, tokenStore } from '../api/client.js'
import { fileError, passwordError, recordErrors } from '../utils/validation.js'
import { formatDate } from '../utils/format.js'
import { json, mockServer } from './server.js'

describe('validation', () => {
  it('applies the password rules', () => {
    expect(passwordError('short')).toMatch(/8 to 72/)
    expect(passwordError('é'.repeat(37))).toMatch(/8 to 72/)
    expect(passwordError('EMP-00001', 'emp-00001')).toMatch(/not blank or equal/)
    expect(passwordError('long enough', 'E-1')).toBeNull()
  })

  it('checks certificate files', () => {
    expect(fileError(null)).toBeTruthy()
    expect(fileError({ name: 'a.docx', size: 10 })).toMatch(/Only PDF/)
    expect(fileError({ name: 'a.pdf', size: 0 })).toMatch(/empty/)
    expect(fileError({ name: 'a.pdf', size: 6 * 1024 * 1024 })).toMatch(/5 MB/)
    expect(fileError({ name: 'a.JPEG', size: 10 })).toBeNull()
  })

  it('checks dates', () => {
    expect(recordErrors({ issueDate: '2999-01-01' }, {}).issueDate).toMatch(/future/)
    expect(recordErrors({ issueDate: '2025-05-02', expiryDate: '2025-05-01' }, {}).expiryDate).toBeTruthy()
    expect(recordErrors({ issueDate: '2025-05-02', expiryDate: '2026-05-02' }, {})).toEqual({})
  })

  it('formats dates without shifting the day', () => {
    expect(formatDate('2026-01-12')).toMatch(/12 Jan 2026/)
    expect(formatDate(null)).toBe('—')
  })
})

describe('api client', () => {
  it('turns problem responses into errors with field messages', async () => {
    mockServer({ 'POST /api/x': () => json({ detail: 'Bad', errors: { name: 'Required' } }, 400) })
    await expect(request('/x', { method: 'POST', body: {} })).rejects.toMatchObject({
      status: 400, message: 'Bad', fieldErrors: { name: 'Required' },
    })
  })

  it('leaves empty filters out of the address', async () => {
    const requests = mockServer({ 'GET /api/x': {} })
    await request('/x', { query: { a: '', b: null, c: 0, d: 'q r' } })
    expect([...requests[0].query.keys()]).toEqual(['c', 'd'])
  })

  it('ends the session on 401 only when a token was sent', async () => {
    mockServer({ 'GET /api/x': () => json({}, 401) })
    const ended = vi.fn()
    window.addEventListener(SESSION_ENDED_EVENT, ended)
    await expect(request('/x')).rejects.toMatchObject({ status: 401 })
    expect(ended).not.toHaveBeenCalled()
    tokenStore.set('t')
    await expect(request('/x')).rejects.toMatchObject({ status: 401 })
    expect(ended).toHaveBeenCalledTimes(1)
    expect(tokenStore.get()).toBeNull()
    window.removeEventListener(SESSION_ENDED_EVENT, ended)
  })

  it('explains network failures', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('failed')))
    await expect(request('/x')).rejects.toMatchObject({ status: 0, message: expect.stringMatching(/Cannot reach/) })
  })
})
