package com.codeversus.backend.model;

import java.util.List;

public record ProblemDetail(Problem problem, List<Sample> samples) {

	public record Sample(String input, String output) {}
}
