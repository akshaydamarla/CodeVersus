package com.codeversus.backend.judge;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.judge.JavaJudge.Job;
import com.codeversus.backend.judge.JavaJudge.TestInput;
import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.repository.ProblemTestCaseRepository;
import com.codeversus.backend.repository.ProblemTestSuiteRepository;

@Service
public class JudgeJobs {
	private final ProblemTestSuiteRepository suites;
	private final ProblemTestCaseRepository cases;

	public JudgeJobs(ProblemTestSuiteRepository suites, ProblemTestCaseRepository cases) {
		this.suites = suites;
		this.cases = cases;
	}

	@Transactional(readOnly = true)
	public Job prepare(UUID submissionId, long problemId, int version, String source) {
		var suite = suites.findByProblemIdAndVersion(problemId, version).orElseThrow();
		var tests = cases.findBySuiteIdOrderByCaseNumberAsc(suite.getId()).stream()
				.filter(test -> !test.isSample())
				.map(test -> new TestInput(test.getInputData(), test.getExpectedOutput()))
				.toList();
		return new Job(submissionId, suite.getId(), suite.getVersion(), source, suite.getTimeLimitMs(),
				suite.getMemoryLimitMb(), suite.getComparisonMode(), tests);
	}

	// Only this factory can create a job whose stdout may be returned to a browser.
	public static final class SampleJob {
		private final Job job;

		private SampleJob(Job job) { this.job = job; }

		Job job() { return job; }
	}

	@Transactional(readOnly = true)
	public SampleJob samples(long problemId, int version, String source) {
		var suite = suites.findByProblemIdAndVersion(problemId, version)
				.filter(s -> s.getStatus() == SuiteStatus.ACTIVE).orElseThrow();
		var examples = cases.findBySuiteIdAndSampleTrueOrderByCaseNumberAsc(suite.getId()).stream()
				.filter(test -> test.isSample())
				.map(test -> new TestInput(test.getInputData(), test.getExpectedOutput()))
				.toList();
		return new SampleJob(new Job(UUID.randomUUID(), suite.getId(), version, source, suite.getTimeLimitMs(),
				suite.getMemoryLimitMb(), suite.getComparisonMode(), examples));
	}
}
