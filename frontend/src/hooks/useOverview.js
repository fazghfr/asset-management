import { useEffect, useState } from 'react'
import { api } from '../api/client'
import { businessToday } from '../lib/dates'

// Read every approved page: summary totals must not be limited to a table page.
export function useOverview(enabled, revision) {
  const [result, setResult] = useState({
    loading: true,
    pending: [],
    pendingCount: 0,
    active: [],
    error: null,
  })
  useEffect(() => {
    if (!enabled) return
    const controller = new AbortController()
    const read = (status, page = 0, size = 100) =>
      api.request('/admin/requisitions', {
        query: { status, page, size },
        signal: controller.signal,
      })
    async function load() {
      setResult((old) => ({ ...old, loading: true, error: null }))
      try {
        const [pending, first] = await Promise.all([
          read('PENDING', 0, 5),
          read('APPROVED'),
        ])
        const approved = [...first.data]
        // Keep concurrency bounded for larger inventories.
        for (let page = 1; page < first.pagination.totalPages; page++) {
          const next = await read('APPROVED', page)
          approved.push(...next.data)
        }
        if (!controller.signal.aborted)
          setResult({
            loading: false,
            pending: pending.data,
            pendingCount: pending.pagination.totalElements,
            active: approved
              .filter((item) => item.borrowDate <= businessToday())
              .sort(
                (a, b) =>
                  a.returnDueDate.localeCompare(b.returnDueDate) || a.id - b.id,
              ),
            error: null,
          })
      } catch (error) {
        if (!controller.signal.aborted)
          setResult({
            loading: false,
            pending: [],
            pendingCount: 0,
            active: [],
            error,
          })
      }
    }
    void load()
    return () => controller.abort()
  }, [enabled, revision])
  return result
}
