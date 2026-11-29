import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { tokenStore } from '../api/client.js'
import { json, mockServer } from './server.js'

const EMPLOYEE = { employeeId: 'E-1', name: 'Asha', role: 'USER', departmentId: 1, department: 'Agriculture' }
const OFFICER = { ...EMPLOYEE, employeeId: 'A-1', name: 'Officer', role: 'ADMIN' }

const SUMMARY = {
  organisationWide: false, totalRecords: 0, expiringSoon: 0, activeEmployees: null, pendingRegistrations: null, activeModules: 8,
  byStatus: { IN_PROGRESS: 0, UNDER_REVIEW: 0, COMPLETED: 0, REJECTED: 0, EXPIRED: 0 },
  byDepartment: [], byType: [], topModules: [], monthlySubmissions: [{ name: '2026-01', total: 0 }], recentRecords: [],
}

const RECORD = {
  id: 7, employeeId: 'E-1', employeeName: 'Asha', department: 'Agriculture', moduleId: 1, moduleName: 'Cyber Security',
  trainingType: 'Refresher', instructorId: 1, instructorName: 'Cell', status: 'COMPLETED', approvalStatus: 'WAITING',
  displayStatus: 'UNDER_REVIEW', issueDate: '2026-01-02', expiryDate: null, certificateNumber: 'C-1', remarks: null,
  adminRemarks: null, reviewedBy: null, reviewedAt: null, hasCertificate: true, fileName: 'c.pdf', createdAt: '2026-01-02T10:00:00', version: 3,
}

const CATALOG = {
  'GET /api/training-modules': [{ id: 1, name: 'Cyber Security', type: 'Refresher', typeId: 1, active: true }],
  'GET /api/instructors': [{ id: 1, name: 'Cell', organization: null, active: true }],
  'GET /api/departments': [{ id: 1, name: 'Agriculture' }],
}

function open(path) {
  return render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
}

function signedInAs(user, routes = {}) {
  tokenStore.set('token')
  return mockServer({ 'GET /api/auth/me': user, 'GET /api/dashboard': SUMMARY, ...routes })
}

describe('signing in', () => {
  it('sends anonymous visitors to the sign-in page', async () => {
    mockServer({})
    open('/records')
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeInTheDocument()
  })

  it('shows the server message when sign-in fails', async () => {
    mockServer({ 'POST /api/auth/login': () => json({ detail: 'Invalid employee ID or password' }, 401) })
    const user = userEvent.setup()
    open('/login')
    await user.type(screen.getByLabelText(/Employee ID/), 'E-1')
    await user.type(screen.getByLabelText(/^Password/), 'nope-nope')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid employee ID or password')
    expect(tokenStore.get()).toBeNull()
  })

  it('stores the token, opens the dashboard and attaches the token afterwards', async () => {
    const requests = mockServer({
      'POST /api/auth/login': { token: 'abc', user: EMPLOYEE },
      'GET /api/dashboard': SUMMARY,
    })
    const user = userEvent.setup()
    open('/login')
    await user.type(screen.getByLabelText(/Employee ID/), 'E-1')
    await user.type(screen.getByLabelText(/^Password/), 'Correct-Horse-1')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument()
    expect(await screen.findByText('My records')).toBeInTheDocument()
    expect(tokenStore.get()).toBe('abc')
    expect(requests.find((r) => r.path === '/api/dashboard').headers.Authorization).toBe('Bearer abc')
  })

  it('returns to sign-in when the session has ended', async () => {
    tokenStore.set('old')
    mockServer({ 'GET /api/auth/me': () => json({ detail: 'Sign in to continue' }, 401) })
    open('/')
    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeInTheDocument()
    expect(tokenStore.get()).toBeNull()
  })
})

