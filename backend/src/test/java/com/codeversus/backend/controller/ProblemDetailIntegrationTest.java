package com.codeversus.backend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.codeversus.backend.enums.ComparisonMode;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.enums.SuiteStatus;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemTestCase;
import com.codeversus.backend.model.ProblemTestSuite;
import com.codeversus.backend.repository.ProblemRepository;
import com.codeversus.backend.repository.ProblemTestCaseRepository;
import com.codeversus.backend.repository.ProblemTestSuiteRepository;

import jakarta.persistence.EntityManager;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProblemDetailIntegrationTest {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ProblemRepository problems;

	@Autowired
	private ProblemTestSuiteRepository suites;

	@Autowired
	private ProblemTestCaseRepository cases;

	@Autowired
	private EntityManager entityManager;

	@Test
	void seededProblem_returnsStatementAndBothSamplesInOrder() throws Exception {
		Problem problem = problems.findBySlug("pair-with-target-sum").orElseThrow();

		mvc.perform(get("/api/v1/problems/{id}", problem.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.slug").value("pair-with-target-sum"))
				.andExpect(jsonPath("$.statementMarkdown").value(problem.getStatementMarkdown()))
				.andExpect(jsonPath("$.samples", hasSize(2)))
				.andExpect(jsonPath("$.samples[0].input").value("4 9\n2 7 11 15\n"))
				.andExpect(jsonPath("$.samples[0].output").value("0 1\n"))
				.andExpect(jsonPath("$.samples[1].input").value("3 6\n3 2 4\n"))
				.andExpect(jsonPath("$.samples[1].output").value("1 2\n"))
				.andExpect(jsonPath("$.starterCode", startsWith("import java.util.*;\n\npublic class Main")))
				.andExpect(jsonPath("$.starterCode", containsString("public static void main(String[] args)")));
	}

	@Test
	void detail_excludesHiddenCasesAndNonActiveSuitesFromEntireResponse() throws Exception {
		Problem problem = saveProblem(true);
		Long old = addSuite(problem, 1, SuiteStatus.RETIRED);
		Long active = addSuite(problem, 2, SuiteStatus.ACTIVE);
		Long draft = addSuite(problem, 3, SuiteStatus.DRAFT);
		cases.save(new ProblemTestCase(old, 1, "PRIVATE_OLD", "PRIVATE_OLD_RESULT", true));
		cases.save(new ProblemTestCase(draft, 1, "PRIVATE_DRAFT", "PRIVATE_DRAFT_RESULT", true));
		cases.save(new ProblemTestCase(active, 1, "PRIVATE_INPUT", "PRIVATE_OUTPUT", false));
		cases.save(new ProblemTestCase(active, 2, "visible input", "visible output", true));
		entityManager.flush();
		entityManager.clear();

		mvc.perform(get("/api/v1/problems/{id}", problem.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.samples", hasSize(1)))
				.andExpect(jsonPath("$.samples[0].input").value("visible input"))
				.andExpect(jsonPath("$.samples[0].output").value("visible output"))
				.andExpect(jsonPath("$.samples[0].suiteId").doesNotExist())
				.andExpect(jsonPath("$.samples[0].caseNumber").doesNotExist())
				.andExpect(content().string(not(containsString("PRIVATE_"))));
	}

	@Test
	void disabledProblem_returnsNotFoundWithoutStatement() throws Exception {
		Problem problem = saveProblem(false);

		mvc.perform(get("/api/v1/problems/{id}", problem.getId()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.statementMarkdown").doesNotExist())
				.andExpect(jsonPath("$.samples").doesNotExist());
	}

	private Problem saveProblem(boolean enabled) {
		Problem problem = new Problem(null, "Detail test", "it-problem-detail", Difficulty.EASY,
				List.of("array"), "CODEVERSUS", null, enabled);
		problem.setStatementMarkdown("## Input\nRead a number.");
		return problems.saveAndFlush(problem);
	}

	private Long addSuite(Problem problem, int version, SuiteStatus status) {
		return suites.save(new ProblemTestSuite(problem.getId(), version, status,
				2000, 256, ComparisonMode.EXACT)).getId();
	}
}
