package com.codeversus.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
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
		assertThat(eligible).isNotEmpty();
		for (var suite : eligible) {
			var slug = problems.findById(suite.getProblemId()).orElseThrow().getSlug();
			var tests = cases.findBySuiteIdOrderByCaseNumberAsc(suite.getId());
			assertThat(tests.stream().filter(ProblemTestCase::isSample).count()).isGreaterThanOrEqualTo(2);
			for (var test : tests) {
				try (var in = new Scanner(test.getInputData()).useLocale(Locale.ROOT)) {
					String answer = switch (slug) {
						case "pair-with-target-sum" -> pair(in);
						case "longest-unique-window" -> window(in.next());
						case "minimum-path-cost" -> path(in);
						default -> throw new AssertionError("Missing reference for " + slug);
					};
					assertThat(in.hasNext()).isFalse();
					assertThat(test.getExpectedOutput()).as("%s case %d", slug, test.getCaseNumber())
							.isEqualTo(answer + "\n");
				}
			}
		}
	}

	private String pair(Scanner in) {
		int n = in.nextInt();
		long target = in.nextLong();
		Map<Long, List<Integer>> seen = new HashMap<>();
		String result = null;
		for (int i = 0; i < n; i++) {
			long value = in.nextLong();
			for (int j : seen.getOrDefault(target - value, List.of())) {
				assertThat(result).as("ambiguous pair").isNull();
				result = j + " " + i;
			}
			seen.computeIfAbsent(value, ignored -> new ArrayList<>()).add(i);
		}
		return Objects.requireNonNull(result);
	}

	private String window(String s) {
		int[] nextStart = new int[26];
		int start = 0, best = 0;
		for (int i = 0; i < s.length(); i++) {
			int c = s.charAt(i) - 'a';
			start = Math.max(start, nextStart[c]);
			best = Math.max(best, i - start + 1);
			nextStart[c] = i + 1;
		}
		return Integer.toString(best);
	}

	// Dijkstra on two layers. A discounted edge moves from unused to used.
	private String path(Scanner in) {
		record Edge(int to, int fare) {}
		record State(int at, int used, long cost) {}
		int n = in.nextInt(), m = in.nextInt();
		List<List<Edge>> adj = new ArrayList<>();
		long[][] dist = new long[n + 1][2];
		for (int i = 0; i <= n; i++) {
			adj.add(new ArrayList<>());
			Arrays.fill(dist[i], Long.MAX_VALUE);
		}
		for (int i = 0; i < m; i++) adj.get(in.nextInt()).add(new Edge(in.nextInt(), in.nextInt()));
		var queue = new PriorityQueue<>(Comparator.comparingLong(State::cost));
		queue.add(new State(1, 0, 0));
		dist[1][0] = 0;
		while (!queue.isEmpty()) {
			var state = queue.remove();
			if (state.cost != dist[state.at][state.used]) continue;
			for (var edge : adj.get(state.at)) {
				for (int used = state.used; used <= 1; used++) {
					long cost = state.cost + (used == state.used ? edge.fare : edge.fare / 2);
					if (cost < dist[edge.to][used]) {
						dist[edge.to][used] = cost;
						queue.add(new State(edge.to, used, cost));
					}
				}
			}
		}
		assertThat(dist[n][1]).isLessThan(Long.MAX_VALUE);
		return Long.toString(dist[n][1]);
	}
}
