# CodeVersus

[![Backend CI](https://github.com/akshaydamarla/CodeVersus/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/akshaydamarla/CodeVersus/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/akshaydamarla/CodeVersus/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/akshaydamarla/CodeVersus/actions/workflows/frontend-ci.yml)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Challenge a friend to a timed Java duel. Both players get the same problem, write their own solution and race to pass every judging case. No account is required.

**V1 runs locally.** The API, editor, private matches and Docker judge have been tested together. There is no hosted game yet. The [deployment plan](docs/deployment.md) covers Vercel, Render, Neon and the separate worker needed for a hosted beta.

![Create a private Java duel and choose a difficulty](docs/screenshots/home.png)

[Local setup](#local-setup) · [How to play](#how-to-play) · [Architecture](#architecture) · [API](#api) · [Verification](#verification) · [Roadmap](#roadmap)

## How to play

1. Choose **Easy (8 minutes)**, **Medium (16 minutes)** or **Hard (24 minutes)** and create an invitation. The link works once. The lobby expires 15 minutes after creation.
2. Share the link with a friend. On one computer, use a separate browser profile or a private window for the second player. Two regular tabs share the same guest cookie.
3. Both players click **Ready up**. After a three-second countdown the problem appears and the server clock starts. Both players get the duration saved when the room was created.
4. The Java 25 starter includes `import java.util.*;` above `public class Main`. Read standard input and print just the answer. **Run** checks both public examples and shows expected and actual output only to you. Editing clears those results. **Submit** sends the solution straight to the judging cases, even if you skipped Run. Only Submit can win a match.
5. The earliest submission that passes every judging case wins. A submission must reach the server and be recorded strictly before the deadline. The judge can finish later. If neither player solves the problem, the duel ends in a draw.

Disconnects leave the clock running. Reload the same tab to recover the editor draft and current match state. A forfeit awards the other player the win immediately.

![First Beacon problem and Java editor in a live local match](docs/screenshots/arena.png)

<details>
<summary>Mobile arena at 390 pixels wide</summary>

<img src="docs/screenshots/mobile.png" alt="Stacked problem statement and Java editor on mobile" width="320">

</details>

## Architecture

```mermaid
flowchart LR
    A[Host browser] <-->|HTTP and WebSocket| API[Spring Boot]
    B[Guest browser] <-->|HTTP and WebSocket| API
    API <-->|Row locks and receipts| DB[(PostgreSQL)]
    API <-->|Job and verdict over pipes| W[Local Java worker]
    W --> C[Disposable compiler container]
    W --> R[Fresh container per case]
```

| Layer | Technology and responsibility |
| --- | --- |
| [Frontend](frontend/src) | React 19, TypeScript, Vite and CodeMirror 6. Invitation, lobby, countdown, editor, verdicts and results. |
| [Backend](backend/src/main/java/com/codeversus/backend) | Java 25, Spring Boot 4.1, Spring MVC and WebSockets. Controllers expose DTOs. Services enforce match rules. |
| [Persistence](backend/src/main/resources/db/migration) | PostgreSQL 15, Flyway V1–V10, Spring Data JPA and JDBC. Each duel pins a problem, suite version and duration. |
| [Local judge](docs/judge.md) | A separate Java process starts a nonroot Docker compiler and one fresh runtime per case. Network access is disabled. CPU, memory, processes, time, scratch space and output are bounded. |
| [Tests](backend/src/test/java/com/codeversus/backend) | JUnit, AssertJ, Mockito, MockMvc, real PostgreSQL, Node’s test runner and Playwright with Chrome. |

**Fairness.** A database constraint reserves one active seat per guest. The API takes a match row lock to record submission order and to finalize a result. Judging runs outside the lock. A later accepted solution waits for earlier verdicts. A stalled receipt becomes an infrastructure error after 120 seconds when the server next resolves the match.

**Privacy.** The database stores invitation hashes and submission receipts. Guest snapshots contain only that guest's verdict, shared problem data and match state. A WebSocket event prompts a fresh authorized read. Source, raw compiler messages and judging streams stay out of responses.

**Catalog.** A fresh database has 14 enabled catalog entries. Twelve are playable, four at each difficulty. Each playable suite has two public examples and four judging cases. The remaining placeholders stay browsable. The API hides judging cases, but seed data in this repository is readable by anyone with repository access. Use separate confidential cases before running a public competition.

## Local setup

Install JDK 25, PostgreSQL 15, Node.js 24 with npm, and Docker with Linux containers. Use Chrome for the optional browser test. The Maven wrapper is included. Run the following shell commands from the repository root in a POSIX shell.

### 1. Configure PostgreSQL

Use a dedicated database owned by your local application role. If that role is already configured for the PostgreSQL command-line tools and the database does not exist, create it with `createdb codeversus_dev`. Create a separate `codeversus_test` database for automated tests.

Configure the database role through your local environment or secret manager. Keep credentials out of the repository and shell history. The examples below assume PostgreSQL listens on port 5432. Flyway applies the migrations automatically on startup.

| Variable | Where to set it | Purpose |
| --- | --- | --- |
| `DB_URL` | Spring Boot | PostgreSQL JDBC URL. Use a direct Neon connection with TLS for a future hosted API. |
| `DB_USERNAME`, `DB_PASSWORD` | Spring Boot only | Database role and password. The password can be omitted if local PostgreSQL permits passwordless access. |
| `PORT` | Spring Boot | HTTP port. Defaults to 8080. Render provides its own value. |
| `CODEVERSUS_LOCAL_JUDGE` | Local Spring Boot only | Set to `true` to run the development worker. Leave disabled on Render. |
| `CODEVERSUS_CLIENT_ORIGIN` | Future Render API | Exact HTTPS origin of the Vercel frontend for WebSockets. |
| `VITE_WS_ORIGIN` | Future Vercel build | Public Render WebSocket origin, such as `wss://example.onrender.com`, without a trailing slash. [Vercel configuration](frontend/vercel.ts) derives the HTTPS API rewrite from the same host. |

Spring's standard `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` overrides also work. Keep database credentials off Vercel. Leave both hosted origins unset for local development.

### 2. Start the API and local judge

Start Docker, then run

```sh
docker pull eclipse-temurin@sha256:4b8048a40721206a8880e8cd3a6a699fb3d94be4afb5c8ff587bbd8b303149a1
cd backend
export DB_URL=jdbc:postgresql://127.0.0.1:5432/codeversus_dev
export CODEVERSUS_LOCAL_JUDGE=true
export SERVER_ADDRESS=127.0.0.1
export SERVER_PORT=8080
./mvnw spring-boot:run
```

Check [API health](http://127.0.0.1:8080/api/v1/health) and the [catalog](http://127.0.0.1:8080/api/v1/problems). The worker launches on demand from `backend/target/classes`. Keep Docker running. A disabled or unavailable judge returns `INFRASTRUCTURE_ERROR`. Only enable this adapter for private local testing.

### 3. Start the client

In another terminal run

```sh
cd frontend
npm ci
npm run dev -- --strictPort
```

Open [CodeVersus on port 5173](http://127.0.0.1:5173/). Vite proxies HTTP and WebSocket requests to the local API. Use the same hostname in both browser profiles so the invitation and guest sessions work consistently.

## API

All paths below start with `/api/v1`. Send JSON and the header `X-CodeVersus: 1` with duel mutations. Retain the HttpOnly guest cookie in the same browser profile.

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/health` | Service status. Check the catalog separately to exercise PostgreSQL. |
| GET | `/problems` | Enabled summaries. Optionally filter with `?difficulty=EASY`, `MEDIUM` or `HARD`. |
| GET | `/problems/{id}` | Numeric ID lookup. Adds `statementMarkdown`, ordered `samples` and Java `starterCode`. |
| POST | `/duels/guest` | Establish a guest cookie. Returns 204. |
| POST | `/duels` | Create a room with a `difficulty`. Returns a snapshot with `durationSeconds` (480, 960 or 1440) and a single-use invitation token. |
| POST | `/duels/join` | Redeem the invitation with its `token`. |
| GET | `/duels/active`, `/duels/{id}` | Recover the current duel or read a member-specific snapshot. |
| POST | `/duels/{id}/ready` | Mark your seat ready. Retries preserve the original countdown. |
| POST | `/duels/{id}/cancel` | Close the room before countdown. |
| POST | `/duels/{id}/run` | Check `source` against the pinned public examples during play. Returns per-example verdicts and bounded output. No submission receipt is created. |
| POST | `/duels/{id}/submit` | Send a UUID `requestId` and UTF-8 `source` up to 64 KiB. Reuse the ID for retries. |
| POST | `/duels/{id}/forfeit` | Concede an ongoing match. |
| POST | `/duels/{id}/ticket` | Obtain a single-use socket ticket valid for 30 seconds. |

Connect to `ws://127.0.0.1:5173/api/v1/events` and send the ticket as the first text message within ten seconds. Each `refresh` message prompts a new snapshot request. Reconnect with a fresh ticket after a disconnect.

Malformed IDs return 400. Missing problems and unauthorized room lookups return 404. Conflicting match actions return 409. API errors include `timestamp`, `status`, `error` and `message`.

## Verification

Run the build in a separate checkout or stop the local application first. Maven clean removes the compiled classes that the live judge needs. Use a dedicated test database because integration tests insert synthetic matches.

```sh
export DB_URL=jdbc:postgresql://127.0.0.1:5432/codeversus_test
(cd backend && ./mvnw -B clean verify)
(cd backend && ./mvnw -B clean verify '-Dtest=*Test,*Tests,*IT')
(cd frontend && npm ci && npm test && npm run build)
```

The second Maven command includes the Docker verdict and reference tests. For the upgrade path, use another empty test database, run `SPRING_FLYWAY_TARGET=9 ./mvnw -B -Dtest=BackendApplicationTests test` inside `backend/`, then run verification without the target.

With the local judge and both servers running, execute `node frontend/tests/duel.mjs` from the repository root. The test checks the timers and starter code at all three difficulties in two independent Chrome contexts. It also checks outsider access, sample output, direct submission, wrong answers, draft recovery, the server clock and a persistent winner.

| Local V1 check | Observed result |
| --- | --- |
| Backend including Docker checks | 70 passed, zero failures or skips |
| Flyway | Fresh install through V10 and upgrade from V9 passed |
| Reference solutions | All 12 passed inside the worker, including maximum-size inputs |
| Frontend | Five tests passed, TypeScript and Vite production build passed |
| Browser duel | Two independent guests, wrong answer, refresh recovery, accepted solution and one winner |

GitHub Actions runs `build-and-test` and `frontend-build-and-test` on pull requests into `main` and pushes to `main`. The backend job creates a disposable PostgreSQL 15 instance with a fresh password and runs the Docker tests. The frontend job installs locked dependencies, runs the Node tests and builds the production assets. The two-browser check runs separately on a live local stack. The table reports local results only.

## Roadmap

- [x] Versioned problem catalog and twelve playable problems
- [x] Private guest duels, Java judging, live updates and reconnect recovery
- [x] Desktop and mobile layouts with a Java editor
- [ ] Provision confidential competition cases and validate an isolated hosted judge
- [ ] Verify quotas, cold starts, abuse controls and recovery on the proposed free tiers
- [ ] Deploy a private beta after review and approval

## License

[MIT](LICENSE)
