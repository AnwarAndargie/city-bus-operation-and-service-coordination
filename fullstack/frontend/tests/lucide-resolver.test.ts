import assert from 'node:assert/strict'
import test from 'node:test'
import { resolveLucideIconNode } from '../src/app/shared/utils/lucide.util'

test('resolveLucideIconNode supports kebab-case icon names', () => {
  const icon = resolveLucideIconNode('bus-front')
  assert.ok(icon)
})

test('resolveLucideIconNode returns undefined for unknown icons', () => {
  const icon = resolveLucideIconNode('not-a-real-icon')
  assert.equal(icon, undefined)
})
