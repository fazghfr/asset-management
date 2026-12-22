import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError, createApiClient } from '../src/api/client.js'

const json = (data, status = 200) =>
  new Response(JSON.stringify(data), { status })
function setup(replies) {
  const calls = []
  const client = createApiClient({
    baseUrl: 'http://localhost:8080/api/',
    fetchImpl: async (url, options) => {
      calls.push({ url, ...options })
      const reply = replies.shift()
      if (reply instanceof Error) throw reply
      if (!reply) throw new Error('Unexpected request')
      return reply
    },
  })
  return { client, calls }
}
const token = (value) =>
  json({ data: { headerName: 'X-CSRF-TOKEN', token: value } })

test('writes use the returned CSRF header and include session cookies; 204 has no JSON body', async () => {
  const { client, calls } = setup([
    token('masked-token'),
    new Response(null, { status: 204 }),
  ])
  assert.equal(
    await client.request('/admin/assets/1', { method: 'DELETE' }),
    null,
  )
  assert.equal(calls[1].headers['X-CSRF-TOKEN'], 'masked-token')
  assert.ok(calls.every((call) => call.credentials === 'include'))
  assert.equal(calls[1].body, undefined)
})
test('concurrent writes share bootstrap; session rotation invalidates the cached token', async () => {
  const { client, calls } = setup([
    token('before'),
    json({ data: 1 }),
    json({ data: 2 }),
    token('after'),
    json({ data: 3 }),
  ])
  await Promise.all([
    client.request('/one', { method: 'POST', body: {} }),
    client.request('/two', { method: 'POST', body: {} }),
  ])
  client.resetCsrf()
  await client.request('/three', { method: 'POST', body: {} })
  assert.equal(
    calls.filter((call) => call.url.endsWith('/auth/csrf')).length,
    2,
  )
  assert.equal(calls.at(-1).headers['X-CSRF-TOKEN'], 'after')
})
test('query encoding keeps zero-based pages and omits empty filters', async () => {
  const { client, calls } = setup([json({ data: [], pagination: { page: 0 } })])
  const result = await client.request('/assets', {
    query: { page: 0, search: 'A&B + C', categoryId: '', size: 10 },
  })
  const url = new URL(calls[0].url)
  assert.equal(url.searchParams.get('search'), 'A&B + C')
  assert.equal(url.searchParams.get('page'), '0')
  assert.equal(url.searchParams.has('categoryId'), false)
  assert.equal(result.pagination.page, 0)
})
test('forbidden mutations are not replayed; subsequent explicit writes bootstrap a fresh token', async () => {
  const { client, calls } = setup([
    token('expired'),
    json({ message: 'Denied', errorCode: 'FORBIDDEN' }, 403),
    token('fresh'),
    json({ data: {} }),
  ])
  const statuses = []
  client.setSecurityHandler((status) => statuses.push(status))
  await assert.rejects(
    client.request('/requisitions', { method: 'POST', body: {} }),
    (error) => error.status === 403,
  )
  assert.equal(calls.length, 2)
  assert.deepEqual(statuses, [403])
  await client.request('/requisitions', { method: 'POST', body: {} })
  assert.equal(calls[3].headers['X-CSRF-TOKEN'], 'fresh')
})
test('401 notifies session owner, but invalid login can opt out', async () => {
  const { client } = setup([
    json({ errorCode: 'UNAUTHENTICATED' }, 401),
    token('t'),
    json({ errorCode: 'UNAUTHENTICATED' }, 401),
  ])
  const statuses = []
  client.setSecurityHandler((status) => statuses.push(status))
  await assert.rejects(client.request('/assets'))
  await assert.rejects(
    client.request('/auth/login', { method: 'POST', body: {}, notify: false }),
  )
  assert.deepEqual(statuses, [401])
})
test('validation and conflict errors retain status, code and field errors', async () => {
  const { client } = setup([
    json(
      {
        message: 'Invalid',
        errorCode: 'VALIDATION_ERROR',
        fieldErrors: { name: 'Required' },
      },
      400,
    ),
  ])
  await assert.rejects(client.request('/categories'), (error) => {
    assert.ok(error instanceof ApiError)
    assert.equal(error.status, 400)
    assert.deepEqual(error.fieldErrors, { name: 'Required' })
    return true
  })
})
test('network failures are readable and abort remains distinguishable', async () => {
  const { client } = setup([
    new TypeError('fetch failed'),
    new DOMException('Aborted', 'AbortError'),
  ])
  await assert.rejects(
    client.request('/assets'),
    (error) => error.errorCode === 'NETWORK_ERROR',
  )
  await assert.rejects(
    client.request('/assets'),
    (error) => error.name === 'AbortError',
  )
})
test('invalid server responses fail clearly rather than producing empty success', async () => {
  const { client } = setup([
    new Response('<html>Bad gateway</html>', { status: 502 }),
  ])
  await assert.rejects(
    client.request('/assets'),
    (error) => error.errorCode === 'INVALID_RESPONSE',
  )
})
