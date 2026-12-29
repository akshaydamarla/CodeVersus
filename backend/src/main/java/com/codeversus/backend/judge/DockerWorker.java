package com.codeversus.backend.judge;

import static com.codeversus.backend.judge.JavaJudge.Verdict.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.codeversus.backend.enums.ComparisonMode;
import com.codeversus.backend.judge.JavaJudge.ExampleResult;
import com.codeversus.backend.judge.JavaJudge.Verdict;

/** Standalone child process. The Docker CLI is never mounted in the player environment. */
public final class DockerWorker {
	private static final String IMAGE = "eclipse-temurin@sha256:4b8048a40721206a8880e8cd3a6a699fb3d94be4afb5c8ff587bbd8b303149a1";
	private static final String COMPILE = """
			cat > Main.java &&
			javac -J-XX:ActiveProcessorCount=1 -J-Xmx192m -proc:none -d classes Main.java || exit 42
			jar -J-XX:ActiveProcessorCount=1 cf solution.jar -C classes . && cat solution.jar || exit 125
			""";
	private static final String RUN = """
			head -c "$1" > solution.jar || exit 125
			timeout -k 0.2 "$2" java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xms8m \
			  -XX:MaxRAMPercentage=60 -cp solution.jar Main
			case $? in 0) exit 0 ;; 124) exit 124 ;; *) exit 42 ;; esac
			""";

	private DockerWorker() {}

	public static void main(String[] args) throws IOException {
		List<ExampleResult> results = new ArrayList<>();
		Verdict verdict;
		try (var input = new DataInputStream(System.in)) {
			verdict = evaluate(input, results);
		} catch (Exception failure) {
			results.clear();
			verdict = INFRASTRUCTURE_ERROR;
		}
		try (var out = new DataOutputStream(System.out)) {
			out.writeUTF(verdict.name());
			out.writeInt(results.size());
			for (var result : results) {
				out.writeUTF(result.verdict().name());
				out.writeUTF(result.output());
				out.writeBoolean(result.truncated());
			}
		}
	}

	private static byte[] read(DataInputStream input) throws IOException {
		int size = input.readInt();
		if (size < 1 || size > 8_388_608) throw new IOException();
		var bytes = new byte[size];
		input.readFully(bytes);
		return bytes;
	}

	private static Verdict evaluate(DataInputStream in, List<ExampleResult> results) throws Exception {
		boolean samples = in.readBoolean();
		int time = in.readInt(), memory = in.readInt();
		var mode = ComparisonMode.valueOf(in.readUTF());
		byte[] source = read(in);
		int count = in.readInt();
		if (source.length > JavaJudge.MAX_SOURCE_BYTES || count < 1 || time < 1 || time > 10000
				|| memory < 128 || memory > 512) return INFRASTRUCTURE_ERROR;

		var build = run(true, 384, 15000, source, new byte[0]);
		if (build.verdict != null) return build.verdict;
		Verdict overall = ACCEPTED;
		for (int i = 0; i < count; i++) {
			byte[] stdin = read(in);
			String answer = new String(read(in), UTF_8);
			var result = run(false, memory, time, build.stdout, stdin);
			String actual = result.stdout == null ? "" : new String(result.stdout, UTF_8);
			Verdict verdict = result.verdict;
			if (verdict == null) verdict = OutputComparison.matches(mode, answer, actual) ? ACCEPTED : WRONG_ANSWER;
			if (!samples) {
				if (verdict != ACCEPTED) return verdict;
				continue;
			}
			// Compare complete stdout before trimming the preview. No stderr or compiler output crosses the pipe.
			int end = Math.min(4096, actual.length());
			results.add(new ExampleResult(verdict, actual.substring(0, end), end < actual.length()));
			if (overall == ACCEPTED || verdict == INFRASTRUCTURE_ERROR) overall = verdict;
		}
		return overall;
	}

	private record Result(Verdict verdict, byte[] stdout) {}

	private static Result run(boolean compile, int memory, int time, byte[] payload, byte[] stdin) throws Exception {
		String name = "cv-job-" + UUID.randomUUID();
		String ram = memory + "m";
		var command = new ArrayList<>(List.of("docker", "run", "--rm", "-i", "--name", name,
				"--pull=never", "--network=none", "--cpus=1", "--memory=" + ram, "--memory-swap=" + ram,
				"--pids-limit=64", "--read-only", "--cap-drop=ALL", "--security-opt=no-new-privileges",
				"--user=65534:65534", "--log-driver=none", "--ulimit", "nofile=128:128",
				"--tmpfs=/work:rw,noexec,nosuid,nodev,size=16m,mode=1777",
				"--tmpfs=/tmp:rw,noexec,nosuid,nodev,size=8m,mode=1777",
				"--workdir=/work", "--entrypoint=/bin/sh", IMAGE, "-c", compile ? COMPILE : RUN,
				"worker", Integer.toString(payload.length), Double.toString(time / 1000.0)));
		Process process = new ProcessBuilder(command).start();
		var cleanup = new Thread(() -> remove(name));
		Runtime.getRuntime().addShutdownHook(cleanup);
		boolean done = false;
		try {
			var overflow = new AtomicBoolean();
			var stdout = new ByteArrayOutputStream();
			var out = drain(process, process.getInputStream(), stdout, compile ? 1048576 : 65536, overflow);
			var err = drain(process, process.getErrorStream(), OutputStream.nullOutputStream(), 65536, overflow);
			Thread.startVirtualThread(() -> {
				try (var stream = process.getOutputStream()) {
					stream.write(payload);
					stream.write(stdin);
				} catch (IOException ignored) {
					// Programs may exit without consuming all of stdin.
				}
			});
			if (!process.waitFor(time + 5000L, TimeUnit.MILLISECONDS)) return new Result(INFRASTRUCTURE_ERROR, null);
			out.join(1000);
			err.join(1000);
			if (overflow.get()) return new Result(OUTPUT_LIMIT_EXCEEDED, null);
			if (out.isAlive() || err.isAlive()) return new Result(INFRASTRUCTURE_ERROR, null);
			done = true;
			if (process.exitValue() == 125) System.err.println("Docker startup failure");
			var verdict = switch (process.exitValue()) {
				case 0 -> null;
				case 42, 137 -> compile ? COMPILE_ERROR : RUNTIME_ERROR;
				case 124 -> TIME_LIMIT_EXCEEDED;
				default -> INFRASTRUCTURE_ERROR;
			};
			return new Result(verdict, stdout.toByteArray());
		} finally {
			if (!done) {
				process.destroyForcibly();
				remove(name);
			}
			Runtime.getRuntime().removeShutdownHook(cleanup);
		}
	}

	private static Thread drain(Process process, InputStream stream, OutputStream sink, int max, AtomicBoolean overflow) {
		return Thread.startVirtualThread(() -> {
			try (stream) {
				int remaining = max;
				byte[] buffer = new byte[8192];
				for (int n; (n = stream.read(buffer)) != -1;) {
					remaining -= n;
					if (remaining < 0) {
						overflow.set(true);
						process.destroyForcibly();
						return;
					}
					sink.write(buffer, 0, n);
				}
			} catch (IOException ignored) {
				process.destroyForcibly();
			}
		});
	}

	private static void remove(String name) {
		try {
			var cleanup = new ProcessBuilder("docker", "rm", "-f", name)
					.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
			if (!cleanup.waitFor(5, TimeUnit.SECONDS)) cleanup.destroyForcibly();
		} catch (IOException | InterruptedException failure) {
			System.exit(1);
		}
	}
}
