import assert from 'node:assert/strict'
import test from 'node:test'
import { buildAuthHeaders, generateTraceId } from '../src/app/core/http/request-header.util'

test('buildAuthHeaders includes authorization when token exists', () => {
  const headers = buildAuthHeaders('abc', 'trace-1')
  assert.equal(headers.Authorization, 'Bearer abc')
  assert.equal(headers['X-Trace-Id'], 'trace-1')
})

test('buildAuthHeaders excludes authorization when token missing', () => {
  const headers = buildAuthHeaders(null, 'trace-2')
  assert.equal(headers.Authorization, undefined)
  assert.equal(headers['X-Trace-Id'], 'trace-2')
})

test('generateTraceId always returns non-empty value', () => {
  assert.ok(generateTraceId().length > 0)
})
