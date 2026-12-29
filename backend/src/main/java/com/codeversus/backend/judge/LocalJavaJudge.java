package com.codeversus.backend.judge;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "codeversus.local-judge", havingValue = "true")
public class LocalJavaJudge implements JavaJudge {
	private final Semaphore slots = new Semaphore(2);

	@Override
	public Verdict evaluate(Job job) {
		return execute(job, false).verdict();
	}

	@Override
	public Report runSamples(JudgeJobs.SampleJob samples) {
		return execute(samples.job(), true);
	}

	private Report execute(Job job, boolean samples) {
		if (!slots.tryAcquire()) return Report.failure();
		Process worker = null;
		try {
			var command = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
					"-Xmx96m", "-cp", "target/classes", DockerWorker.class.getName());
			String path = System.getenv("PATH");
			command.environment().clear();
			command.environment().put("PATH", path);
			// Do not inherit registry credentials or proxy settings from the user's Docker config.
			command.environment().put("DOCKER_CONFIG", "/var/empty");
			worker = command.redirectError(ProcessBuilder.Redirect.INHERIT).start();
			Process process = worker;
			// Drain while the worker is running, even if its report exceeds the OS pipe buffer.
			var reader = new FutureTask<>(() -> read(process, samples ? job.tests().size() : 0));
			Thread.startVirtualThread(reader);
			Thread writer = Thread.startVirtualThread(() -> {
				try (var out = new DataOutputStream(process.getOutputStream())) {
					out.writeBoolean(samples);
					out.writeInt(job.timeLimitMs());
					out.writeInt(job.memoryLimitMb());
					out.writeUTF(job.comparison().name());
					write(out, job.source());
					out.writeInt(job.tests().size());
					for (var input : job.tests()) {
						write(out, input.stdin());
						write(out, input.expected());
					}
				} catch (IOException ignored) {
					// An early verdict can close the input pipe.
				}
			});
			if (!worker.waitFor(100, TimeUnit.SECONDS) || worker.exitValue() != 0) return Report.failure();
			writer.join(1000);
			return reader.get(1, TimeUnit.SECONDS);
		} catch (IOException | ExecutionException | TimeoutException failure) {
			return Report.failure();
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			return Report.failure();
		} finally {
			if (worker != null && worker.isAlive()) worker.destroy();
			slots.release();
		}
	}

	private static Report read(Process worker, int expected) throws IOException {
		try (var input = new DataInputStream(worker.getInputStream())) {
			var verdict = Verdict.valueOf(input.readUTF());
			int count = input.readInt();
			if (count != expected && !(count == 0 && verdict != Verdict.ACCEPTED)) return Report.failure();
			var examples = new ArrayList<ExampleResult>();
			for (int i = 0; i < count; i++) {
				examples.add(new ExampleResult(Verdict.valueOf(input.readUTF()), input.readUTF(), input.readBoolean()));
			}
			return new Report(verdict, examples);
		}
	}

	private static void write(DataOutputStream out, String text) throws IOException {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		out.writeInt(bytes.length);
		out.write(bytes);
	}
}
