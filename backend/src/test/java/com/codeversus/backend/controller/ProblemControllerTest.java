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
import com.codeversus.backend.service.ProblemService;

@WebMvcTest(ProblemController.class)
public class ProblemControllerTest {
	
	@Autowired
	private MockMvc mocMvc;
	
	@MockitoBean
	private ProblemService problemService;
	
	@Test
	void getProblemById_whenFound_returns200AndHidesInternalFields() throws Exception{
		Problem problem = new Problem(1L, "Pair With Target Sum", "pair-with-target-sum",
                Difficulty.EASY, List.of("array", "hash-map"), "CODEVERSUS", null, true);
		
		problem.setStatementMarkdown("Statement for a separate detail response.");
		given(problemService.getProblemById(1L)).willReturn(problem);
		
		mocMvc.perform(get("/api/v1/problems/1"))
		.andExpect(status().isOk())
		.andExpect(jsonPath("$.id").value(1))
		.andExpect(jsonPath("$.title").value("Pair With Target Sum"))
        .andExpect(jsonPath("$.difficulty").value("EASY"))
        .andExpect(jsonPath("$.enabled").doesNotExist())
        .andExpect(jsonPath("$.source").doesNotExist())
        .andExpect(jsonPath("$.statementMarkdown").doesNotExist());
	}
	
	 @Test
	 void getProblemById_whenMissing_returns404WithApiError() throws Exception {
	        given(problemService.getProblemById(99L))
	                .willThrow(new ProblemNotFoundException("Problem not found with id: 99"));

	        mocMvc.perform(get("/api/v1/problems/99"))
	                .andExpect(status().isNotFound())
	                .andExpect(jsonPath("$.status").value(404))
	                .andExpect(jsonPath("$.error").value("Not Found"))
	                .andExpect(jsonPath("$.message").value("Problem not found with id: 99"));
	  }
	 
	 @Test
	 void getProblems_withInvalidDifficulty_returns400ListingAllowedValues() throws Exception {
	     mocMvc.perform(get("/api/v1/problems").param("difficulty", "SUPERHARD"))
	             .andExpect(status().isBadRequest())
	             .andExpect(jsonPath("$.status").value(400))
	             .andExpect(jsonPath("$.message", containsString("Allowed values")))
	             .andExpect(jsonPath("$.message", containsString("EASY")));
	 }

	 @Test
	 void getProblemById_withNonNumericId_returns400() throws Exception {
	     mocMvc.perform(get("/api/v1/problems/abc"))
	             .andExpect(status().isBadRequest())
	             .andExpect(jsonPath("$.message", containsString("'abc'")))
	             .andExpect(jsonPath("$.message", containsString("'id'")));
	 }

	 @Test
	 void getProblemById_whenUnexpectedFailure_returns500WithoutLeakingDetails() throws Exception {
	     given(problemService.getProblemById(1L))
	             .willThrow(new RuntimeException("password=secret123 table=problems"));

	     mocMvc.perform(get("/api/v1/problems/1"))
	             .andExpect(status().isInternalServerError())
	             .andExpect(jsonPath("$.message").value("An Unexpected error occured!"))
	             .andExpect(content().string(not(containsString("secret123"))));
	 }

}
