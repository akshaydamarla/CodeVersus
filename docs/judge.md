# Java judge boundary

The application creates a JavaJudge.Job from a validated UTF-8 source file (at most 64 KiB) and the match's pinned suite ID and version. Limits are per case. The trusted worker compiles Main.java once without annotation processing. Each case starts a fresh isolated Java process with stdin for that case only. Expected answers stay outside the player environment.

**Run** uses a separate SampleJob factory that selects only the pinned active suite's public examples in case order. It checks all examples and returns per-example verdicts and up to 4,096 characters of stdout per example to the requesting player. Comparison uses full output within the worker limit. Run creates no submission receipt and sends no results to the opponent.

**Submit** works independently of Run and uses only non-sample cases. The worker returns no player output for a submission.

An accepted submission passes every judging case. Stop at the first compile, runtime, time, output or comparison failure. EXACT compares the complete output. IGNORE_TRAILING_WHITESPACE ignores line-ending differences and trailing whitespace on each line and at EOF. TOKENS compares whitespace-delimited tokens in order. Never include source, compiler output, case data or raw streams in logs or browser events.

A missing worker, failed sandbox startup, protocol failure or interrupted execution is an infrastructure error. It cannot produce a win or a player failure. No fallback may run source in the API process or directly on the host.

## Local proof

Pull the exact Temurin 25 image with `docker pull eclipse-temurin@sha256:4b8048a40721206a8880e8cd3a6a699fb3d94be4afb5c8ff587bbd8b303149a1`. From backend run `./mvnw -B clean -Dtest=DockerWorkerIT test` with JDK 25 and a running Docker daemon. This explicit suite exercises the actual containers. The standard build needs no Docker access.

Enable only on a trusted development machine using `CODEVERSUS_LOCAL_JUDGE=true` from the backend directory with target/classes built. Spring sends a length-prefixed job to a separate Java worker over pipes. The worker starts a disposable nonroot compiler and one fresh container per private input. Only the compiled JAR and one stdin stream enter each runtime. No volumes, network, credentials, writable root, capabilities or container logs are provided. Writable scratch space is limited to tmpfs. Each run gets one CPU, 64 processes, a 64 KiB cap per output stream, the suite memory and time limits, and a watchdog for Docker overhead. Two local jobs may run concurrently. The server marks a receipt stalled after 120 seconds, beyond the 100-second worker watchdog.

Docker shares a kernel. This opt-in adapter requires a trusted local Docker daemon and is for private development only. Never expose the Docker socket to the web or run this adapter on the public API host. A missing worker returns INFRASTRUCTURE_ERROR. The production service must fail closed until a dedicated isolation provider is approved and tested.
