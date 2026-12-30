package com.codeversus.backend.dto;

import java.util.List;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.model.Problem;
import com.codeversus.backend.model.ProblemDetail;
import com.codeversus.backend.model.ProblemDetail.Sample;

public record ProblemDetailResponse(
		Long id,
		String title,
		String slug,
		Difficulty difficulty,
		List<String> topics,
		String referenceUrl,
		String statementMarkdown,
		List<Sample> samples,
		String starterCode) {

	private static final String JAVA_STARTER_CODE = """
			import java.util.*;

			public class Main {
			    public static void main(String[] args) throws Exception {
			    }
			}
			""";

	public static ProblemDetailResponse from(ProblemDetail detail) {
		Problem problem = detail.problem();
		return new ProblemDetailResponse(
				problem.getId(),
				problem.getTitle(),
				problem.getSlug(),
				problem.getDifficulty(),
				problem.getTopics(),
				problem.getReferenceUrl(),
				problem.getStatementMarkdown(),
				detail.samples(),
				JAVA_STARTER_CODE);
	}
}
