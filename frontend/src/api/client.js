export class ApiError extends Error {
  constructor(
    message,
    status = 0,
    errorCode = 'NETWORK_ERROR',
    fieldErrors = {},
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.errorCode = errorCode
    this.fieldErrors = fieldErrors ?? {}
  }
}

export function createApiClient({
  baseUrl = 'http://localhost:8080/api',
  fetchImpl = (...args) => fetch(...args),
} = {}) {
  let csrf = null
  let csrfPending = null
  let securityHandler = () => {}
  const base = baseUrl.replace(/\/$/, '')
  function resetCsrf() {
    csrf = null
    csrfPending = null
  }
  async function request(
    path,
    { method = 'GET', body, query, signal, notify = true } = {},
  ) {
    const params = new URLSearchParams()
    for (const [key, value] of Object.entries(query ?? {})) {
      if (value !== '' && value !== undefined && value !== null)
        params.set(key, String(value))
    }
    const headers = { Accept: 'application/json' }
    if (method !== 'GET') {
      const token = await ensureCsrf()
      headers[token.headerName] = token.token
    }
    if (body !== undefined) headers['Content-Type'] = 'application/json'
    let response
    try {
      response = await fetchImpl(
        base + path + (params.size ? '?' + params : ''),
        {
          method,
          credentials: 'include',
          headers,
          signal,
          ...(body !== undefined ? { body: JSON.stringify(body) } : {}),
        },
      )
    } catch (error) {
      if (error.name === 'AbortError') throw error
      throw new ApiError(
        'Tidak dapat terhubung ke server. Periksa koneksi dan pastikan backend berjalan.',
      )
    }
    const text = response.status === 204 ? '' : await response.text()
    let payload = null
    if (text) {
      try {
        payload = JSON.parse(text)
      } catch {
        throw new ApiError(
          'Respons server tidak valid. Coba lagi.',
          response.status,
          'INVALID_RESPONSE',
        )
      }
    }
    if (!response.ok) {
      if (response.status === 401 || response.status === 403) {
        resetCsrf()
        if (notify) securityHandler(response.status)
      }
      throw new ApiError(
        payload?.message ?? 'Permintaan gagal. Coba lagi.',
        response.status,
        payload?.errorCode ?? 'HTTP_ERROR',
        payload?.fieldErrors,
      )
    }
    return payload
  }
  async function ensureCsrf() {
    if (csrf) return csrf
    if (!csrfPending) {
      const pending = request('/auth/csrf', { notify: false })
        .then((result) => {
          if (!result?.data?.token || !result.data.headerName)
            throw new ApiError(
              'Token keamanan tidak tersedia.',
              0,
              'INVALID_RESPONSE',
            )
          if (csrfPending === pending) csrf = result.data
          return result.data
        })
        .finally(() => {
          if (csrfPending === pending) csrfPending = null
        })
      csrfPending = pending
    }
    return csrfPending
  }
  return {
    request,
    ensureCsrf,
    resetCsrf,
    setSecurityHandler(handler) {
      securityHandler = handler
      return () => {
        securityHandler = () => {}
      }
    },
  }
}

export const api = createApiClient({
  baseUrl: import.meta.env?.VITE_API_BASE_URL || 'http://localhost:8080/api',
})
