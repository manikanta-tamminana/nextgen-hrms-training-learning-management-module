// Every page, for each role, at phone, tablet and desktop widths: it must render
// its heading without console errors, failed requests, broken images, leaked
// placeholder text or sideways scrolling. Set E2E_SCREENSHOTS to a folder to also
// save pictures of the main screens (use a fresh demo installation for those).
import assert from 'node:assert/strict'
import fs from 'node:fs'
import { BASE, api, finish, newPage, signIn, step, token } from './lib/harness.mjs'

const WIDTHS = [[390, 844], [768, 1024], [1440, 900]]
const SHOTS = process.env.E2E_SCREENSHOTS
if (SHOTS) fs.mkdirSync(SHOTS, { recursive: true })

async function ownRecord(employeeId) {
  const auth = await token(employeeId)
  return (await api('/training-records?size=1', { token: auth })).body.items[0].id
}

const employeeRecord = await ownRecord('DEMO-101')
const roles = [
  { name: 'visitor', id: null, paths: ['/login', '/register', '/forgot-password'] },
  {
    name: 'employee', id: 'DEMO-101',
    paths: ['/', '/records', '/records/new', `/records/${employeeRecord}`, '/training', '/skills', '/catalog', '/help', '/profile', '/no-such-page'],
  },
  {
    name: 'officer', id: 'DEMO-ADMIN',
    paths: ['/', '/analytics', '/records', '/records/new', `/records/${employeeRecord}`, '/review', '/training', '/skills',
      '/employees', '/employees/DEMO-101', '/requirements', '/assignments', '/catalog', '/help', '/profile'],
  },
]
const PICTURES = {
  'visitor /login': 'sign-in', 'employee /': 'employee-dashboard', 'employee /skills': 'my-skills',
  'officer /': 'officer-dashboard', 'officer /analytics': 'analytics', 'officer /records': 'training-records',
}

async function settle(page) {
  await page.waitForLoadState('networkidle')
  await page.locator('h1, h2').first().waitFor()
  // Loading placeholders are announced as status text.
  await page.waitForFunction(() => !document.querySelector('[aria-busy="true"], .skeleton'))
  await page.waitForTimeout(250)
}

try {
  for (const role of roles) {
    for (const [width, height] of WIDTHS) {
      await step(`${role.name} pages at ${width}px (${role.paths.length})`, async () => {
        const page = await newPage({ width, height })
        if (role.id) {
          await signIn(page, role.id)
          await page.getByRole('heading', { name: /Welcome/ }).waitFor()
        }
        const faults = []
        for (const path of role.paths) {
          await page.goto(`${BASE}${path}`)
          await settle(page)
          const found = await page.evaluate(() => ({
            overflow: document.documentElement.scrollWidth - window.innerWidth,
            broken: [...document.images].filter((i) => i.complete && i.naturalWidth === 0).map((i) => i.src),
            leaked: (document.body.innerText.match(/\bundefined\b|\bNaN\b|\[object |Invalid Date/g) ?? []),
            headings: document.querySelectorAll('h1').length,
            unnamed: [...document.querySelectorAll('button, a[href], input, select, textarea')].filter((e) => {
              if (e.type === 'hidden' || e.offsetParent === null) return false
              return !(e.innerText?.trim() || e.getAttribute('aria-label') || e.getAttribute('title') || e.labels?.length
                || e.getAttribute('aria-labelledby') || e.querySelector('img[alt]:not([alt=""])'))
            }).length,
          }))
          if (found.overflow > 0) faults.push(`${path}: scrolls sideways by ${found.overflow}px`)
          if (found.broken.length) faults.push(`${path}: broken images ${found.broken}`)
          if (found.leaked.length) faults.push(`${path}: shows ${found.leaked}`)
          if (found.headings !== 1) faults.push(`${path}: ${found.headings} main headings`)
          if (found.unnamed) faults.push(`${path}: ${found.unnamed} control(s) without a name`)
          const picture = PICTURES[`${role.name} ${path}`]
          if (SHOTS && picture && width !== 768) {
            await page.waitForTimeout(1500)
            await page.screenshot({ path: `${SHOTS}/${picture}${width === 390 ? '-phone' : ''}.jpg`, type: 'jpeg', quality: 78 })
          }
        }
        assert.deepEqual(faults, [])
        await page.context().close()
      }).catch(() => {})
    }
  }

  await step('keyboard: skip link, quick search and escape', async () => {
    const page = await newPage()
    await signIn(page, 'DEMO-ADMIN')
    await page.getByRole('heading', { name: /Welcome/ }).waitFor()
    await page.reload()
    await page.getByRole('heading', { name: /Welcome/ }).waitFor()
    await page.keyboard.press('Tab')
    assert.match(await page.evaluate(() => document.activeElement.textContent), /Skip/)
    await page.keyboard.press('ControlOrMeta+k')
    const search = page.getByRole('dialog')
    await search.waitFor()
    await page.keyboard.type('Analytics')
    await page.keyboard.press('Enter')
    await page.getByRole('heading', { name: 'Analytics' }).waitFor()
    await page.getByRole('button', { name: 'Open assistant' }).click()
    await page.getByRole('dialog', { name: 'HRMS assistant' }).waitFor()
    await page.keyboard.press('Escape')
    await page.getByRole('dialog', { name: 'HRMS assistant' }).waitFor({ state: 'detached' })
  })
} catch {
  // Each step has already reported itself.
}
await finish('Pages')
