import { useCallback, useEffect, useState } from 'react'

/**
 * Loads data and tracks loading/error state. `key` describes the inputs: when it
 * changes, the previous request is cancelled and a new one starts. Earlier data
 * stays visible while the next page loads.
 */
export function useAsync(load, key = '') {
  const [version, setVersion] = useState(0)
  const requestKey = `${key}#${version}`
  const [result, setResult] = useState({ key: null, data: undefined, error: null })

  useEffect(() => {
    const controller = new AbortController()
    load(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setResult({ key: requestKey, data, error: null })
      })
      .catch((error) => {
        if (!controller.signal.aborted) setResult((previous) => ({ ...previous, key: requestKey, error }))
      })
    return () => controller.abort()
    // `load` is recreated on every render; requestKey says when it really changed.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requestKey])

  const reload = useCallback(() => setVersion((n) => n + 1), [])
  const setData = useCallback((data) => setResult((previous) => ({ ...previous, data, error: null })), [])
  const loading = result.key !== requestKey

  return { data: result.data, error: loading ? null : result.error, loading, reload, setData }
}
