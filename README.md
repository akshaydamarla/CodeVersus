# ⚔️ CodeVersus

[![Backend CI](https://github.com/akshaydamarla/CodeVersus/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/akshaydamarla/CodeVersus/actions/workflows/backend-ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A real-time 1v1 coding duel platform for DSA practice. Two players get the same
problem and race to solve it before the timer runs out. The first version focuses
on **private matches**. Create a room, share an invite link with a friend, and
duel in Java.


**Local V1** includes a React and TypeScript arena, Spring Boot API, PostgreSQL 15, Flyway V9 and an opt-in local Java 25 judge. Twelve problems are playable, four per difficulty. See the [deployment plan](docs/deployment.md) for the outstanding hosted worker decision.

## How a duel works

1. Create an invite, then open it in a separate browser profile. The single-use link and lobby expire in 15 minutes. The server stores only a hash of the invite.
2. Both guests click Ready up. After a three-second countdown they receive the same problem. Each match pins the suite version and lasts 480 seconds.
3. Submit a Java class named `Main` using stdin and stdout. Samples are illustrations. Only private cases count. Drafts stay in the tab’s session storage.
4. The server records submissions under a match lock. Only submissions recorded strictly before the deadline count. The earliest passing receipt wins, even if another verdict arrives first. A pending earlier receipt delays the result. A lost worker becomes an infrastructure error after 120 seconds.
5. Refresh or reconnect in the same profile to recover state. Time keeps running. Forfeiting immediately awards the other player the win. If nobody solves the problem, the match ends in a draw.

## Run locally

Use JDK 25, PostgreSQL 15, Node 24, Docker with Linux containers and Chrome for the browser test. Start with an empty dedicated database owned by the existing application role. Flyway applies migrations on startup. Use separate test databases, as integration tests create synthetic duel rows.

Set `SPRING_DATASOURCE_URL` to the dedicated local JDBC URL. Configure the existing role through your local environment using `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`. Keep local credentials out of shell history and hosted environments.

### Backend and judge

Run from the repository root with Docker running. Keep the API on loopback. The [judge notes](docs/judge.md) describe the container limits, image and trust boundary.

```sh
cd backend
docker pull eclipse-temurin@sha256:4b8048a40721206a8880e8cd3a6a699fb3d94be4afb5c8ff587bbd8b303149a1
./mvnw -B clean verify
CODEVERSUS_LOCAL_JUDGE=true SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080 ./mvnw spring-boot:run
```

The worker resolves compiled classes relative to `backend/`. With the local judge disabled, the API reports an infrastructure error on submission. It never falls back to executing player source directly.

### Frontend

In a second terminal run

```sh
cd frontend
npm ci
npm run dev -- --strictPort
```

Open [CodeVersus](http://127.0.0.1:5173). Vite forwards HTTP and WebSocket requests under `/api` to the API on port 8080.

## Verification

With both servers stopped, run the full backend suite on a test database. The explicit pattern adds the isolated Docker checks to the standard Maven tests. For an upgrade check, start with a fresh database and first run `SPRING_FLYWAY_TARGET=8 ./mvnw -B -Dtest=BackendApplicationTests test` inside backend, then run the full suite without the target.

```sh
(cd backend && ./mvnw -B clean verify '-Dtest=*Test,*Tests,*IT')
(cd frontend && npm test && npm run build)
```

With the local API, Docker judge and frontend running, use `node frontend/tests/duel.mjs` to run a real Chrome match. It uses independent guest profiles, rejects an outsider, verifies a shared problem and clock, checks a wrong answer, restores an editor draft, submits a passing solution and verifies the result after refresh. This creates a match in the configured local database.

## API

`GET /api/v1/health` checks that the service responds. All duel mutations require the `X-CodeVersus` header set to `1`. Under `/api/v1/duels`, POST to `/guest` to establish an HttpOnly guest cookie, POST to the collection with a difficulty to create a room and POST to `/join` with the invite token to enter it. GET `/active` or `/{id}` to recover your snapshot. POST actions under `/{id}` include `ready`, `cancel`, `forfeit`, `submit` and `ticket`. A submission has a UUID `requestId` and a UTF-8 `source` of at most 64 KiB. Reuse the same ID for a retry.

The first message on `/api/v1/events` must contain a short-lived single-use ticket obtained by a member. A refresh event tells the client to refetch its own snapshot. The server sends neither player source nor judging inputs, outputs or diagnostics to clients.

### Problem catalog

```
GET /api/v1/problems
GET /api/v1/problems?difficulty=EASY
GET /api/v1/problems/{id}
```

Example problem in the list response:

```json
{
  "id": 1,
  "title": "Pair With Target Sum",
  "slug": "pair-with-target-sum",
  "difficulty": "EASY",
  "topics": ["array", "hash-map"],
  "referenceUrl": null
}
```

Use an ID from the list to call `GET /api/v1/problems/{id}`. The detail
response keeps the summary fields and adds three fields.

| Field | Contents |
| --- | --- |
| `statementMarkdown` | Markdown text or `null` for an unfinished problem |
| `samples` | Ordered public examples from the active suite, each with `input` and `output` |
| `starterCode` | A Java `Main` class with an empty `main` method |

An enabled problem with no active suite returns an empty sample array. A missing
or disabled problem returns 404. The list endpoint still returns summaries only.

For Pair With Target Sum, the sample array is

```json
[
  {"input": "4 9\n2 7 11 15\n", "output": "0 1\n"},
  {"input": "3 6\n3 2 4\n", "output": "1 2\n"}
]
```

Every error uses the same shape.

```json
{
  "timestamp": "2026-12-21T09:30:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Problem not found with id: 99"
}
```


## Data and code

The backend separates public DTOs, controllers, transactional services, repositories and the judge. Hibernate validates the schema with open-in-view disabled. Flyway owns schema and seed changes. The public catalog includes enabled placeholders. Duel selection requires a statement and a complete active suite. The test source tree contains reference solutions and the opt-in worker tests. The React client and two-browser check live under `frontend/`.

## License

[MIT](LICENSE)
