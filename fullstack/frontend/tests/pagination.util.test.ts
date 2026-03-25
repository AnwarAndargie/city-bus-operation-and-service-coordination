import assert from 'node:assert/strict'
import test from 'node:test'
import { canMoveNext, canMovePrev, paginateItems } from '../src/app/shared/utils/pagination.util'

test('paginateItems returns expected page slice and totals', () => {
  const data = Array.from({ length: 25 }, (_, index) => index + 1)
  const page2 = paginateItems(data, 2, 10)
  assert.equal(page2.total, 25)
  assert.equal(page2.totalPages, 3)
  assert.deepEqual(page2.items, [11, 12, 13, 14, 15, 16, 17, 18, 19, 20])
})

test('paginateItems clamps invalid page and size', () => {
  const data = [1, 2, 3]
  const result = paginateItems(data, 99, 0)
  assert.equal(result.page, 3)
  assert.equal(result.size, 1)
  assert.deepEqual(result.items, [3])
})

test('pagination movement helpers work', () => {
  assert.equal(canMovePrev(1), false)
  assert.equal(canMovePrev(2), true)
  assert.equal(canMoveNext(1, 3), true)
  assert.equal(canMoveNext(3, 3), false)
})
