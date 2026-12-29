# Java judge boundary

The application creates a JavaJudge.Job from a validated UTF-8 source file (at most 64 KiB) and the match's pinned suite ID and version. Only the ordered non-sample cases are judged. Limits are per case. The trusted worker compiles Main.java once without annotation processing. Each case starts a fresh isolated Java process with stdin for that case only. Expected answers stay outside the player environment.

An accepted submission passes every case. Stop at the first compile, runtime, time, output or comparison failure. EXACT compares the complete output. IGNORE_TRAILING_WHITESPACE ignores line-ending differences and trailing whitespace on each line and at EOF. TOKENS compares whitespace-delimited tokens in order. Only the verdict can reach a player. Never include source, compiler output, case data or raw streams in logs or browser events.

A missing worker, failed sandbox startup, protocol failure or interrupted execution is an infrastructure error. It cannot produce a win or a player failure. No fallback may run source in the API process or directly on the host.
