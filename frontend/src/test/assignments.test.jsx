import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { tokenStore } from '../api/client.js'
import { json, mockServer } from './server.js'

const EMPLOYEE = { employeeId: 'E-1', name: 'Asha', role: 'USER' }
const OFFICER = { employeeId: 'A-1', name: 'Officer', role: 'ADMIN' }
const MODULES = [
  { id: 1, name: 'Security', active: true }, { id: 2, name: 'Privacy', active: true }, { id: 3, name: 'Finance', active: true },
]
const item = (overrides) => ({
  moduleId: 1, module: 'Security', trainingType: 'Refresher', mandatory: true, dueDate: '2026-01-10',
  status: 'OVERDUE', enrollmentId: null, selfChosen: false, assignedBy: null, recordId: null, expiredOn: null, ...overrides,
})
const PLAN = {
  employeeId: 'E-1', name: 'Asha',
  items: [item(), item({ moduleId: 2, module: 'Privacy', mandatory: false, status: 'NOT_STARTED', enrollmentId: 9, assignedBy: 'Officer' })],
}

function open(path, user, routes) {
  tokenStore.set('token')
  const requests = mockServer({ 'GET /api/auth/me': user, 'GET /api/training-modules': MODULES, ...routes })
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
  return requests
}

describe('my training', () => {
  it('shows status and lets an employee start a record, but not cancel assigned training', async () => {
    open('/training', EMPLOYEE, {
      'GET /api/employees/E-1/training-plan': PLAN,
      'GET /api/instructors': [{ id: 1, name: 'Cell', active: true }],
    })
    const user = userEvent.setup()
    const overdue = await screen.findByRole('listitem', { name: 'Security' })
    expect(within(overdue).getByText('Overdue')).toBeInTheDocument()
    expect(within(overdue).getByText('Mandatory')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Cancel enrollment/ })).not.toBeInTheDocument()

    await user.click(within(overdue).getByRole('link', { name: 'Add record for Security' }))
    expect(await screen.findByLabelText(/Training module/)).toHaveValue('1')
  })

  it('enrolls in a module that is not already enrolled', async () => {
    const requests = open('/training', EMPLOYEE, {
      'GET /api/employees/E-1/training-plan': PLAN,
      'POST /api/enrollments': () => json(PLAN, 201),
    })
    const user = userEvent.setup()
    const select = await screen.findByLabelText('Enroll in a module')
    await screen.findByRole('option', { name: 'Finance' })
    // Privacy is already enrolled; mandatory-only Security may still be enrolled in.
    expect(within(select).queryByRole('option', { name: 'Privacy' })).not.toBeInTheDocument()
    await user.selectOptions(select, '3')
    await user.click(screen.getByRole('button', { name: 'Enroll' }))
    expect(await screen.findByText('You are enrolled')).toBeInTheDocument()
    expect(JSON.parse(requests.find((r) => r.method === 'POST').body)).toEqual({ employeeId: 'E-1', moduleId: 3, dueDate: null })
  })
})

describe('assignments', () => {
  const COMPLIANCE = {
    assignments: 8, completed: 2, mandatoryAssignments: 4, mandatoryCompleted: 1, employeesWithMandatory: 4,
    employeesCompliant: 1, overdue: 1, byModule: [{ name: 'Security', assigned: 4, completed: 1, overdue: 1 }],
    byDepartment: [], overdueList: [{ employeeId: 'E-1', name: 'Asha', department: 'Finance', module: 'Security', dueDate: '2026-01-10', mandatory: true }],
  }

  it('is hidden from employees', async () => {
    open('/assignments', EMPLOYEE, { 'GET /api/dashboard': () => json({ detail: 'x' }, 500) })
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Assignments' })).not.toBeInTheDocument()
  })

  it('shows completion percentages and overdue people', async () => {
    open('/assignments', OFFICER, { 'GET /api/training-compliance': COMPLIANCE })
    const mandatory = await screen.findByRole('group', { name: 'Mandatory courses completed' })
    expect(mandatory).toHaveTextContent('25%')
    expect(mandatory).toHaveTextContent('1 of 4')
    expect(screen.getByRole('link', { name: 'Asha' })).toHaveAttribute('href', '/employees/E-1')
  })

  it('validates a rule before sending it', async () => {
    const requests = open('/assignments?tab=rules', OFFICER, {
      'GET /api/mandatory-training': [], 'GET /api/job-roles': [], 'GET /api/departments': [],
      'POST /api/mandatory-training': () => json({}, 201),
    })
    const user = userEvent.setup()
    await screen.findByText('No mandatory training yet')
    await user.click(screen.getByRole('button', { name: 'Add rule' }))
    const dialog = screen.getByRole('dialog')
    await user.clear(within(dialog).getByLabelText(/Due within/))
    await user.click(within(dialog).getByRole('button', { name: 'Save rule' }))
    expect(within(dialog).getByText('Days must be from 1 to 365')).toBeInTheDocument()
    await user.selectOptions(within(dialog).getByLabelText(/Training module/), '2')
    await user.type(within(dialog).getByLabelText(/Due within/), '14')
    await user.click(within(dialog).getByRole('button', { name: 'Save rule' }))
    expect(await screen.findByText('Rule saved')).toBeInTheDocument()
    expect(JSON.parse(requests.find((r) => r.method === 'POST').body)).toEqual({
      moduleId: 2, jobRoleId: null, departmentId: null, dueWithinDays: 14, startDate: null, active: true,
    })
  })
})
