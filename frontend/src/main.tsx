import { lazy, Suspense, useCallback, useEffect, useRef, useState } from 'react'
import { createRoot } from 'react-dom/client'
import {
  ArrowRight,
  Check,
  CircleHelp,
  Clock3,
  CodeXml,
  Copy,
  Flag,
  Link2,
  LockKeyhole,
  Play,
  Swords,
  Trophy,
  X,
  Zap,
} from 'lucide-react'
import {
  api,
  duelMinutes,
  finished,
  formatTime,
  invitation,
  timeLeft,
  type Difficulty,
  type Duel,
  type Problem,
  type SampleRun,
} from './api'
import { Knight, Players } from './Players'
import '@fontsource-variable/space-grotesk/index.css'
import '@fontsource/space-mono/latin-400.css'
import '@fontsource/barlow-condensed/latin-800-italic.css'
import './style.css'

const Editor = lazy(() => import('./Editor'))
const initialLink = location.hash.startsWith('#invite=')
  ? location.hash.slice(8)
  : ''
const initialId = location.hash.match(/^#duel=([a-f0-9-]{36})$/)?.[1]
let session: Promise<void> | undefined
function ensureGuest() {
  return (session ??= api<void>('/guest', {}).catch((error) => {
    session = undefined
    throw error
  }))
}
const levels: Difficulty[] = ['EASY', 'MEDIUM', 'HARD']
const title = (s: string) =>
  s.charAt(0) + s.slice(1).toLowerCase().replaceAll('_', ' ')

function App() {
  const [duel, setDuel] = useState<Duel | null>(null)
  const [level, setLevel] = useState<Difficulty>('EASY')
  const [joining, setJoining] = useState(!!initialLink)
  const [link, setLink] = useState(initialLink)
  const [token, setToken] = useState('')
  const [busy, setBusy] = useState(false)
  const [copied, setCopied] = useState(false)
  const [error, setError] = useState('')
  const [online, setOnline] = useState(false)
  const [tick, setTick] = useState(Date.now)
  const offset = useRef(0)
  const help = useRef<HTMLDialogElement>(null)
  const confirm = useRef<HTMLDialogElement>(null)
  const stateTime = useRef(0)
  const id = duel?.id
  const done = !!duel && finished(duel.phase)
  const now = tick + offset.current

  const sync = useCallback((d: Duel | null) => {
    if (!d || Date.parse(d.serverTime) < stateTime.current) return
    stateTime.current = Date.parse(d.serverTime)
    offset.current = stateTime.current - Date.now()
    setTick(Date.now())
    history.replaceState(null, '', '#duel=' + d.id)
    if (d.joined || finished(d.phase)) setToken('')
    setDuel(d)
  }, [])

  useEffect(() => {
    ensureGuest()
      .then(async () => {
        if (!initialLink)
          sync(await api<Duel | null>(initialId ? '/' + initialId : '/active'))
      })
      .catch((e) => setError(e.message))
    const interval = setInterval(() => setTick(Date.now()), 250)
    return () => clearInterval(interval)
  }, [sync])

  useEffect(() => {
    if (!id || done) return
    let stopped = false,
      retry: number,
      socket: WebSocket | undefined
    async function refresh() {
      try {
        const next = await api<Duel>('/' + id)
        if (!stopped) {
          sync(next)
          if (socket?.readyState === WebSocket.OPEN) setOnline(true)
        }
      } catch {
        if (!stopped) setOnline(false)
      }
    }
    function reconnect() {
      if (stopped) return
      setOnline(false)
      retry = window.setTimeout(connect, 2500)
    }
    async function connect() {
      try {
        const { ticket } = await api<{ ticket: string }>(
          '/' + id + '/ticket',
          {},
        )
        if (stopped) return
        const origin =
          import.meta.env.VITE_WS_ORIGIN ||
          location.origin.replace(/^http/, 'ws')
        socket = new WebSocket(origin + '/api/v1/events')
        socket.onopen = () => socket?.send(ticket)
        socket.onmessage = () => {
          if (!stopped) {
            setOnline(true)
            void refresh()
          }
        }
        socket.onclose = reconnect
      } catch {
        reconnect()
      }
    }
    void connect()
    const poll = window.setInterval(refresh, 5000)
    window.addEventListener('focus', refresh)
    return () => {
      stopped = true
      clearTimeout(retry)
      clearInterval(poll)
      socket?.close()
      window.removeEventListener('focus', refresh)
    }
  }, [id, done, sync])

  const target =
    duel &&
    (duel.phase === 'LOBBY'
      ? duel.expiresAt
      : duel.phase === 'COUNTDOWN'
        ? duel.startsAt
        : duel.deadline)
  const seconds = target ? timeLeft(target, now) : 0
  useEffect(() => {
    if (!id || done || seconds > 0) return
    const refresh = () =>
      api<Duel>('/' + id)
        .then(sync)
        .catch(() => setOnline(false))
    void refresh()
    const timer = setInterval(refresh, 1200)
    return () => clearInterval(timer)
  }, [id, done, seconds, sync])

  async function action(fn: () => Promise<void>) {
    setError('')
    setBusy(true)
    try {
      await ensureGuest()
      await fn()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Unable to connect')
    } finally {
      setBusy(false)
    }
  }
  function enter() {
    void action(async () => {
      if (joining) sync(await api<Duel>('/join', { token: invitation(link) }))
      else {
        const created = await api<{ duel: Duel; token: string }>('', {
          difficulty: level,
        })
        setToken(created.token)
        sync(created.duel)
      }
    })
  }
  function send(path: string, body: unknown = {}) {
    return action(async () =>
      sync(await api<Duel>('/' + id + '/' + path, body)),
    )
  }
  const ready = duel?.seat === 1 ? duel.hostReady : duel?.guestReady
  const url = location.origin + location.pathname + '#invite=' + token
  const home = () => location.assign(location.pathname)
  return (
    <>
      <header>
        <button className="wordmark" onClick={home}>
          <Swords /> Code<span>Versus</span>
        </button>
        <div className="nav">
          {duel && !done && (
            <small className={online ? 'on' : ''}>
              ● {online ? 'LIVE' : 'RECONNECTING'}
            </small>
          )}
          <button className="help" onClick={() => help.current?.showModal()}>
            <CircleHelp size={17} /> How to play
          </button>
        </div>
      </header>
      {error && (
        <div role="alert">
          {error}
          <button aria-label="Dismiss" onClick={() => setError('')}>
            <X size={17} />
          </button>
        </div>
      )}
      {!duel ? (
        <main className="home">
          <section className="hero">
            <small>
              <i /> PRIVATE JAVA DUELS
            </small>
            <h1>
              One problem.
              <br />
              <em>Two rivals.</em>
            </h1>
            <p>
              Challenge a friend to a coding duel. First to pass every hidden
              test wins.
            </p>
            <Players />
          </section>
          <section className="panel setup">
            <nav>
              <button
                className={!joining ? 'selected' : ''}
                onClick={() => setJoining(false)}
              >
                <Swords /> Create duel
              </button>
              <button
                className={joining ? 'selected' : ''}
                onClick={() => setJoining(true)}
              >
                <Link2 /> Join duel
              </button>
            </nav>
            <div className="inside">
              <h2>{joining ? 'Join a friend' : 'Set up your duel'}</h2>
              {joining ? (
                <label>
                  Invitation link
                  <input
                    placeholder="Paste invite link"
                    value={link}
                    onChange={(e) => setLink(e.target.value)}
                  />
                </label>
              ) : (
                <>
                  <label>Difficulty</label>
                  <div className="levels">
                    {levels.map((l, i) => (
                      <button
                        key={l}
                        aria-pressed={level === l}
                        onClick={() => setLevel(l)}
                      >
                        <span>
                          {[1, 2, 3].map((n) => (
                            <i
                              key={n}
                              style={{ opacity: n > i + 1 ? 0.24 : 1 }}
                            />
                          ))}
                        </span>
                        {title(l)}
                      </button>
                    ))}
                  </div>
                </>
              )}
              <div className="facts">
                <span>
                  <CodeXml />
                  Language <b>Java 25</b>
                </span>
                <span>
                  <Clock3 />
                  Duration
                  <b aria-live="polite">
                    {joining ? '8–24' : duelMinutes[level]} min
                  </b>
                </span>
              </div>
              <button className="primary" disabled={busy} onClick={enter}>
                {busy
                  ? 'Connecting…'
                  : joining
                    ? 'Join duel'
                    : 'Create invite link'}{' '}
                <ArrowRight />
              </button>
              <div className="muted">
                <LockKeyhole size={14} /> Private room · No account needed
              </div>
            </div>
          </section>
        </main>
      ) : done ? (
        <main className="center panel result">
          <Trophy size={46} />
          <small>{title(duel.phase)}</small>
          <h2>
            {duel.winner
              ? duel.winner === duel.seat
                ? 'You won!'
                : 'Your rival won'
              : duel.phase === 'DRAW'
                ? 'It’s a draw'
                : 'Room ' + duel.phase.toLowerCase()}
          </h2>
          <p>{duel.problem?.title}</p>
          {duel.lastVerdict && <p>Your verdict · {title(duel.lastVerdict)}</p>}
          <button className="primary" onClick={home}>
            New duel <ArrowRight />
          </button>
        </main>
      ) : duel.phase === 'LOBBY' || duel.phase === 'COUNTDOWN' ? (
        <main className="center panel">
          <small>
            PRIVATE ROOM ·{' '}
            {duel.phase === 'LOBBY'
              ? 'EXPIRES IN ' + formatTime(seconds)
              : 'BOTH READY'}
          </small>
          <h2>
            {duel.phase === 'COUNTDOWN'
              ? 'Starting in ' + seconds
              : duel.joined
                ? 'Ready to duel?'
                : 'Invite your rival'}
          </h2>
          <p>Duel time · {duel.durationSeconds / 60} min</p>
          <div className="rivals">
            {[1, 2].map((seat) => (
              <section key={seat}>
                <Knight right={seat === 2} />
                <strong>
                  {duel.seat === seat
                    ? 'You'
                    : duel.joined
                      ? 'Rival'
                      : 'Waiting…'}
                </strong>
                <small>
                  {(seat === 1 ? duel.hostReady : duel.guestReady)
                    ? 'READY'
                    : '—'}
                </small>
              </section>
            ))}
          </div>
          {!duel.joined && token && (
            <button
              className="primary"
              onClick={() =>
                action(async () => {
                  await navigator.clipboard.writeText(url)
                  setCopied(true)
                })
              }
            >
              {copied ? <Check /> : <Copy />}
              {copied ? 'Link copied' : 'Copy invite link'}
            </button>
          )}
          {!duel.joined && !token && (
            <p>
              Your invitation still works. Cancel this room to make a new link.
            </p>
          )}
          {duel.joined && duel.phase === 'LOBBY' && (
            <button
              className="primary"
              disabled={busy || ready}
              onClick={() => send('ready')}
            >
              {ready ? 'Waiting for rival…' : 'Ready up'}
              <Zap />
            </button>
          )}
          {duel.phase === 'LOBBY' && (
            <button
              className="sub"
              disabled={busy}
              onClick={() => send('cancel')}
            >
              Cancel room
            </button>
          )}
        </main>
      ) : (
        duel.problem && (
          <Arena
            duel={duel}
            problem={duel.problem}
            seconds={seconds}
            busy={busy}
            submit={(body) => send('submit', body)}
            forfeit={() => confirm.current?.showModal()}
          />
        )
      )}
      <dialog ref={help}>
        <h2>How to play</h2>
        <p>
          Choose Easy ({duelMinutes.EASY} min), Medium ({duelMinutes.MEDIUM} min)
          or Hard ({duelMinutes.HARD} min) and share the single-use invite link
          with a friend. Both players must ready up before the three-second
          countdown.
        </p>
        <p>
          Write a Java 25 class named Main. Read stdin and print only the
          answer. Run checks the public examples without scoring. Submit goes
          straight to private tests, even if you skip Run. The earliest passing
          submission wins.
        </p>
        <p>
          The clock keeps running if you disconnect. Submissions received before
          time runs out still count while judging finishes. No correct answer
          means a draw.
        </p>
        <button className="primary" onClick={() => help.current?.close()}>
          Got it
        </button>
      </dialog>
      <dialog ref={confirm}>
        <h2>Forfeit this duel?</h2>
        <p>Your rival will win immediately.</p>
        <button
          className="primary"
          onClick={() => {
            confirm.current?.close()
            void send('forfeit')
          }}
        >
          Forfeit duel
        </button>
        <button className="sub" onClick={() => confirm.current?.close()}>
          Keep playing
        </button>
      </dialog>
    </>
  )
}

function Arena({
  duel,
  problem,
  seconds,
  busy,
  submit,
  forfeit,
}: {
  duel: Duel
  problem: Problem
  seconds: number
  busy: boolean
  submit: (body: unknown) => Promise<void>
  forfeit: () => void
}) {
  const key = 'cv-draft-' + duel.id
  const code = useRef(sessionStorage.getItem(key) ?? problem.starterCode)
  const [report, setReport] = useState<SampleRun | null>(null)
  const [running, setRunning] = useState(false)
  const version = useRef(0)
  const clearReport = () => {
    version.current++
    setReport(null)
  }
  const save = (s: string) => {
    clearReport()
    code.current = s
    sessionStorage.setItem(key, s)
  }
  async function run() {
    const started = version.current
    setRunning(true)
    setReport(null)
    try {
      const result = await api<SampleRun>('/' + duel.id + '/run', {
        source: code.current,
      })
      if (started === version.current) setReport(result)
    } catch {
      if (started === version.current)
        setReport({ verdict: 'RUN_UNAVAILABLE', examples: [] })
    } finally {
      setRunning(false)
    }
  }
  const disabled = !seconds || busy || duel.judging
  const canRun = problem.samples.length > 0 && !running && !disabled
  return (
    <main className="arena">
      <div className="bar">
        <strong>{title(problem.difficulty)} · Java 25</strong>
        <b>
          <Clock3 />
          {formatTime(seconds)}
        </b>
        <button disabled={!seconds} onClick={forfeit}>
          <Flag /> Forfeit
        </button>
      </div>
      <article className="panel">
        <h2>{problem.title}</h2>
        {problem.statementMarkdown
          .split('\n')
          .map((line, i) =>
            line.startsWith('## ') ? (
              <h3 key={i}>{line.slice(3)}</h3>
            ) : (
              <p key={i}>
                {line
                  .split('`')
                  .map((part, j) =>
                    j % 2 ? <code key={j}>{part}</code> : part,
                  )}
              </p>
            ),
          )}
        {problem.samples.map((s, i) => (
          <section key={i}>
            <h3>Example {i + 1}</h3>
            <small>INPUT</small>
            <pre>{s.input}</pre>
            <small>OUTPUT</small>
            <pre>{s.output}</pre>
          </section>
        ))}
      </article>
      <section className="panel workspace">
        <div className="file">
          <CodeXml /> Main.java
        </div>
        <Suspense fallback={<p>Opening editor…</p>}>
          <Editor initial={code.current} save={save} />
        </Suspense>
        {report && (
          <SampleResults
            report={report}
            problem={problem}
            close={clearReport}
          />
        )}
        <div className="submit">
          <span role="status">
            {duel.phase === 'RESOLVING'
              ? 'Resolving submissions…'
              : busy || duel.judging
                ? 'Judging…'
                : duel.lastVerdict === 'INFRASTRUCTURE_ERROR'
                  ? 'Judge unavailable. Retry shortly.'
                  : duel.lastVerdict
                    ? title(duel.lastVerdict)
                    : 'Run checks examples only'}
          </span>
          <button
            className="run"
            disabled={!canRun}
            onClick={run}
            title="Check public examples without submitting"
          >
            <Play size={16} /> {running ? 'Running…' : 'Run'}
          </button>
          <button
            className="primary"
            disabled={disabled}
            onClick={() => {
              clearReport()
              void submit({
                source: code.current,
                requestId: crypto.randomUUID(),
              })
            }}
          >
            Submit <ArrowRight />
          </button>
        </div>
      </section>
    </main>
  )
}

function SampleResults({
  report,
  problem,
  close,
}: {
  report: SampleRun
  problem: Problem
  close: () => void
}) {
  const passed = report.examples.filter((e) => e.verdict === 'ACCEPTED').length
  const unavailable = ['INFRASTRUCTURE_ERROR', 'RUN_UNAVAILABLE'].includes(
    report.verdict,
  )
  return (
    <section className="sample-results" aria-label="Example results">
      <div className="sample-heading">
        <strong
          role="status"
          className={report.verdict === 'ACCEPTED' ? 'on' : 'failed'}
        >
          {unavailable
            ? 'Run unavailable. Try again.'
            : report.examples.length
              ? passed + ' / ' + report.examples.length + ' examples passed'
              : title(report.verdict)}
        </strong>
        <button aria-label="Close results" onClick={close}>
          <X />
        </button>
      </div>
      {report.examples.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Example</th>
              <th>Expected</th>
              <th>Your output</th>
            </tr>
          </thead>
          <tbody>
            {report.examples.map((result, i) => {
              const ok = result.verdict === 'ACCEPTED'
              return (
                <tr key={i}>
                  <th scope="row" className={ok ? 'on' : 'failed'}>
                    {i + 1} · {ok ? 'Passed' : title(result.verdict)}
                  </th>
                  <td>
                    <pre>{problem.samples[i].output}</pre>
                  </td>
                  <td>
                    <pre>{result.output || 'No output'}</pre>
                    {result.truncated && 'Preview truncated'}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      )}
    </section>
  )
}

createRoot(document.getElementById('root')!).render(<App />)
