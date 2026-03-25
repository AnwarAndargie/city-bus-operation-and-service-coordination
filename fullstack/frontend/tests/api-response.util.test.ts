import assert from 'node:assert/strict'
import test from 'node:test'
import { resolveErrorMessage, unwrapApiResponse } from '../src/app/api/api-response.util'

test('unwrapApiResponse returns data on success', () => {
  const data = unwrapApiResponse({
    success: true,
    message: 'ok',
    data: { id: 1 },
    timestamp: '',
    traceId: ''
  })
  assert.deepEqual(data, { id: 1 })
})

test('unwrapApiResponse throws on failed response', () => {
  assert.throws(() =>
    unwrapApiResponse({
      success: false,
      message: 'bad request',
      data: null,
      timestamp: '',
      traceId: ''
    })
  )
})

test('resolveErrorMessage prefers API error then fallback message', () => {
  assert.equal(resolveErrorMessage({ error: { message: 'API error' } }), 'API error')
  assert.equal(resolveErrorMessage({ message: 'Request failed' }), 'Request failed')
  assert.equal(resolveErrorMessage({}), 'Unexpected error')
})
