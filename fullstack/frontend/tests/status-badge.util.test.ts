import assert from 'node:assert/strict'
import test from 'node:test'
import { statusBadgeClass } from '../src/app/shared/utils/status-badge.util'

test('statusBadgeClass maps positive statuses', () => {
  assert.equal(statusBadgeClass('approved'), 'status-badge status-approved')
  assert.equal(statusBadgeClass('success'), 'status-badge status-approved')
})

test('statusBadgeClass maps pending and review statuses', () => {
  assert.equal(statusBadgeClass('pending'), 'status-badge status-pending')
  assert.equal(statusBadgeClass('under_review'), 'status-badge status-under-review')
})

test('statusBadgeClass maps fallback to rejected', () => {
  assert.equal(statusBadgeClass('failed'), 'status-badge status-rejected')
})
