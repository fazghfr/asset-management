import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api/client'
import { AuthContext } from './context'

export function AuthProvider({ children }) {
  const [account, setAccount] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const generation = useRef(0)
  const invalidate = useCallback(() => ++generation.current, [])
  const restore = useCallback(async () => {
    const current = invalidate()
    setLoading(true)
    setError(null)
    try {
      await api.ensureCsrf()
      const result = await api.request('/auth/me', { notify: false })
      if (current === generation.current) setAccount(result.data)
    } catch (failure) {
      if (current !== generation.current) return
      setAccount(null)
      if (failure.status !== 401) setError(failure)
    } finally {
      if (current === generation.current) setLoading(false)
    }
  }, [invalidate])
  useEffect(() => {
    let active = true
    const unsubscribe = api.setSecurityHandler((status) => {
      if (status === 401) {
        invalidate()
        setAccount(null)
        setLoading(false)
      } else {
        // A rejected mutation is never replayed. Preserve its error and form
        // while checking whether the server session is still authenticated.
        const current = invalidate()
        api
          .request('/auth/me', { notify: false })
          .then((result) => {
            if (active && current === generation.current)
              setAccount(result.data)
          })
          .catch((failure) => {
            if (
              active &&
              current === generation.current &&
              failure.status === 401
            )
              setAccount(null)
          })
          .finally(() => {
            if (active) void api.ensureCsrf().catch(() => {})
          })
      }
    })
    queueMicrotask(() => {
      if (active) void restore()
    })
    return () => {
      active = false
      invalidate()
      unsubscribe()
    }
  }, [restore, invalidate])
  async function login(credentials) {
    const result = await api.request('/auth/login', {
      method: 'POST',
      body: credentials,
      notify: false,
    })
    invalidate()
    api.resetCsrf()
    setAccount(result.data)
    setError(null)
    // Authentication succeeded; a failed token refresh is retried before the
    // next explicit write, without resubmitting the successful login.
    await api.ensureCsrf().catch(() => {})
    return result.data
  }
  async function logout() {
    await api.request('/auth/logout', { method: 'POST' })
    invalidate()
    api.resetCsrf()
    setAccount(null)
    setError(null)
    await api.ensureCsrf().catch(() => {})
  }
  return (
    <AuthContext.Provider
      value={{ account, loading, error, restore, login, logout }}
    >
      {children}
    </AuthContext.Provider>
  )
}
