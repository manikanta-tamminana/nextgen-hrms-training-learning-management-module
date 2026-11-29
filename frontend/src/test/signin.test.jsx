import { render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { mockServer } from './server.js'

const open = (path) => render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
const emblem = () => screen.queryByRole('img', { name: 'Government of Tripura emblem' })

describe('the sign-in page', () => {
  it('shows the form without the emblem', async () => {
    mockServer({})
    const { container } = open('/login')

    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeInTheDocument()
    expect(screen.getByLabelText(/Employee ID/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Forgot password?' })).toHaveAttribute('href', '/forgot-password')
    expect(screen.getByRole('link', { name: 'create an account' })).toHaveAttribute('href', '/register')
    expect(emblem()).not.toBeInTheDocument()
    expect(container.querySelector('img[src="/emblem.png"]')).toBeNull()
  })

  it('has a footer that links only to pages that exist', async () => {
    mockServer({})
    open('/login')
    const footer = await screen.findByRole('contentinfo')

    expect(within(footer).getAllByRole('heading').map((h) => h.textContent)).toEqual(
      ['Contact Us', 'Help', 'Terms of Use', 'About This Website', 'Useful Links'],
    )
    expect(within(footer).getAllByRole('link').map((a) => [a.textContent, a.getAttribute('href')])).toEqual(
      [['Password help', '/forgot-password'], ['Register an account', '/register']],
    )
    // Sections without a page say so instead of linking nowhere.
    expect(within(footer).getAllByText('Not available yet')).toHaveLength(3)
  })

  it('is the only account page without the emblem', async () => {
    mockServer({ 'GET /api/public/departments': [] })
    open('/register')

    expect(await screen.findByRole('heading', { name: 'Create an account' })).toBeInTheDocument()
    expect(emblem()).toBeInTheDocument()
    expect(screen.queryByRole('contentinfo')).not.toBeInTheDocument()
  })
})
