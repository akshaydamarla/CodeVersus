package com.codeversus.backend.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.exception.ProblemNotFoundException;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemDetail;
import com.codeversus.backend.model.ProblemDetail.Sample;
import com.codeversus.backend.model.ProblemTestCase;
import com.codeversus.backend.repository.ProblemRepository;
import com.codeversus.backend.repository.ProblemTestCaseRepository;
import com.codeversus.backend.repository.ProblemTestSuiteRepository;

@Service
@Transactional(readOnly = true)
public class ProblemService {

	private final ProblemRepository repository;
	private final ProblemTestSuiteRepository suites;
	private final ProblemTestCaseRepository cases;

	public ProblemService(ProblemRepository repository, ProblemTestSuiteRepository suites,
			ProblemTestCaseRepository cases) {
		this.repository = repository;
		this.suites = suites;
		this.cases = cases;
	}

	public ProblemDetail getProblemById(Long id) {
		Problem problem = repository.findProblemByIdAndEnabledTrue(id)
				.orElseThrow(() -> new ProblemNotFoundException("Problem not found with id: " + id));

		List<Sample> samples = suites.findByProblemIdAndStatus(id, SuiteStatus.ACTIVE)
				.map(suite -> loadSamples(suite.getId()))
				.orElseGet(List::of);

		return new ProblemDetail(problem, samples);
	}

	ProblemDetail pinned(long id, int version) {
		var suite = suites.findByProblemIdAndVersion(id, version).orElseThrow();
		var problem = repository.findProblemByIdAndEnabledTrue(id)
				.orElseThrow(() -> new ProblemNotFoundException("Problem unavailable"));
		return new ProblemDetail(problem, suite.getStatus() == SuiteStatus.ACTIVE
				? loadSamples(suite.getId()) : List.of());
	}

	private List<Sample> loadSamples(Long suiteId) {
		return cases.findBySuiteIdAndSampleTrueOrderByCaseNumberAsc(suiteId).stream()
				.filter(ProblemTestCase::isSample)
				.map(test -> new Sample(test.getInputData(), test.getExpectedOutput()))
				.toList();
	}

	public List<Problem> getProblems(Difficulty difficulty) {
		return difficulty == null
				? repository.findByEnabledTrue()
				: repository.findByDifficultyAndEnabledTrue(difficulty);
	}
}
