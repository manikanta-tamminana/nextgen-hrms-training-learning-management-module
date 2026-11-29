import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { tokenStore } from '../api/client.js'
import { json, mockServer } from './server.js'

const EMPLOYEE = { employeeId: 'E-1', name: 'Asha', role: 'USER' }
const OFFICER = { employeeId: 'A-1', name: 'Officer', role: 'ADMIN' }
const SKILLS = [{ id: 1, name: 'Cyber Security', active: true }, { id: 2, name: 'Data Privacy', active: true }]
const LINE = {
  skillId: 1, skill: 'Cyber Security', category: 'Digital', requiredLevel: 4, importance: 3,
  selfLevel: null, verifiedLevel: 2, verifiedBy: 'Officer', trainingLevel: 3, trainingModule: 'Security course', currentLevel: 3,
}
const PROFILE = { employeeId: 'E-1', name: 'Asha', jobRole: 'Clerk', skills: [LINE] }

function open(path, user, routes) {
  tokenStore.set('token')
  const requests = mockServer({ 'GET /api/auth/me': user, 'GET /api/skills': SKILLS, ...routes })
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
  return requests
}

describe('skill profile', () => {
  it('shows where a level comes from and lets employees rate only themselves', async () => {
    const requests = open('/skills', EMPLOYEE, {
      'GET /api/employees/E-1/skills': PROFILE,
      'PUT /api/employees/E-1/skills/1/self': { ...PROFILE, skills: [{ ...LINE, selfLevel: 5 }] },
    })
    const user = userEvent.setup()
    const row = await screen.findByRole('listitem', { name: 'Cyber Security' })
    expect(within(row).getByRole('img')).toHaveAccessibleName('Current level 3 of 5, required 4')
    expect(within(row).getByText('Security course')).toBeInTheDocument()
    expect(within(row).getByText('Essential')).toBeInTheDocument()
    expect(within(row).queryByLabelText(/Verified level/)).not.toBeInTheDocument()

    await user.selectOptions(within(row).getByLabelText('Your rating for Cyber Security'), '5')
    expect(await screen.findByText('Your rating was saved')).toBeInTheDocument()
    expect(JSON.parse(requests.find((r) => r.method === 'PUT').body)).toEqual({ level: 5 })
  })

  it('lets an officer verify another person, including a skill not listed yet', async () => {
    const requests = open('/employees/E-1', OFFICER, {
      'GET /api/employees/E-1': { employeeId: 'E-1', name: 'Asha', role: 'USER', accountStatus: 'ACTIVE', jobRole: 'Clerk' },
      'GET /api/departments': [],
      'GET /api/training-modules': [],
      'GET /api/training-records': { items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 },
      'GET /api/employees/E-1/skills': PROFILE,
      'PUT /api/employees/E-1/skills/2/verified': PROFILE,
    })
    const user = userEvent.setup()
    expect(await screen.findByLabelText('Verified level for Cyber Security')).toHaveValue('2')
    expect(screen.queryByLabelText(/Your rating/)).not.toBeInTheDocument()
    await user.selectOptions(screen.getByLabelText('Verify another skill'), '2')
    expect(await screen.findByText('Verified level saved')).toBeInTheDocument()
    expect(requests.find((r) => r.method === 'PUT').path).toBe('/api/employees/E-1/skills/2/verified')
  })
})

describe('skill requirements', () => {
  const lists = {
    'GET /api/skill-requirements': [],
    'GET /api/job-roles': [{ id: 7, name: 'Clerk', active: true }],
    'GET /api/departments': [{ id: 3, name: 'Finance' }],
  }

  it('is not available to employees', async () => {
    open('/requirements', EMPLOYEE, { 'GET /api/dashboard': () => json({ detail: 'x' }, 500) })
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Skill requirements' })).not.toBeInTheDocument()
  })

  it('needs a job role or department, then sends the requirement', async () => {
    const requests = open('/requirements', OFFICER, { ...lists, 'POST /api/skill-requirements': () => json({}, 201) })
    const user = userEvent.setup()
    await screen.findByText('No requirements yet')
    await user.click(screen.getByRole('button', { name: 'Add requirement' }))
    const dialog = screen.getByRole('dialog')
    await user.selectOptions(within(dialog).getByLabelText(/Skill/), '1')
    await user.click(within(dialog).getByRole('button', { name: 'Save requirement' }))
    expect(within(dialog).getByRole('alert')).toHaveTextContent('Choose a department, a job role or both')
    await user.selectOptions(within(dialog).getByLabelText('Job role'), '7')
    await user.click(within(dialog).getByRole('button', { name: 'Save requirement' }))
    expect(await screen.findByText('Requirement saved')).toBeInTheDocument()
    expect(JSON.parse(requests.find((r) => r.method === 'POST').body)).toEqual({
      skillId: 1, departmentId: null, jobRoleId: 7, requiredLevel: 3, importance: 2,
    })
  })
})
