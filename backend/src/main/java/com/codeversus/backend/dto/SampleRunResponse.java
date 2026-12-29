package com.codeversus.backend.dto;

import java.util.List;

import com.codeversus.backend.judge.JavaJudge.Report;
import com.codeversus.backend.judge.JavaJudge.Verdict;

public record SampleRunResponse(Verdict verdict, List<Example> examples) {
	public record Example(Verdict verdict, String output, boolean truncated) {
		@Override public String toString() { return "Example[" + verdict + "]"; }
	}

	public static SampleRunResponse from(Report report) {
		return new SampleRunResponse(report.verdict(), report.examples().stream()
				.map(result -> new Example(result.verdict(), result.output(), result.truncated()))
				.toList());
	}
}
