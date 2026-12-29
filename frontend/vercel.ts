// Vercel evaluates this file at build time. Use the same Render host for HTTP
// and WebSocket traffic so the two endpoints cannot drift apart.
const origin = process.env.VITE_WS_ORIGIN
if (!origin || !/^wss:\/\/[a-z0-9-]+\.onrender\.com$/i.test(origin)) {
  throw new Error(
    'Set VITE_WS_ORIGIN to the public Render WSS origin without a path',
  )
}

const api = new URL(origin)
api.protocol = 'https:'

export const config = {
  rewrites: [
    { source: '/api/:path*', destination: api.origin + '/api/:path*' },
  ],
  headers: [
    {
      source: '/api/:path*',
      headers: [{ key: 'Cache-Control', value: 'private, no-store' }],
    },
  ],
}