describe('role based screens', () => {
  it('hides administrator navigation and pages from employees', async () => {
    signedInAs(EMPLOYEE)
    open('/employees')
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Review queue' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Employees' })).not.toBeInTheDocument()
  })

  it('shows them to reporting officers', async () => {
    signedInAs(OFFICER)
    open('/')
    const navigation = await screen.findByRole('navigation', { name: 'Main' })
    expect(within(navigation).getByRole('link', { name: 'Review queue' })).toBeInTheDocument()
    expect(within(navigation).getByRole('link', { name: 'Employees' })).toBeInTheDocument()
  })

  it('offers review to an officer, and requires remarks to reject', async () => {
    const requests = signedInAs(OFFICER, { 'GET /api/training-records/7': RECORD })
    const user = userEvent.setup()
    open('/records/7')
    await user.click(await screen.findByRole('button', { name: 'Mark invalid' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Explain why')
    expect(requests.some((r) => r.method === 'POST')).toBe(false)
    expect(screen.queryByRole('button', { name: 'Delete' })).not.toBeInTheDocument()
  })

  it('quotes the version it reviewed, and reloads when the record has changed', async () => {
    let loads = 0
    const requests = signedInAs(OFFICER, {
      'GET /api/training-records/7': () => {
        loads += 1
        return json(loads === 1 ? RECORD : { ...RECORD, version: 4, fileName: 'replaced.pdf' })
      },
      'POST /api/training-records/7/review': () => json({ detail: 'This record changed after you opened it.' }, 409),
    })
    const user = userEvent.setup()
    open('/records/7')
    await user.click(await screen.findByRole('button', { name: 'Approve' }))
    expect(await screen.findByRole('button', { name: 'replaced.pdf' })).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent('changed after you opened it')
    expect(JSON.parse(requests.find((r) => r.method === 'POST').body).version).toBe(3)
  })

  it('lets the owner delete only after confirming', async () => {
    const requests = signedInAs(EMPLOYEE, {
      ...CATALOG,
      'GET /api/training-records/7': RECORD,
      'DELETE /api/training-records/7': () => json(null, 204),
      'GET /api/training-records': { items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 },
    })
    const user = userEvent.setup()
    open('/records/7')
    await user.click(await screen.findByRole('button', { name: 'Delete' }))
    expect(requests.some((r) => r.method === 'DELETE')).toBe(false)
    await user.click(screen.getByRole('button', { name: 'Delete record' }))
    expect(await screen.findByText('No training records found')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Approve' })).not.toBeInTheDocument()
  })
})

describe('training records', () => {
  it('shows loading failures with a retry button', async () => {
    let attempts = 0
    signedInAs(EMPLOYEE, {
      ...CATALOG,
      'GET /api/training-records': () => {
        attempts += 1
        return attempts === 1
          ? json({ detail: 'Database unavailable' }, 500)
          : json({ items: [RECORD], page: 0, size: 10, totalElements: 1, totalPages: 1 })
      },
    })
    const user = userEvent.setup()
    open('/records')
    expect(await screen.findByText('Database unavailable')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByRole('cell', { name: /Cyber Security/ })).toBeInTheDocument()
  })

  it('sends filters to the server', async () => {
    const requests = signedInAs(EMPLOYEE, {
      ...CATALOG,
      'GET /api/training-records': { items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 },
    })
    const user = userEvent.setup()
    open('/records')
    await user.selectOptions(await screen.findByLabelText('Filter by status'), 'REJECTED')
    expect(await screen.findByText('Nothing matches these filters')).toBeInTheDocument()
    expect(requests.at(-1).query.get('status')).toBe('REJECTED')
  })

  it('validates a completed record before sending it', async () => {
    const requests = signedInAs(EMPLOYEE, CATALOG)
    const user = userEvent.setup()
    open('/records/new')
    await user.selectOptions(await screen.findByLabelText(/Status/), 'COMPLETED')
    await user.click(screen.getByRole('button', { name: 'Save record' }))
    expect(screen.getByText('Select a training module')).toBeInTheDocument()
    expect(screen.getByText('Certificate number is required')).toBeInTheDocument()
    expect(screen.getByText('Attach the certificate file')).toBeInTheDocument()
    expect(requests.some((r) => r.method === 'POST')).toBe(false)
  })

  it('saves training in progress as a multipart request', async () => {
    const requests = signedInAs(EMPLOYEE, {
      ...CATALOG,
      'POST /api/training-records': () => json(RECORD, 201),
      'GET /api/training-records/7': RECORD,
    })
    const user = userEvent.setup()
    open('/records/new')
    await user.selectOptions(await screen.findByLabelText(/Training module/), '1')
    await user.selectOptions(screen.getByLabelText(/Instructor/), '1')
    await user.selectOptions(screen.getByLabelText(/Status/), 'IN_PROGRESS')
    await user.click(screen.getByRole('button', { name: 'Save record' }))
    expect(await screen.findByRole('heading', { name: 'Training record #7' })).toBeInTheDocument()
    const body = requests.find((r) => r.method === 'POST').body
    expect(body).toBeInstanceOf(FormData)
    expect(body.has('certificateFile')).toBe(false)
    expect(body.has('data')).toBe(true)
  })
})

describe('assistant', () => {
  it('says when no AI model is connected, answers, and keeps context', async () => {
    const requests = signedInAs(EMPLOYEE, {
      'GET /api/assistant/status': { mode: 'offline', model: null },
      'POST /api/assistant/chat': { reply: '<b>0</b> records', mode: 'offline', notice: null, toolsUsed: [] },
    })
    const user = userEvent.setup()
    open('/')
    await user.click(await screen.findByRole('button', { name: /Ask the assistant/ }))
    expect(await screen.findByText('Basic mode: no AI model connected')).toBeInTheDocument()

    const box = screen.getByLabelText('Message the assistant')
    await user.type(box, 'How many records?{Enter}')
    // Markup in a reply is shown as text, not interpreted.
    expect(await screen.findByText('<b>0</b> records')).toBeInTheDocument()
    await user.type(box, 'And modules?{Enter}')
    await screen.findAllByText('<b>0</b> records')
    const second = JSON.parse(requests.filter((r) => r.method === 'POST')[1].body)
    expect(second.history).toEqual([
      { role: 'user', content: 'How many records?' },
      { role: 'assistant', content: '<b>0</b> records' },
    ])
  })

  it('shows errors, allows a retry and leaves failures out of the history', async () => {
    let calls = 0
    const requests = signedInAs(EMPLOYEE, {
      'GET /api/assistant/status': { mode: 'ai', model: 'claude-opus-5-5' },
      'POST /api/assistant/chat': () => {
        calls += 1
        return calls === 1 ? json({ detail: 'Too many attempts' }, 429) : json({ reply: 'Done', toolsUsed: [] })
      },
    })
    const user = userEvent.setup()
    open('/')
    await user.click(await screen.findByRole('button', { name: /Ask the assistant/ }))
    await user.type(screen.getByLabelText('Message the assistant'), 'Hello{Enter}')
    expect(await screen.findByText('Too many attempts')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('Done')).toBeInTheDocument()
    expect(JSON.parse(requests.filter((r) => r.method === 'POST')[1].body).history).toEqual([])
    expect(screen.queryByText('Too many attempts')).not.toBeInTheDocument()
  })
})
