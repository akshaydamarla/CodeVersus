import { test } from 'node:test'
import assert from 'node:assert/strict'
import { invitation, timeLeft, formatTime, finished } from '../src/api.ts'

test('invites accept a URL fragment or the complete token only', () => {
  const sample = 'a'.repeat(43)
  assert.equal(invitation('https://example.com/#invite=' + sample), sample)
  assert.equal(invitation(sample), sample)
  assert.throws(() => invitation('https://example.com/?invite=' + sample))
  assert.throws(() => invitation('incomplete'))
})
test('the clock rounds up and never goes negative', () => {
  const end = new Date(480000).toISOString()
  assert.equal(formatTime(timeLeft(end, 0)), '08:00')
  assert.equal(formatTime(timeLeft(end, 479999)), '00:01')
  assert.equal(formatTime(timeLeft(end, 480001)), '00:00')
})
test('pending verdicts keep the connection open', () => {
  assert.equal(finished('RESOLVING'), false)
  for (const phase of ['SOLVED', 'DRAW', 'CANCELLED', 'EXPIRED', 'FORFEIT'])
    assert.ok(finished(phase))
})
