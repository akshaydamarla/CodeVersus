package com.codeversus.backend.judge;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.codeversus.backend.enums.ComparisonMode;

/**
 * Internal boundary. Only a trusted worker may compile and run Main, inside
 * isolation. Only public examples may return bounded output to their author.
 */
public interface JavaJudge {
	int MAX_SOURCE_BYTES = 65536;

	enum Verdict {
		ACCEPTED, WRONG_ANSWER, COMPILE_ERROR, RUNTIME_ERROR,
		TIME_LIMIT_EXCEEDED, OUTPUT_LIMIT_EXCEEDED, INFRASTRUCTURE_ERROR
	}

	record TestInput(String stdin, String expected) {
		public TestInput {
			if (stdin.isBlank() || expected.isBlank()) throw new IllegalArgumentException("Incomplete case");
		}

		@Override public String toString() { return "TestInput[private]"; }
	}

	record Job(UUID submissionId, long suiteId, int version, String source,
			int timeLimitMs, int memoryLimitMb, ComparisonMode comparison, List<TestInput> tests) {
		public Job {
			Objects.requireNonNull(submissionId);
			Objects.requireNonNull(comparison);
			tests = List.copyOf(tests);
			if (suiteId < 1 || version < 1 || tests.isEmpty() || timeLimitMs < 1 || memoryLimitMb < 1
					|| source.isBlank() || source.getBytes(StandardCharsets.UTF_8).length > MAX_SOURCE_BYTES) {
				throw new IllegalArgumentException("Invalid judge job");
			}
		}

		@Override public String toString() { return "Job[submissionId=" + submissionId + "]"; }
	}

	/** Compile once, run each private case independently. Infrastructure errors never imply a loss. */
	Verdict evaluate(Job job);

	record ExampleResult(Verdict verdict, String output, boolean truncated) {
		@Override public String toString() { return "ExampleResult[" + verdict + "]"; }
	}

	record Report(Verdict verdict, List<ExampleResult> examples) {
		public Report {
			examples = List.copyOf(examples);
		}

		static Report failure() {
			return new Report(Verdict.INFRASTRUCTURE_ERROR, List.of());
		}
	}

	Report runSamples(JudgeJobs.SampleJob samples);
}
