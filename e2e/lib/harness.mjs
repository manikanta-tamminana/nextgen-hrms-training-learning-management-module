// Shared setup for the end-to-end checks. See ../README.md for how to run them.
import { execFileSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { chromium } from 'playwright-core'

export const BASE = (process.env.E2E_BASE_URL ?? 'http://localhost:8081').replace(/\/$/, '')
export const PASSWORD = process.env.E2E_PASSWORD
// fileURLToPath, not URL.pathname: the project folder may contain spaces.
export const OUTPUT = process.env.E2E_OUTPUT ?? path.join(path.dirname(fileURLToPath(import.meta.url)), '..', 'output')

if (!PASSWORD) {
  console.error('Set E2E_PASSWORD to the DEMO_PASSWORD of a running demo installation.')
  process.exit(2)
}
fs.mkdirSync(OUTPUT, { recursive: true })

export const browser = await chromium.launch({ channel: 'chrome', headless: true })

/** Console errors, page errors and unexpected failed requests, from every page. */
export const problems = []
/** "403 /api/path" entries that a step provokes on purpose. */
const expected = []
export const expectStatus = (...patterns) => expected.push(...patterns.map((p) => new RegExp(`^${p}$`)))

export async function newPage(viewport = { width: 1440, height: 900 }) {
  const context = await browser.newContext({ viewport, acceptDownloads: true })
  const page = await context.newPage()
  page.on('pageerror', (e) => problems.push(`page error: ${e.message}`))
  page.on('console', (m) => {
    // Chrome logs every failed request; those are judged by status below.
    if (['error', 'warning'].includes(m.type()) && !m.text().startsWith('Failed to load resource')) {
      problems.push(`console ${m.type()}: ${m.text()}`)
    }
  })
  page.on('response', (r) => {
    const key = `${r.status()} ${new URL(r.url()).pathname}`
    if (r.status() >= 400 && !expected.some((e) => e.test(key))) problems.push(`http ${key}`)
  })
  page.setDefaultTimeout(10000)
  return page
}

export const heading = (page, name) => page.getByRole('heading', { name }).first().waitFor()

export async function signIn(page, employeeId, password = PASSWORD) {
  await page.goto(`${BASE}/login`)
  await page.getByLabel('Employee ID').fill(employeeId)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
}

export const nav = (page, name) => page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name }).click()

/** Calls the API directly, to confirm what was stored and what is refused. */
export async function api(path, { token, method = 'GET', body } = {}) {
  const response = await fetch(`${BASE}/api${path}`, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const text = await response.text()
  return { status: response.status, body: text ? JSON.parse(text) : null }
}

export async function token(employeeId, password = PASSWORD) {
  const { status, body } = await api('/auth/login', { method: 'POST', body: { employeeId, password } })
  if (status !== 200) throw new Error(`Cannot sign in as ${employeeId}: ${status}`)
  return body.token
}

/** Reads the database directly when E2E_DATABASE names one that psql can reach. */
export const database = process.env.E2E_DATABASE
  ? (sql) => execFileSync('psql', ['-d', process.env.E2E_DATABASE, '-At', '-c', sql], { encoding: 'utf8' }).trim()
  : null

export const results = []
export async function step(name, run) {
  const started = Date.now()
  try {
    await run()
    results.push({ name, ok: true })
    console.log(`ok    ${name} (${Date.now() - started} ms)`)
  } catch (error) {
    results.push({ name, ok: false })
    console.log(`FAIL  ${name}\n      ${error.message.split('\n').slice(0, 8).join('\n      ')}`)
    throw error
  }
}

export async function finish(label) {
  await browser.close()
  const failed = results.filter((r) => !r.ok).length
  const unique = [...new Set(problems)]
  console.log(`\n${label}: ${results.length - failed} passed, ${failed} failed, ${unique.length} unexpected problem(s)`)
  unique.forEach((p) => console.log(`  ${p}`))
  process.exitCode = failed || unique.length ? 1 : 0
}
