# ⚔️ CodeVersus

[![Backend CI](https://github.com/akshaydamarla/CodeVersus/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/akshaydamarla/CodeVersus/actions/workflows/backend-ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A real-time 1v1 coding duel platform for DSA practice. Two players get the same
problem and race to solve it before the timer runs out. The first version focuses
on **private matches**: create a room, share an invite link with a friend, and
duel in Java.

> **Status: early development.** The backend foundation and the problem catalog
> work today. The judge, matches, and frontend are still being built. See the
> [roadmap](#roadmap).

## How a duel will work

1. Create a private match and share the invite link.
2. Your friend joins as a guest, and both players mark themselves ready.
3. Both players see the same problem and have **8 minutes** to solve it.
4. Submissions run in an isolated judge against hidden test cases.
5. The first Accepted submission wins. If nobody solves it, the match is a draw.

The server owns the clock and decides the winner, so the browser is never trusted.

## What works today

- Spring Boot REST API serving a problem catalog from PostgreSQL
- Versioned database schema with Flyway migrations
- A data model for problems, versioned test suites, and test cases
- One seeded problem with a full test suite and statement
- Consistent JSON error responses
- Unit, web-layer, and integration tests (the integration tests run against real PostgreSQL)
- GitHub Actions CI that builds and tests every pull request

## Tech stack

| Layer     | Technology                                              |
| --------- | ------------------------------------------------------- |
| Backend   | Java 25, Spring Boot 4.1, Spring Data JPA / Hibernate   |
| Database  | PostgreSQL 15, Flyway migrations                        |
| Testing   | JUnit 5, Mockito, MockMvc, AssertJ                      |
| CI        | GitHub Actions (with a PostgreSQL service container)    |
| Planned   | React + TypeScript, WebSockets, an isolated judge       |

## Getting started

### Prerequisites

- JDK 25 or newer (the project includes the Maven wrapper)
- PostgreSQL 15 or newer, running locally

### 1. Create the database

Run these in `psql` or pgAdmin, one statement at a time:

```sql
CREATE USER codeversus WITH PASSWORD 'codeversus';
CREATE DATABASE codeversus OWNER codeversus;
```

### 2. Run the backend

```bash
cd backend
./mvnw spring-boot:run
```

Flyway creates the schema and seed data on startup. The API runs on
`http://localhost:8080`.

### 3. Try it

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

### 4. Run the tests

```bash
cd backend
./mvnw test
```

The integration tests use your real local PostgreSQL, so keep it running.

### Configuration

The defaults match the local setup above. Override them with environment variables:

| Variable      | Default                                    |
| ------------- | ------------------------------------------ |
| `DB_URL`      | `jdbc:postgresql://localhost:5432/codeversus` |
| `DB_USERNAME` | `codeversus`                               |
| `DB_PASSWORD` | `codeversus`                               |
| `PORT`        | `8080`                                     |

## Data model

```
problems ──< problem_test_suites ──< problem_test_cases
```

- A **problem** has a title, slug, difficulty, topics, and a Markdown statement.
- A **test suite** is a versioned set of checks for one problem, with time and
  memory limits and an output comparison mode. A partial unique index guarantees at
  most one `ACTIVE` suite per problem.
- A **test case** is an input and an expected output, marked as a visible sample or
  a hidden case.

A match will record the suite version it was judged with, so fixing a test later
never changes the meaning of a finished match.

## Design decisions

- **Flyway owns the schema.** Hibernate only validates it (`ddl-auto=validate`), so
  an entity that drifts from the tables stops the app at startup.
- **DTOs separate the API from the database model.** Internal fields never leak.
- **One error format.** Client mistakes get specific messages. Unexpected errors are
  logged server-side and never exposed to clients.
- **Judging with stdin/stdout programs.** One runner can serve every language, and
  adding a problem means adding test data, not code.
- **Original problems only.** No scraped content and no dependency on third-party
  problem services.

## Project structure

```
backend/
  src/main/java/com/codeversus/backend/
    controller/   REST endpoints
    service/      business logic
    repository/   Spring Data JPA repositories
    model/        JPA entities
    dto/          API response types
    exception/    centralized error handling
    enums/        shared enums
  src/main/resources/db/migration/   Flyway migrations
.github/workflows/                   CI
```

## Roadmap

**Done**
- [x] Spring Boot backend with PostgreSQL and Flyway
- [x] Problem catalog API with difficulty filter
- [x] Problem detail endpoint with a statement, sample cases and Java skeleton
- [x] Versioned test suites and test cases, with one seeded suite
- [x] Consistent error handling, DTOs, and environment-based configuration
- [x] Unit, web-layer, and integration tests, plus CI

**Next**
- [ ] Judge service for Java submissions, with isolated execution
- [ ] Guest players
- [ ] Private matches with invite links
- [ ] Real-time match events (WebSockets), server-controlled 8-minute timer, single winner
- [ ] React frontend
- [ ] Deployment (Render and Neon)

**Later**
- [ ] Public matchmaking
- [ ] More languages
- [ ] Accounts and rankings

## License

[MIT](LICENSE)