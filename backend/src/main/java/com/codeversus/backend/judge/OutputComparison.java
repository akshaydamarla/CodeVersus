package com.codeversus.backend.judge;

import java.util.Arrays;
import java.util.stream.Collectors;

import com.codeversus.backend.enums.ComparisonMode;

public final class OutputComparison {
	private OutputComparison() {}

	public static boolean matches(ComparisonMode mode, String expected, String actual) {
		return switch (mode) {
			case EXACT -> expected.equals(actual);
			case IGNORE_TRAILING_WHITESPACE -> normalized(expected).equals(normalized(actual));
			case TOKENS -> Arrays.equals(expected.strip().split("\\s+"), actual.strip().split("\\s+"));
		};
	}

	private static String normalized(String text) {
		return text.stripTrailing().lines().map(String::stripTrailing).collect(Collectors.joining("\n"));
	}
}
