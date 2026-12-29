package com.codeversus.backend.judge;

import static com.codeversus.backend.judge.JavaJudge.Verdict.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.codeversus.backend.enums.ComparisonMode;
import com.codeversus.backend.judge.JavaJudge.*;

class DockerWorkerIT {
	private Verdict judge(String body, int time) {
		var source = "public class Main { public static void main(String[] args) throws Exception { " + body + " } }";
		var job = new Job(UUID.randomUUID(), 1, 1, source, time, 256, ComparisonMode.IGNORE_TRAILING_WHITESPACE,
				List.of(new TestInput("first\n", "first\n"), new TestInput("second\n", "second\n")));
		return new LocalJavaJudge().evaluate(job);
	}

	@Test void accepted() {
		assertThat(judge("""
				if (new java.io.File("prior").exists()) throw new Exception();
				new java.io.File("prior").createNewFile();
				if (java.net.NetworkInterface.networkInterfaces().anyMatch(n -> !n.getName().equals("lo"))) throw new Exception();
				System.out.print(new String(System.in.readAllBytes()));
				""", 2000)).isEqualTo(ACCEPTED);
	}
	@Test void wrongAnswer() { assertThat(judge("System.out.print(0);", 2000)).isEqualTo(WRONG_ANSWER); }
	@Test void compileError() { assertThat(judge("int x = ;", 2000)).isEqualTo(COMPILE_ERROR); }
	@Test void runtimeError() { assertThat(judge("throw new Exception();", 2000)).isEqualTo(RUNTIME_ERROR); }
	@Test void timeout() { assertThat(judge("while(true) {}", 500)).isEqualTo(TIME_LIMIT_EXCEEDED); }
	@Test void excessOutput() { assertThat(judge("System.out.print(\"x\".repeat(100000));", 2000)).isEqualTo(OUTPUT_LIMIT_EXCEEDED); }
	@Test void invalidInfrastructureLimit() { assertThat(judge("return;", 20000)).isEqualTo(INFRASTRUCTURE_ERROR); }
}
