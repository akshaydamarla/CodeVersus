package com.codeversus.backend.repository;

import java.util.*;

// Trusted test code. The same algorithms run against the real worker in CatalogWorkerIT.
final class ReferenceSolutions {
	private static final class Input extends StringTokenizer {
		Input(String text) { super(text); }
		String next() { return nextToken(); }
		int nextInt() { return Integer.parseInt(next()); }
		long nextLong() { return Long.parseLong(next()); }
	}

	static String solve(String slug, String data) {
		var in = new Input(data);
		String answer = switch (slug) {
			case "pair-with-target-sum" -> pair(in);
			case "longest-unique-window" -> window(in.next());
			case "minimum-path-cost" -> path(in);
			case "first-beacon" -> beacon(in);
			case "night-reserve" -> reserve(in);
			case "echo-strips" -> strips(in.next());
			case "quiet-intervals" -> quiet(in);
			case "ferry-manifest" -> ferry(in);
			case "loop-lanterns" -> lanterns(in);
			case "relay-bookings" -> relay(in);
			case "stable-batches" -> batches(in);
			case "cargo-overtakes" -> cargo(in);
			default -> throw new IllegalArgumentException("Missing solution for " + slug);
		};
		if (in.hasMoreTokens()) throw new IllegalArgumentException("Unexpected extra tokens");
		return answer;
	}

	private static String beacon(Input in) {
		int n = in.nextInt(), brightest = Integer.MIN_VALUE, first = 0;
		for (int i = 1; i <= n; i++) {
			int value = in.nextInt();
			if (value > brightest) {
				brightest = value;
				first = i;
			}
		}
		return Integer.toString(first);
	}

	private static String reserve(Input in) {
		long sum = 0, low = 0;
		for (int n = in.nextInt(); n > 0; n--) {
			sum += in.nextLong();
			low = Math.min(low, sum);
		}
		return Long.toString(-low);
	}

	private static String strips(String s) {
		int count = 1;
		for (int i = 1; i < s.length(); i++) if (s.charAt(i) != s.charAt(i - 1)) count++;
		return Integer.toString(count);
	}

	private static String quiet(Input in) {
		int n = in.nextInt();
		long target = in.nextLong(), sum = 0, total = 0;
		var counts = new HashMap<Long, Integer>();
		counts.put(0L, 1);
		for (int i = 0; i < n; i++) {
			sum += in.nextLong();
			total += counts.getOrDefault(sum - target, 0);
			counts.merge(sum, 1, Integer::sum);
		}
		return Long.toString(total);
	}

	private static String ferry(Input in) {
		int n = in.nextInt(), trips = in.nextInt();
		long[] weights = new long[n];
		for (int i = 0; i < n; i++) weights[i] = in.nextLong();
		long lo = Arrays.stream(weights).max().orElseThrow(), hi = Arrays.stream(weights).sum();
		while (lo < hi) {
			long mid = (lo + hi) / 2, load = 0;
			int used = 1;
			for (long weight : weights) {
				if (load + weight > mid) {
					used++;
					load = 0;
				}
				load += weight;
			}
			if (used > trips) lo = mid + 1;
			else hi = mid;
		}
		return Long.toString(lo);
	}

	private static String lanterns(Input in) {
		int n = in.nextInt(), k = in.nextInt();
		long[] a = new long[n];
		for (int i = 0; i < n; i++) a[i] = in.nextLong();
		long sum = Arrays.stream(a, 0, k).sum(), best = sum;
		for (int i = 1; i < n; i++) {
			sum += a[(i + k - 1) % n] - a[i - 1];
			best = Math.max(best, sum);
		}
		return Long.toString(best);
	}

	private static String relay(Input in) {
		record Booking(int start, int end, long reward) {}
		int n = in.nextInt();
		Booking[] bookings = new Booking[n];
		for (int i = 0; i < n; i++) bookings[i] = new Booking(in.nextInt(), in.nextInt(), in.nextLong());
		Arrays.sort(bookings, Comparator.comparingInt(Booking::end));
		long[] best = new long[n + 1];
		for (int i = 0; i < n; i++) {
			int lo = 0, hi = i;
			while (lo < hi) {
				int mid = (lo + hi) / 2;
				if (bookings[mid].end <= bookings[i].start) lo = mid + 1;
				else hi = mid;
			}
			best[i + 1] = Math.max(best[i], best[lo] + bookings[i].reward);
		}
		return Long.toString(best[n]);
	}

	private static String batches(Input in) {
		int n = in.nextInt(), k = in.nextInt(), left = 0;
		var min = new ArrayDeque<Integer>();
		var max = new ArrayDeque<Integer>();
		int[] a = new int[n];
		long total = 0;
		for (int i = 0; i < n; i++) {
			a[i] = in.nextInt();
			while (!min.isEmpty() && a[min.getLast()] > a[i]) min.removeLast();
			while (!max.isEmpty() && a[max.getLast()] < a[i]) max.removeLast();
			min.add(i);
			max.add(i);
			while (a[max.getFirst()] - a[min.getFirst()] > k) {
				if (min.getFirst() == left) min.removeFirst();
				if (max.getFirst() == left) max.removeFirst();
				left++;
			}
			total += i - left + 1;
		}
		return Long.toString(total);
	}

	private static String cargo(Input in) {
		int n = in.nextInt();
		int[] a = new int[n];
		for (int i = 0; i < n; i++) a[i] = in.nextInt();
		return Long.toString(inversions(a, new int[n], 0, n));
	}

	private static long inversions(int[] a, int[] buffer, int begin, int end) {
		if (end - begin < 2) return 0;
		int mid = (begin + end) / 2;
		long count = inversions(a, buffer, begin, mid) + inversions(a, buffer, mid, end);
		int left = begin, right = mid;
		for (int i = begin; i < end; i++) {
			if (right == end || (left < mid && a[left] <= a[right])) buffer[i] = a[left++];
			else {
				buffer[i] = a[right++];
				count += mid - left;
			}
		}
		System.arraycopy(buffer, begin, a, begin, end - begin);
		return count;
	}

	private static String pair(Input in) {
		int n = in.nextInt();
		long target = in.nextLong();
		Map<Long, List<Integer>> seen = new HashMap<>();
		String result = null;
		for (int i = 0; i < n; i++) {
			long value = in.nextLong();
			for (int j : seen.getOrDefault(target - value, List.of())) {
				if (result != null) throw new IllegalArgumentException("Ambiguous pair");
				result = j + " " + i;
			}
			seen.computeIfAbsent(value, ignored -> new ArrayList<>()).add(i);
		}
		return Objects.requireNonNull(result);
	}

	private static String window(String s) {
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
	private static String path(Input in) {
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
		if (dist[n][1] == Long.MAX_VALUE) throw new IllegalArgumentException("Unreachable");
		return Long.toString(dist[n][1]);
	}
}
