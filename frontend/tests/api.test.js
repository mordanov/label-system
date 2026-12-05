import assert from 'node:assert/strict'
import { beforeEach, test } from 'node:test'

function storage() {
  const entries = new Map()
  return {
    getItem: key => entries.get(key) ?? null,
    setItem: (key, value) => entries.set(key, value),
    removeItem: key => entries.delete(key),
  }
}

globalThis.localStorage = storage()
globalThis.sessionStorage = storage()
const { apiFetch, clearCredentials, hasCredentials, setToken } = await import('../src/api.js')

beforeEach(() => clearCredentials())

test('submits JSON to the authenticated product API', async t => {
  const body = JSON.stringify({ name: 'Soup', calories: 0 })
  const product = { inventory_number: '0042', calories: 0 }
  setToken('test-token')
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.equal(url, '/api/products')
    assert.equal(options.method, 'POST')
    assert.equal(options.headers.Authorization, 'Bearer test-token')
    assert.equal(options.headers['Content-Type'], 'application/json')
    assert.equal(options.body, body)
    return Response.json(product)
  })

  assert.deepEqual(await apiFetch('/products', { method: 'POST', body }), product)
})

test('an expired session clears stored credentials and exposes the HTTP status', async t => {
  setToken('expired-token')
  sessionStorage.setItem('auth', 'legacy-token')
  t.mock.method(globalThis, 'fetch', async () => new Response(null, { status: 401 }))

  await assert.rejects(apiFetch('/products'), { message: 'Unauthorized', status: 401 })
  assert.equal(hasCredentials(), false)
  assert.equal(localStorage.getItem('auth_token'), null)
  assert.equal(sessionStorage.getItem('auth'), null)
})
