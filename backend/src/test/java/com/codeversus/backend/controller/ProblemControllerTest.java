package com.codeversus.backend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.exception.ProblemNotFoundException;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemDetail;
import com.codeversus.backend.service.ProblemService;

@WebMvcTest(ProblemController.class)
public class ProblemControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ProblemService problemService;

	private Problem exampleProblem() {
		Problem problem = new Problem(1L, "Pair With Target Sum", "pair-with-target-sum",
				Difficulty.EASY, List.of("array", "hash-map"), "CODEVERSUS", null, true);
		problem.setStatementMarkdown("Find the two positions.");
		return problem;
	}

	@Test
	void getProblemById_whenFound_returnsDetailAndHidesInternalFields() throws Exception {
		given(problemService.getProblemById(1L)).willReturn(new ProblemDetail(exampleProblem(), List.of()));

		mockMvc.perform(get("/api/v1/problems/1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(1))
				.andExpect(jsonPath("$.title").value("Pair With Target Sum"))
				.andExpect(jsonPath("$.difficulty").value("EASY"))
				.andExpect(jsonPath("$.statementMarkdown").value("Find the two positions."))
				.andExpect(jsonPath("$.samples").isArray())
				.andExpect(jsonPath("$.samples").isEmpty())
				.andExpect(jsonPath("$.starterCode", containsString("public class Main")))
				.andExpect(jsonPath("$.enabled").doesNotExist())
				.andExpect(jsonPath("$.source").doesNotExist());
	}

	@Test
	void getProblems_withDifficulty_keepsListLightweight() throws Exception {
		given(problemService.getProblems(Difficulty.EASY)).willReturn(List.of(exampleProblem()));

		mockMvc.perform(get("/api/v1/problems").param("difficulty", "EASY"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].title").value("Pair With Target Sum"))
				.andExpect(jsonPath("$[0].statementMarkdown").doesNotHaveJsonPath())
				.andExpect(jsonPath("$[0].samples").doesNotHaveJsonPath())
				.andExpect(jsonPath("$[0].starterCode").doesNotHaveJsonPath());
	}

	@Test
	void getProblemById_whenMissing_returns404WithApiError() throws Exception {
		given(problemService.getProblemById(99L))
				.willThrow(new ProblemNotFoundException("Problem not found with id: 99"));

		mockMvc.perform(get("/api/v1/problems/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.error").value("Not Found"))
				.andExpect(jsonPath("$.message").value("Problem not found with id: 99"));
	}

	@Test
	void getProblems_withInvalidDifficulty_returns400ListingAllowedValues() throws Exception {
		mockMvc.perform(get("/api/v1/problems").param("difficulty", "SUPERHARD"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message", containsString("Allowed values")))
				.andExpect(jsonPath("$.message", containsString("EASY")));
	}

	@Test
	void getProblemById_withNonNumericId_returns400() throws Exception {
		mockMvc.perform(get("/api/v1/problems/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", containsString("'abc'")))
				.andExpect(jsonPath("$.message", containsString("'id'")));
	}

	@Test
	void getProblemById_whenUnexpectedFailure_returns500WithoutLeakingDetails() throws Exception {
		given(problemService.getProblemById(1L))
				.willThrow(new RuntimeException("password=secret123 table=problems"));

		mockMvc.perform(get("/api/v1/problems/1"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message").value("An Unexpected error occured!"))
				.andExpect(content().string(not(containsString("secret123"))));
	}

}
