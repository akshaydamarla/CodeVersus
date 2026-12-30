export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD'
export const duelMinutes: Record<Difficulty, number> = {
  EASY: 8,
  MEDIUM: 16,
  HARD: 24,
}
export interface Problem {
  title: string
  slug: string
  difficulty: Difficulty
  samples: { input: string; output: string }[]
  statementMarkdown: string
  starterCode: string
}
export interface SampleRun {
  verdict: string
  examples: { verdict: string; output: string; truncated: boolean }[]
}
export interface Duel {
  id: string
  phase: string
  seat: number
  hostReady: boolean
  guestReady: boolean
  joined: boolean
  serverTime: string
  startsAt: string
  expiresAt: string
  deadline: string
  durationSeconds: number
  winner: number | null
  problem: Problem | null
  lastVerdict: string | null
  judging: boolean
}
export async function api<T>(path: string, body?: unknown): Promise<T> {
  const res = await fetch('/api/v1/duels' + path, {
    method: body === undefined ? 'GET' : 'POST',
    headers: { 'X-CodeVersus': '1', 'Content-Type': 'application/json' },
    cache: 'no-store',
    body: JSON.stringify(body),
  })
  const text = await res.text()
  if (text && !res.headers.get('content-type')?.includes('json'))
    throw Error('Server is waking up. Try again shortly.')
  const data = text ? JSON.parse(text) : null
  if (!res.ok) throw Error(data?.message || 'Could not reach this duel.')
  return data
}

export function timeLeft(deadline: string, now: number) {
  return Math.max(0, Math.ceil((Date.parse(deadline) - now) / 1000))
}
export function formatTime(seconds: number) {
  return [Math.floor(seconds / 60), seconds % 60]
    .map((n) => String(n).padStart(2, '0'))
    .join(':')
}
export function invitation(input: string) {
  const value = input.trim().split('#invite=').pop()!
  if (!/^[A-Za-z0-9_-]{43}$/.test(value))
    throw Error('Paste a complete invitation link.')
  return value
}
export function finished(phase: string) {
  return ['SOLVED', 'DRAW', 'FORFEIT', 'CANCELLED', 'EXPIRED'].includes(phase)
}
