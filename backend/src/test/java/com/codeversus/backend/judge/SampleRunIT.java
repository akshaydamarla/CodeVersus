package com.codeversus.backend.judge;

import static com.codeversus.backend.judge.JavaJudge.Verdict.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.codeversus.backend.repository.ProblemRepository;

@SpringBootTest
class SampleRunIT {
	@Autowired JudgeJobs jobs;
	@Autowired ProblemRepository problems;

	private JavaJudge.Report run(String body) {
		long id = problems.findBySlug("pair-with-target-sum").orElseThrow().getId();
		var source = "public class Main { public static void main(String[] args) throws Exception { " + body + " } }";
		return new LocalJavaJudge().runSamples(jobs.samples(id, 1, source));
	}

	@Test
	void returnsBothOutputsEvenWhenFirstFailsButNeverStderr() {
		var report = run("System.err.print(\"private\"); System.out.println(\"1 2\");");
		assertThat(report.verdict()).isEqualTo(WRONG_ANSWER);
		assertThat(report.examples()).containsExactly(
				new JavaJudge.ExampleResult(WRONG_ANSWER, "1 2\n", false),
				new JavaJudge.ExampleResult(ACCEPTED, "1 2\n", false));
	}

	@Test
	void boundsLargePreviewsAndDrainsThePipe() {
		var report = run("System.out.print(\"x\".repeat(10000));");
		assertThat(report.examples()).hasSize(2).allSatisfy(example -> {
			assertThat(example.output()).hasSize(4096);
			assertThat(example.truncated()).isTrue();
		});
	}

	@Test
	void compilationFailureHasNoDiagnosticsOrOutputs() {
		var report = run("int x = ;");
		assertThat(report.verdict()).isEqualTo(COMPILE_ERROR);
		assertThat(report.examples()).isEmpty();
	}
}
