import { describe, expect, it, vi } from 'vitest'
import spec from '../../../docs/openapi.json'
import * as api from '../api/index.js'
import { json } from './server.js'

// Every function the screens use must call a method and path the backend really has.
// docs/openapi.json is checked against the running backend by its own test.

const OPERATIONS = Object.entries(spec.paths).flatMap(([path, methods]) => Object.keys(methods)
  .map((method) => ({ method: method.toUpperCase(), path, pattern: new RegExp(`^${path.replace(/\{[^}]+\}/g, '[^/]+')}$`) })))

function functions(value, name) {
  if (typeof value === 'function') return [[name, value]]
  return Object.entries(value).flatMap(([key, child]) => functions(child, `${name}.${key}`))
}

const CALLS = Object.entries(api).flatMap(([name, group]) => functions(group, name))

describe('the screens and the backend', () => {
  it('has functions to check', () => {
    expect(CALLS.length).toBeGreaterThan(60)
  })

  it.each(CALLS)('%s calls an endpoint that exists', async (name, call) => {
    let sent
    vi.stubGlobal('fetch', vi.fn(async (url, options = {}) => {
      sent = { method: options.method ?? 'GET', path: new URL(url, 'http://localhost').pathname }
      return json({})
    }))
    // Stand-ins for IDs and bodies; "self" is the kind of skill rating.
    await call(1, 2, 'self', 3)

    const found = OPERATIONS.find((o) => o.method === sent.method && o.pattern.test(sent.path))
    expect(found, `${name}: ${sent.method} ${sent.path}`).toBeTruthy()
  })
})
