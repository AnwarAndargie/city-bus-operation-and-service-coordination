import assert from 'node:assert/strict'
import test from 'node:test'
import { navForRole, pageTitleForUrl } from '../src/app/core/layout/navigation.util'

test('navForRole returns role-specific menu items', () => {
  assert.equal(navForRole('PASSENGER').length, 5)
  assert.equal(navForRole('DISPATCHER').length, 3)
  assert.equal(navForRole('ADMIN').length, 5)
})

test('navForRole returns empty array for unknown role', () => {
  assert.deepEqual(navForRole('UNKNOWN'), [])
})

test('pageTitleForUrl resolves known and unknown paths', () => {
  assert.equal(pageTitleForUrl('/passenger/search'), 'Route Search')
  assert.equal(pageTitleForUrl('/non-existent'), 'BusNexus')
})
