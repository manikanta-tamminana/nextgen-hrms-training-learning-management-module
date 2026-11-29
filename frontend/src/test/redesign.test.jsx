import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { tokenStore } from '../api/client.js'
import { complianceInsights, gapInsights, trainingInsights } from '../features/analytics/insights.js'
import { json, mockServer } from './server.js'

const EMPLOYEE = { employeeId: 'E-1', name: 'Asha', role: 'USER', department: 'Agriculture' }
const OFFICER = { employeeId: 'A-1', name: 'Officer', role: 'ADMIN', department: 'Agriculture' }

const SUMMARY = {
  organisationWide: true, totalRecords: 20, expiringSoon: 2, activeEmployees: 9, pendingRegistrations: 3, activeModules: 4,
  byStatus: { IN_PROGRESS: 5, UNDER_REVIEW: 4, COMPLETED: 10, REJECTED: 1, EXPIRED: 0 },
  byDepartment: [], byType: [], topModules: [],
  monthlySubmissions: [{ name: '2026-10', total: 4 }, { name: '2026-11', total: 7 }], recentRecords: [],
}
const COMPLIANCE = {
  assignments: 8, completed: 2, mandatoryAssignments: 4, mandatoryCompleted: 1, employeesWithMandatory: 4,
  employeesCompliant: 1, overdue: 1, byModule: [], byDepartment: [], overdueList: [],
}
const GAPS = {
  totals: { employees: 4, employeesScored: 2, employeesWithoutRequirements: 2, averageScore: 40, coverage: null },
  departments: [{ departmentId: 3, department: 'Finance', employees: 4, employeesScored: 2, employeesWithoutRequirements: 2, averageScore: 40, coverage: null }],
  skills: [{ skillId: 1, skill: 'Cyber Security', category: null, employeesRequired: 2, employeesBelow: 1, employeesUnassessed: 1, gapPoints: 4, coverage: 50 }],
  employees: [{ employeeId: 'E-1', name: 'Asha', department: 'Finance', jobRole: 'Clerk', score: 40, gapPoints: 4, skillsBelow: 1, coverage: null }],
}
const PLAN = {
  employeeId: 'E-1', name: 'Asha',
  items: [{
    moduleId: 2, module: 'Privacy', trainingType: 'Refresher', mandatory: true, dueDate: '2026-01-10', status: 'NOT_STARTED',
    enrollmentId: null, selfChosen: false, assignedBy: null, recordId: null, expiredOn: null,
  }],
}

function open(path, user, routes = {}) {
  tokenStore.set('token')
  const requests = mockServer({ 'GET /api/auth/me': user, 'GET /api/dashboard': SUMMARY, ...routes })
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
  return requests
}

afterEach(() => window.localStorage?.clear())

describe('forgot password', () => {
  it('is reachable from sign-in, explains the officer reset and sends nothing', async () => {
    const requests = mockServer({})
    const user = userEvent.setup()
    render(<MemoryRouter initialEntries={['/login']}><App /></MemoryRouter>)
    await user.click(await screen.findByRole('link', { name: 'Forgot password?' }))
    expect(screen.getByRole('heading', { name: 'Forgot password?' })).toBeInTheDocument()
    expect(screen.getByText(/The officer sets a new login/)).toBeInTheDocument()
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: 'Return to sign in' }))
    expect(screen.getByRole('heading', { name: 'Sign in' })).toBeInTheDocument()
    expect(requests).toHaveLength(0)
  })
})

describe('sidebar', () => {
  it('shows counts from the dashboard response without asking again', async () => {
    const requests = open('/', OFFICER)
    const nav = await screen.findByRole('navigation', { name: 'Main' })
    const review = within(nav).getByRole('link', { name: 'Review queue' })
    await waitFor(() => expect(review).toHaveAccessibleDescription('4 waiting for review'))
    expect(within(nav).getByRole('link', { name: 'Employees' })).toHaveAccessibleDescription('3 registrations to approve')
    expect(requests.filter((r) => r.path === '/api/dashboard')).toHaveLength(1)
  })

  it('collapses, keeping every link named', async () => {
    open('/', OFFICER)
    const user = userEvent.setup()
    const toggle = await screen.findByRole('button', { name: 'Collapse sidebar' })
    await user.click(toggle)
    expect(screen.getByRole('button', { name: 'Expand sidebar' })).toHaveAttribute('aria-expanded', 'false')
    expect(screen.getByRole('link', { name: 'Training catalog' })).toBeInTheDocument()
  })

  it('opens as a dialog on small screens and closes after choosing a page', async () => {
    open('/', EMPLOYEE, { 'GET /api/training-modules': [] })
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Open menu' }))
    const menu = screen.getByRole('dialog', { name: 'Menu' })
    expect(within(menu).queryByRole('link', { name: 'Analytics' })).not.toBeInTheDocument()
    await user.click(within(menu).getByRole('link', { name: 'Help' }))
    expect(screen.queryByRole('dialog', { name: 'Menu' })).not.toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Help' })).toBeInTheDocument()
  })
})

describe('employee dashboard', () => {
  it('shows the next assigned course with a link that starts its record', async () => {
    open('/', EMPLOYEE, { 'GET /api/employees/E-1/training-plan': PLAN })
    expect(await screen.findByRole('link', { name: 'Add a record' })).toHaveAttribute('href', '/records/new?moduleId=2')
  })

  it('keeps the rest of the page when the training plan cannot be loaded', async () => {
    open('/', EMPLOYEE, { 'GET /api/employees/E-1/training-plan': () => json({ detail: 'Plan unavailable' }, 500) })
    expect((await screen.findAllByText(/Plan unavailable/)).length).toBeGreaterThan(0)
    expect(screen.getByText('My records')).toBeInTheDocument()
  })
})

