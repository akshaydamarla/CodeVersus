package com.codeversus.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.model.ProblemTestCase;

@SpringBootTest
class CatalogAnswersIntegrationTest {
	@Autowired ProblemRepository problems;
	@Autowired ProblemTestSuiteRepository suites;
	@Autowired ProblemTestCaseRepository cases;

	@ParameterizedTest
	@EnumSource(Difficulty.class)
	void verifyEveryFixture(Difficulty difficulty) {
		var eligible = suites.findPlayable(difficulty.name());
		assertThat(eligible).hasSizeBetween(4, 5);
		for (var suite : eligible) {
			var slug = problems.findById(suite.getProblemId()).orElseThrow().getSlug();
			var tests = cases.findBySuiteIdOrderByCaseNumberAsc(suite.getId());
			assertThat(tests.stream().filter(ProblemTestCase::isSample).count()).isGreaterThanOrEqualTo(2);
			for (var test : tests) {
				String answer = ReferenceSolutions.solve(slug, test.getInputData());
				assertThat(test.getExpectedOutput()).as("%s case %d", slug, test.getCaseNumber())
						.isEqualTo(answer + "\n");
			}
		}
	}
}
