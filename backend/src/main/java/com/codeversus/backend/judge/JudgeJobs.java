package com.codeversus.backend.judge;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.judge.JavaJudge.Job;
import com.codeversus.backend.judge.JavaJudge.TestInput;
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
}