describe('analytics', () => {
  const routes = {
    'GET /api/training-compliance': COMPLIANCE, 'GET /api/skill-gaps': GAPS,
    'GET /api/departments': [{ id: 3, name: 'Finance' }], 'GET /api/job-roles': [],
  }

  it('is not available to employees', async () => {
    open('/analytics', EMPLOYEE)
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Analytics' })).not.toBeInTheDocument()
  })

  it('labels insights as rule-based and filters skill gaps on the server', async () => {
    const requests = open('/analytics', OFFICER, routes)
    const user = userEvent.setup()
    expect(await screen.findByText('Rule-based')).toBeInTheDocument()
    expect(await screen.findByText(/Finance has the largest average skill gap score, 40%/)).toBeInTheDocument()
    await screen.findByRole('option', { name: 'Finance' })
    await user.selectOptions(screen.getByLabelText('Skill gaps for department'), '3')
    await waitFor(() => expect(requests.some((r) => r.path === '/api/skill-gaps' && r.query.get('departmentId') === '3')).toBe(true))
  })

  it('writes only sentences that the figures support', () => {
    const empty = { ...SUMMARY, totalRecords: 0, expiringSoon: 0, monthlySubmissions: [], byStatus: { ...SUMMARY.byStatus, UNDER_REVIEW: 0 } }
    expect(trainingInsights(empty, String)).toEqual([])
    expect(complianceInsights({ ...COMPLIANCE, mandatoryAssignments: 0, overdue: 0 })).toEqual([])
    expect(gapInsights({ departments: [], skills: [] })).toEqual([])
    expect(trainingInsights(SUMMARY, String)[0]).toBe('7 records added in 2026-11, 3 more than the month before.')
  })
})

describe('assistant answers', () => {
  it('says whether an answer came from rules or from AI, and copies it', async () => {
    const user = userEvent.setup()
    open('/', EMPLOYEE, {
      'GET /api/assistant/status': { mode: 'offline', model: null },
      'POST /api/assistant/chat': { reply: 'You have 2 records.', mode: 'offline', notice: null, toolsUsed: ['count_records'] },
    })
    await user.click(await screen.findByRole('button', { name: /Ask the assistant/ }))
    await user.type(screen.getByLabelText('Message the assistant'), 'How many?{Enter}')
    expect(await screen.findByText('Rule-based answer')).toBeInTheDocument()
    expect(screen.queryByText('AI answer')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Copy' }))
    expect(await screen.findByText('Copied')).toBeInTheDocument()
    expect(await navigator.clipboard.readText()).toBe('You have 2 records.')
  })
})

describe('assistant test mode', () => {
  it('never presents a test stand-in as AI', async () => {
    const user = userEvent.setup()
    open('/', EMPLOYEE, {
      'GET /api/assistant/status': { mode: 'mock', model: 'mock-1' },
      'POST /api/assistant/chat': { reply: 'Placeholder.', mode: 'mock', notice: null, toolsUsed: [] },
    })
    await user.click(await screen.findByRole('button', { name: /Ask the assistant/ }))
    await user.type(screen.getByLabelText('Message the assistant'), 'Hi{Enter}')
    await screen.findByText('Placeholder.')
    expect(screen.getAllByText('Test stand-in (not AI)')).toHaveLength(2)
    expect(screen.queryByText(/AI model:|AI answer/)).not.toBeInTheDocument()
  })
})

describe('instructors', () => {
  const routes = { 'GET /api/instructors': [{ id: 1, name: 'Cell', organization: 'Institute', email: null, active: true }] }

  it('shows the email column to officers only', async () => {
    open('/catalog?tab=instructors', EMPLOYEE, routes)
    expect(await screen.findByRole('columnheader', { name: 'Organisation' })).toBeInTheDocument()
    expect(screen.queryByRole('columnheader', { name: 'Email' })).not.toBeInTheDocument()
  })
})

describe('module details', () => {
  const MODULES = [
    { id: 1, name: 'Security', type: 'Refresher', typeId: 1, active: true, description: 'Basics' },
    { id: 2, name: 'Privacy', type: 'Refresher', typeId: 1, active: true, description: '' },
  ]
  const routes = {
    'GET /api/training-modules': MODULES, 'GET /api/training-modules/1/prerequisites': [],
    'GET /api/training-modules/1/skills': [],
  }

  it('lets an officer replace the advised courses', async () => {
    const requests = open('/catalog', OFFICER, {
      ...routes, 'PUT /api/training-modules/1/prerequisites': [{ moduleId: 2, module: 'Privacy', active: true }],
    })
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Details of Security' }))
    await user.click(await screen.findByRole('button', { name: 'Change advised courses' }))
    await user.click(screen.getByRole('checkbox', { name: 'Privacy' }))
    await user.click(screen.getByRole('button', { name: 'Save advised courses' }))
    expect(await screen.findByText('Advised courses saved')).toBeInTheDocument()
    expect(JSON.parse(requests.find((r) => r.method === 'PUT').body)).toEqual({ moduleIds: [2] })
  })

  it('shows employees the details without any way to change them', async () => {
    open('/catalog', EMPLOYEE, routes)
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Details of Security' }))
    expect(await screen.findByText('No courses are advised first.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Change advised courses' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Delete Security' })).not.toBeInTheDocument()
  })
})
