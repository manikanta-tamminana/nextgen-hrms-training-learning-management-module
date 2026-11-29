/**
 * The one place that talks to the backend: adds the token, turns error
 * responses into ApiError, and announces an ended session.
 */
const BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '')
const TOKEN_KEY = 'hrms.token'
export const SESSION_ENDED_EVENT = 'hrms:session-ended'
export const DATA_CHANGED_EVENT = 'hrms:data-changed'

/**
 * sessionStorage is cleared when the tab closes, which limits how long a token
 * lingers on a shared computer.
 */
export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (token) => sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
}

export class ApiError extends Error {
  constructor(status, message, fieldErrors = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

function buildUrl(path, query) {
  const params = new URLSearchParams()
  Object.entries(query ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') params.set(key, value)
  })
  const search = params.toString()
  return `${BASE_URL}/api${path}${search ? `?${search}` : ''}`
}

async function toApiError(response) {
  let problem = {}
  try {
    problem = await response.json()
  } catch {
    // Not JSON, for example a proxy error page.
  }
  const fallback = response.status >= 500
    ? 'The server is not responding correctly. Please try again.'
    : 'The request could not be completed.'
  return new ApiError(response.status, problem.detail || fallback, problem.errors)
}

export async function request(path, { method = 'GET', query, body, signal, responseType = 'json' } = {}) {
  const headers = {}
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`

  let payload = body
  if (body !== undefined && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  let response
  try {
    response = await fetch(buildUrl(path, query), { method, headers, body: payload, signal })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, 'Cannot reach the server. Check your connection and that the backend is running.')
  }

  if (!response.ok) {
    // A 401 while holding a token means the session is over. Sign-in failures carry no token.
    if (response.status === 401 && token && path !== '/auth/login') {
      tokenStore.clear()
      window.dispatchEvent(new Event(SESSION_ENDED_EVENT))
    }
    throw await toApiError(response)
  }
  // Counts shown elsewhere may now be out of date. Signing in and chatting change no records.
  if (method !== 'GET' && !path.startsWith('/auth/') && !path.startsWith('/assistant/')) {
    window.dispatchEvent(new Event(DATA_CHANGED_EVENT))
  }
  if (response.status === 204) return null
  return responseType === 'blob' ? response.blob() : response.json()
}

/** Multipart body with a JSON "data" part and an optional certificate. */
export function multipart(data, file) {
  const form = new FormData()
  form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }))
  if (file) form.append('certificateFile', file)
  return form
}
