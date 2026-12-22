import assert from 'node:assert/strict'
import test from 'node:test'
import { businessToday, validatePeriod } from '../src/lib/dates.js'

test('business date changes at Jakarta midnight independently of browser timezone', () => {
  assert.equal(businessToday(new Date('2026-12-22T16:59:59Z')), '2026-12-22')
  assert.equal(businessToday(new Date('2026-12-22T17:00:00Z')), '2026-12-23')
})
test('date filters require a pair and reject inverted ranges; same-day borrowing is allowed', () => {
  assert.equal(validatePeriod('', ''), '')
  assert.ok(validatePeriod('2026-12-22', ''))
  assert.ok(validatePeriod('', '2026-12-23'))
  assert.ok(validatePeriod('2026-12-23', '2026-12-22'))
  assert.equal(validatePeriod('2026-12-22', '2026-12-22'), '')
  assert.ok(validatePeriod('', '', { required: true }))
  assert.ok(validatePeriod('2000-01-01', '2000-01-02', { future: true }))
})
