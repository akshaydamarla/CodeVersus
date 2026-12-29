package com.codeversus.backend.judge;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "codeversus.local-judge", havingValue = "true")
public class LocalJavaJudge implements JavaJudge {
	private final Semaphore slots = new Semaphore(2);

	@Override
	public Verdict evaluate(Job job) {
		if (!slots.tryAcquire()) return Verdict.INFRASTRUCTURE_ERROR;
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
			Thread writer = Thread.startVirtualThread(() -> {
				try (var out = new DataOutputStream(process.getOutputStream())) {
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
			if (!worker.waitFor(100, TimeUnit.SECONDS) || worker.exitValue() != 0) return Verdict.INFRASTRUCTURE_ERROR;
			writer.join(1000);
			return Verdict.valueOf(new String(worker.getInputStream().readNBytes(64), StandardCharsets.US_ASCII).strip());
		} catch (IOException | IllegalArgumentException failure) {
			return Verdict.INFRASTRUCTURE_ERROR;
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			return Verdict.INFRASTRUCTURE_ERROR;
		} finally {
			if (worker != null && worker.isAlive()) worker.destroy();
			slots.release();
		}
	}

	private static void write(DataOutputStream out, String text) throws IOException {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		out.writeInt(bytes.length);
		out.write(bytes);
	}
}
