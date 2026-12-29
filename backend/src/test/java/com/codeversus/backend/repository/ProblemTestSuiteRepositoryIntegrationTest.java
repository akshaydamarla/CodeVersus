package com.codeversus.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.enums.ComparisonMode;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemTestCase;
import com.codeversus.backend.model.ProblemTestSuite;

@SpringBootTest
@Transactional
public class ProblemTestSuiteRepositoryIntegrationTest {
	
	@Autowired
	private ProblemRepository problemRepository;
	
	@Autowired
	private ProblemTestSuiteRepository suiteRepository;
	
	@Autowired 
	private ProblemTestCaseRepository caseRepository;
	
	@Test
	void findByProblemIdAndStatus_returnsOnlyTheActiveSuite() {
        Problem problem = savedProblem("it-suite-problem");
        suiteRepository.save(newSuite(problem.getId(), 1, SuiteStatus.RETIRED));
        suiteRepository.save(newSuite(problem.getId(), 2, SuiteStatus.ACTIVE));

        Optional<ProblemTestSuite> active =
                suiteRepository.findByProblemIdAndStatus(problem.getId(), SuiteStatus.ACTIVE);

        assertThat(active).isPresent();
        assertThat(active.get().getVersion()).isEqualTo(2);
    }

    @Test
    void savingASecondActiveSuite_isRejectedByTheDatabase() {
        Problem problem = savedProblem("it-suite-problem");
        suiteRepository.saveAndFlush(newSuite(problem.getId(), 1, SuiteStatus.ACTIVE));

        assertThatThrownBy(() ->
                suiteRepository.saveAndFlush(newSuite(problem.getId(), 2, SuiteStatus.ACTIVE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findCases_returnsThemInOrder_andSamplesCanBeFiltered() {
        Problem problem = savedProblem("it-suite-problem");
        ProblemTestSuite suite = suiteRepository.save(newSuite(problem.getId(), 1, SuiteStatus.ACTIVE));
        caseRepository.save(new ProblemTestCase(suite.getId(), 2, "10 20\n", "30\n", false));
        caseRepository.save(new ProblemTestCase(suite.getId(), 1, "2 3\n", "5\n", true));

        List<ProblemTestCase> all = caseRepository.findBySuiteIdOrderByCaseNumberAsc(suite.getId());
        List<ProblemTestCase> samples =
                caseRepository.findBySuiteIdAndSampleTrueOrderByCaseNumberAsc(suite.getId());

        assertThat(all).extracting(ProblemTestCase::getCaseNumber).containsExactly(1, 2);
        assertThat(samples).hasSize(1);
        assertThat(samples.get(0).getInputData()).isEqualTo("2 3\n");
    }

    @Test
    void seedMigration_createsActiveSuiteForPairWithTargetSum() {
        Problem problem = problemRepository.findBySlug("pair-with-target-sum").orElseThrow();
        ProblemTestSuite suite = suiteRepository.findByProblemIdAndStatus(problem.getId(), SuiteStatus.ACTIVE)
                .orElseThrow();

        List<ProblemTestCase> cases = caseRepository.findBySuiteIdOrderByCaseNumberAsc(suite.getId());

        assertThat(suite.getVersion()).isEqualTo(1);
        assertThat(cases).hasSize(6);
        assertThat(cases).filteredOn(ProblemTestCase::isSample).hasSize(2);
        assertThat(cases.get(0).getInputData()).isEqualTo("4 9\n2 7 11 15\n");
        assertThat(cases.get(0).getExpectedOutput()).isEqualTo("0 1\n");
    }

    private Problem savedProblem(String slug) {
        return problemRepository.save(new Problem(null, "Title " + slug, slug, Difficulty.EASY,
                List.of("array"), "CODEVERSUS", null, true));
    }

    private ProblemTestSuite newSuite(Long problemId, int version, SuiteStatus status) {
        return new ProblemTestSuite(problemId, version, status, 2000, 256,
                ComparisonMode.IGNORE_TRAILING_WHITESPACE);
    }
	

}
