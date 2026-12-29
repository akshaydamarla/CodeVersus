import { test } from 'node:test'
import assert from 'node:assert/strict'

test('Vercel routes HTTP to the same Render service as the socket', async (t) => {
  const previous = process.env.VITE_WS_ORIGIN
  t.after(() => {
    if (previous === undefined) delete process.env.VITE_WS_ORIGIN
    else process.env.VITE_WS_ORIGIN = previous
  })

  process.env.VITE_WS_ORIGIN = 'wss://example.onrender.com'
  const { config } = await import('../vercel.ts?valid')
  assert.deepEqual(config.rewrites, [
    {
      source: '/api/:path*',
      destination: 'https://example.onrender.com/api/:path*',
    },
  ])
  assert.match(config.headers[0].headers[0].value, /no-store/)

  for (const [index, origin] of [
    '',
    'ws://example.onrender.com',
    'wss://example.onrender.com/path',
    'wss://example.onrender.com.invalid',
  ].entries()) {
    process.env.VITE_WS_ORIGIN = origin
    await assert.rejects(
      import('../vercel.ts?invalid=' + index),
      /VITE_WS_ORIGIN/,
    )
  }
})
