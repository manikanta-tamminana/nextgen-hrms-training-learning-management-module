import { vi } from 'vitest'

export function json(body, status = 200) {
  return new Response(status === 204 ? null : JSON.stringify(body), {
    status, headers: { 'Content-Type': 'application/json' },
  })
}

/**
 * Replaces fetch. routes: { 'GET /api/x': body | (request) => Response }.
 * Returns the recorded requests. An unexpected call fails the request loudly.
 */
export function mockServer(routes) {
  const requests = []
  vi.stubGlobal('fetch', vi.fn(async (url, options = {}) => {
    const { pathname, searchParams } = new URL(url, 'http://localhost')
    const request = { method: options.method ?? 'GET', path: pathname, query: searchParams, ...options }
    requests.push(request)
    const handler = routes[`${request.method} ${pathname}`]
    if (handler === undefined) return json({ detail: `No mock for ${request.method} ${pathname}` }, 599)
    return typeof handler === 'function' ? handler(request) : json(handler)
  }))
  return requests
}
