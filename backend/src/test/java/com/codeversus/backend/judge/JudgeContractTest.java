package com.codeversus.backend.judge;

import static com.codeversus.backend.enums.ComparisonMode.*;
import static com.codeversus.backend.judge.OutputComparison.matches;
import static org.assertj.core.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.codeversus.backend.repository.ProblemRepository;

@SpringBootTest
class JudgeContractTest {
	@Autowired JudgeJobs jobs;
	@Autowired ProblemRepository problems;

	@Test
	void comparesOnlyPermittedDifferences() {
		assertThat(matches(EXACT, "a\n", "a")).isFalse();
		assertThat(matches(EXACT, "a\n", "a\n")).isTrue();
		assertThat(matches(IGNORE_TRAILING_WHITESPACE, "a \r\nb\n", "a\nb \n\n")).isTrue();
		assertThat(matches(IGNORE_TRAILING_WHITESPACE, " a", "a")).isFalse();
		assertThat(matches(IGNORE_TRAILING_WHITESPACE, "a\nb", "a b")).isFalse();
		assertThat(matches(TOKENS, "a b", " a\t\n b ")).isTrue();
		assertThat(matches(TOKENS, "a b", "b a")).isFalse();
	}

	@Test
	void previewsOnlyOrderedPublicExamples() {
		long id = problems.findBySlug("pair-with-target-sum").orElseThrow().getId();
		var job = jobs.samples(id, 1, "class Main {}").job();
		assertThat(job.tests()).containsExactly(
				new JavaJudge.TestInput("4 9\n2 7 11 15\n", "0 1\n"),
				new JavaJudge.TestInput("3 6\n3 2 4\n", "1 2\n"));
	}

	@Test
	void preparesPrivateCasesOnlyAndRedactsJob() {
		long id = problems.findBySlug("pair-with-target-sum").orElseThrow().getId();
		var submission = UUID.randomUUID();
		var job = jobs.prepare(submission, id, 1, "class Main {}");
		assertThat(job.tests()).hasSize(4);
		assertThat(job.tests()).extracting(JavaJudge.TestInput::stdin).doesNotContain("4 9\n2 7 11 15\n", "3 6\n3 2 4\n");
		assertThat(job.tests().getFirst().toString()).isEqualTo("TestInput[private]");
		assertThat(job.toString()).isEqualTo("Job[submissionId=" + submission + "]");
		assertThat(job.timeLimitMs()).isEqualTo(2000);
		assertThat(job.memoryLimitMb()).isEqualTo(256);
		assertThat(job.comparison()).isEqualTo(IGNORE_TRAILING_WHITESPACE);
		assertThatThrownBy(() -> jobs.prepare(submission, id, 1, " ")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> jobs.prepare(submission, id, 1, "é".repeat(33000)))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
