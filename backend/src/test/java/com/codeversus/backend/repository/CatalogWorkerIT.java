package com.codeversus.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.judge.JavaJudge.*;
import com.codeversus.backend.judge.JudgeJobs;
import com.codeversus.backend.judge.LocalJavaJudge;

@SpringBootTest
class CatalogWorkerIT {
	@Autowired JudgeJobs jobs;
	@Autowired ProblemTestSuiteRepository suites;
	@Autowired ProblemRepository problems;

	@ParameterizedTest
	@EnumSource(Difficulty.class)
	void acceptsReferencesWithinRealLimits(Difficulty difficulty) throws Exception {
		String solutions = Files.readString(Path.of("src/test/java/com/codeversus/backend/repository/ReferenceSolutions.java"))
				.replace("package com.codeversus.backend.repository;", "");
		for (var suite : suites.findPlayable(difficulty.name())) {
			String slug = problems.findById(suite.getProblemId()).orElseThrow().getSlug();
			String source = solutions + """
					public class Main {
						public static void main(String[] args) throws Exception {
							System.out.println(ReferenceSolutions.solve("%s", new String(System.in.readAllBytes())));
						}
					}
					""".formatted(slug);
			var job = jobs.prepare(UUID.randomUUID(), suite.getProblemId(), suite.getVersion(), source);
			var tests = new ArrayList<>(job.tests());
			if (slug.equals("pair-with-target-sum")) {
				tests.add(new TestInput("100000 3\n" + "5 ".repeat(99998) + "1 2\n", "99998 99999\n"));
			}
			if (slug.equals("minimum-path-cost")) {
				var graph = new StringBuilder("100000 200000\n");
				for (int i = 1; i < 100000; i++) graph.append(i).append(' ').append(i + 1).append(" 1\n");
				graph.append("1 2 9\n".repeat(100001));
				tests.add(new TestInput(graph.toString(), "99998\n"));
			}
			var full = new Job(job.submissionId(), job.suiteId(), job.version(), job.source(), job.timeLimitMs(),
					job.memoryLimitMb(), job.comparison(), tests);
			assertThat(new LocalJavaJudge().evaluate(full)).as(slug).isEqualTo(Verdict.ACCEPTED);
		}
	}
}
