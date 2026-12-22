import { useEffect, useState } from 'react'
import { api } from '../api/client'

export function useRemote(path, query = {}, revision = 0) {
  const key = JSON.stringify(query)
  const [result, setResult] = useState({
    key: '',
    data: [],
    loading: true,
    error: null,
  })
  const requestKey = path + key + ':' + revision
  useEffect(() => {
    if (!path) return
    const controller = new AbortController()
    api
      .request(path, { query: JSON.parse(key), signal: controller.signal })
      .then((response) => {
        if (!controller.signal.aborted)
          setResult({
            ...response,
            key: requestKey,
            loading: false,
            error: null,
          })
      })
      .catch((error) => {
        if (!controller.signal.aborted)
          setResult({ key: requestKey, data: [], loading: false, error })
      })
    return () => controller.abort()
  }, [path, key, revision, requestKey])
  return result.key === requestKey
    ? result
    : { data: [], loading: Boolean(path), error: null }
}
export function useDebounced(value, delay = 250) {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay)
    return () => clearTimeout(timer)
  }, [value, delay])
  return debounced
}
