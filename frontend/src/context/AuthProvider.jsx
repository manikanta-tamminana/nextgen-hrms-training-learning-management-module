import { useCallback, useEffect, useMemo, useState } from 'react'
import { authApi } from '../api/index.js'
import { SESSION_ENDED_EVENT, tokenStore } from '../api/client.js'
import { AuthContext } from './auth-context.js'
import { useToast } from './toast-context.js'

export function AuthProvider({ children }) {
  const toast = useToast()
  const [user, setUser] = useState(null)
  // "loading" while a stored token is being checked with the server.
  const [status, setStatus] = useState(() => (tokenStore.get() ? 'loading' : 'ready'))
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (!tokenStore.get()) return undefined
    const controller = new AbortController()
    authApi.me(controller.signal)
      .then((profile) => {
        setUser(profile)
        setStatus('ready')
      })
      .catch((error) => {
        if (error.name === 'AbortError') return
        // 401 already cleared the token; anything else is worth retrying.
        setStatus(error.status === 401 ? 'ready' : 'unreachable')
      })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    const onSessionEnded = () => {
      setUser(null)
      setStatus('ready')
      toast.info('Your session has ended. Please sign in again.')
    }
    window.addEventListener(SESSION_ENDED_EVENT, onSessionEnded)
    return () => window.removeEventListener(SESSION_ENDED_EVENT, onSessionEnded)
  }, [toast])

  const startSession = useCallback((session) => {
    tokenStore.set(session.token)
    setUser(session.user)
    setStatus('ready')
    return session.user
  }, [])

  const value = useMemo(() => ({
    user,
    status,
    isAdmin: user?.role === 'ADMIN',
    login: async (credentials) => startSession(await authApi.login(credentials)),
    changePassword: async (body) => startSession(await authApi.changePassword(body)),
    logout: () => {
      tokenStore.clear()
      setUser(null)
    },
    retry: () => {
      setStatus('loading')
      setAttempt((n) => n + 1)
    },
  }), [user, status, startSession])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
