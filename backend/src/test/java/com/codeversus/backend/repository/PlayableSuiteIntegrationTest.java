package com.codeversus.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.enums.ComparisonMode;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemTestCase;
import com.codeversus.backend.model.ProblemTestSuite;

@SpringBootTest
@Transactional
class PlayableSuiteIntegrationTest {
	@Autowired ProblemRepository problems;
	@Autowired ProblemTestSuiteRepository suites;
	@Autowired ProblemTestCaseRepository cases;

	@ParameterizedTest
	@CsvSource({
		"true,ACTIVE,valid,true,true,true",
		"false,ACTIVE,valid,true,true,false",
		"true,RETIRED,valid,true,true,false",
		"true,DRAFT,valid,true,true,false",
		"true,ACTIVE,blank,true,true,false",
		"true,ACTIVE,,true,true,false",
		"true,ACTIVE,valid,false,true,false",
		"true,ACTIVE,valid,true,false,false",
		"true,ACTIVE,valid,false,false,false"
	})
	void requiresCompleteActiveSuite(boolean enabled, SuiteStatus status, String statement,
			boolean sample, boolean hidden, boolean expected) {
		var problem = new Problem(null, "Catalog test", "it-playable", Difficulty.EASY,
				List.of(), "CODEVERSUS", null, enabled);
		problem.setStatementMarkdown("blank".equals(statement) ? " \n\t" : statement);
		Long id = problems.save(problem).getId();
		Long suite = suites.save(new ProblemTestSuite(id, 1, status, 2000, 256, ComparisonMode.EXACT)).getId();
		if (sample) cases.save(new ProblemTestCase(suite, 1, "in", "out", true));
		if (hidden) cases.save(new ProblemTestCase(suite, 2, "in", "out", false));
		if (status != SuiteStatus.RETIRED) {
			Long old = suites.save(new ProblemTestSuite(id, 2, SuiteStatus.RETIRED, 2000, 256, ComparisonMode.EXACT)).getId();
			cases.save(new ProblemTestCase(old, 1, "in", "out", true));
			cases.save(new ProblemTestCase(old, 2, "in", "out", false));
		}
		assertThat(problems.findProblemByIdAndEnabledTrue(id).isPresent()).isEqualTo(enabled);
		assertThat(playable(id)).isEqualTo(expected);
		assertThat(suites.findPlayable("HARD")).extracting(ProblemTestSuite::getProblemId).doesNotContain(id);
	}

	@Test
	void rejectsBlankInputOrOutputEvenAlongsideCompleteCases() {
		var suite = suites.findPlayable("EASY").getFirst();
		cases.saveAndFlush(new ProblemTestCase(suite.getId(), 999, " \t", "answer", true));
		assertThat(playable(suite.getProblemId())).isFalse();
		var other = suites.findPlayable("HARD").getFirst();
		cases.saveAndFlush(new ProblemTestCase(other.getId(), 1000, "input", "\n", false));
		assertThat(suites.findPlayable("HARD")).extracting(ProblemTestSuite::getId).doesNotContain(other.getId());
	}

	private boolean playable(Long id) {
		return suites.findPlayable("EASY").stream().anyMatch(s -> s.getProblemId().equals(id));
	}
}
