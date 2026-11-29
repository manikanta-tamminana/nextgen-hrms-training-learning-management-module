import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { tokenStore } from '../api/client.js'
import { json, mockServer } from './server.js'

const OFFICER = { employeeId: 'A-1', name: 'Officer', role: 'ADMIN', departmentId: 1, department: 'Agriculture' }
const EMPLOYEE = { ...OFFICER, employeeId: 'E-1', name: 'Asha', role: 'USER' }

const person = (employeeId, name, accountStatus = 'ACTIVE') => ({ employeeId, name, accountStatus, role: 'USER' })
const STAFF = {
  items: [person('A-1', 'Officer'), person('E-1', 'Asha'), person('E-2', 'Ravi', 'NO_ACCOUNT'), person('E-3', 'Waiting', 'PENDING')],
  page: 0, size: 100, totalElements: 4, totalPages: 1,
}
const CATALOG = {
  'GET /api/training-modules': [{ id: 1, name: 'Cyber Security', type: 'Refresher', typeId: 1, active: true }],
  'GET /api/instructors': [{ id: 1, name: 'Cell', organization: null, active: true }],
}
const RECORD = {
  id: 7, employeeId: 'E-1', employeeName: 'Asha', department: 'Agriculture', moduleId: 1, moduleName: 'Cyber Security',
  trainingType: 'Refresher', instructorId: 1, instructorName: 'Cell', status: 'IN_PROGRESS', approvalStatus: 'WAITING',
  displayStatus: 'IN_PROGRESS', issueDate: null, expiryDate: null, certificateNumber: null, remarks: null,
  adminRemarks: null, reviewedBy: null, reviewedAt: null, hasCertificate: false, fileName: null,
  createdAt: '2026-01-02T10:00:00', version: 0, enteredByOfficer: true,
}

function open(path, user, routes) {
  tokenStore.set('token')
  const requests = mockServer({ 'GET /api/auth/me': user, ...routes })
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
  return requests
}

/** The test browser's Blob has no text() method. */
const readText = (blob) => new Promise((resolve) => {
  const reader = new FileReader()
  reader.onload = () => resolve(reader.result)
  reader.readAsText(blob)
})

describe('training records entered by an officer', () => {
  it('lets an officer choose an employee, listing only staff', async () => {
    let sent
    const requests = open('/records/new', OFFICER, {
      ...CATALOG,
      'GET /api/employees': STAFF,
      'POST /api/training-records': (request) => { sent = request; return json(RECORD, 201) },
      'GET /api/training-records/7': RECORD,
    })
    const user = userEvent.setup()
    const employee = await screen.findByLabelText('Employee')
    expect([...employee.options].map((o) => o.textContent)).toEqual(['Myself', 'Asha (E-1)', 'Ravi (E-2)'])

    await user.selectOptions(employee, 'E-2')
    await user.selectOptions(screen.getByLabelText(/Training module/), '1')
    await user.selectOptions(screen.getByLabelText(/Instructor/), '1')
    await user.selectOptions(screen.getByLabelText(/Status/), 'IN_PROGRESS')
    await user.click(screen.getByRole('button', { name: 'Save record' }))

    expect(await screen.findByRole('heading', { name: 'Training record #7' })).toBeInTheDocument()
    expect(JSON.parse(await readText(sent.body.get('data'))).employeeId).toBe('E-2')
    expect(requests.some((r) => r.path === '/api/employees')).toBe(true)
  })

  it('preselects the employee whose page the officer came from', async () => {
    open('/records/new?employeeId=E-2', OFFICER, { ...CATALOG, 'GET /api/employees': STAFF })
    expect(await screen.findByLabelText('Employee')).toHaveValue('E-2')
  })

  it('offers employees no such choice and asks for no directory', async () => {
    const requests = open('/records/new?employeeId=E-2', EMPLOYEE, CATALOG)
    expect(await screen.findByRole('button', { name: 'Save record' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Employee')).not.toBeInTheDocument()
    expect(requests.some((r) => r.path === '/api/employees')).toBe(false)
  })

  it('lets an officer manage what an officer entered, and says who entered it', async () => {
    open('/records/7', OFFICER, { 'GET /api/training-records/7': RECORD })
    expect(await screen.findByText(/by a reporting officer/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Delete' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Edit' })).toBeInTheDocument()
  })

  it('offers an officer no changes to what the employee entered', async () => {
    open('/records/7', OFFICER, { 'GET /api/training-records/7': { ...RECORD, enteredByOfficer: false } })
    expect(await screen.findByRole('heading', { name: 'Training record #7' })).toBeInTheDocument()
    expect(await screen.findByText('Cyber Security')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Delete' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument()
  })
})
