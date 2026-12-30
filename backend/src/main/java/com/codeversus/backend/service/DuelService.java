package com.codeversus.backend.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.codeversus.backend.dto.DuelSnapshot;
import com.codeversus.backend.dto.ProblemDetailResponse;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.judge.JavaJudge;
import com.codeversus.backend.judge.JavaJudge.Verdict;
import com.codeversus.backend.model.Duel;
import com.codeversus.backend.repository.DuelRepository;
import com.codeversus.backend.repository.ProblemTestSuiteRepository;
import com.codeversus.backend.repository.ReceiptRepository;

@Service
@Transactional
public class DuelService {
	private final DuelRepository duels;
	private final ProblemTestSuiteRepository suites;
	private final ProblemService problems;
	private final ServerTime clock;
	private final ReceiptRepository receipts;
	private final ApplicationEventPublisher events;

	public DuelService(DuelRepository duels, ProblemTestSuiteRepository suites, ProblemService problems,
			ServerTime clock, ReceiptRepository receipts, ApplicationEventPublisher events) {
		this.duels = duels;
		this.suites = suites;
		this.problems = problems;
		this.clock = clock;
		this.receipts = receipts;
		this.events = events;
	}

	public record Invitation(DuelSnapshot duel, String token) {
		@Override public String toString() { return "Invitation[private]"; }
	}

	public Invitation create(String player, Difficulty difficulty) {
		if (difficulty == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a difficulty");
		requireAvailable(player);
		var options = suites.findPlayable(difficulty.name());
		if (options.isEmpty()) throw conflict("No playable problem for that difficulty");
		var suite = options.get(ThreadLocalRandom.current().nextInt(options.size()));
		var id = UUID.randomUUID();
		var token = GuestTokens.issue();
		int minutes = switch (difficulty) {
			case EASY -> 8;
			case MEDIUM -> 16;
			case HARD -> 24;
		};
		duels.create(id, player, GuestTokens.hash(token), clock.now().plusSeconds(900), suite, minutes * 60);
		reserve(id, player);
		return new Invitation(snapshot(id, player), token);
	}

	public DuelSnapshot join(String player, String token) {
		requireAvailable(player);
		Duel duel = duels.lockInvitation(GuestTokens.hash(token)).orElseThrow(DuelService::missing);
		if (!clock.now().isBefore(duel.expiresAt())) throw missing();
		if (duel.seat(player) != 0) throw conflict("Two different guests are required");
		reserve(duel.id(), player);
		duels.join(duel.id(), player);
		changed(duel.id());
		return snapshot(duel.id(), player);
	}

	private void requireAvailable(String player) {
		duels.active(player).ifPresent(id -> {
			if (authorized(id, player).outcome() == null) throw conflict("Already in a duel");
		});
	}

	private void reserve(UUID id, String player) {
		if (!duels.reserve(id, player)) throw conflict("Already in a duel");
	}

	public DuelSnapshot ready(UUID id, String player) {
		var duel = authorized(id, player);
		if (duel.outcome() != null || duel.startsAt() != null) return view(duel, player);
		if (duel.guestHash() == null) throw conflict("Waiting for a second guest");
		boolean host = duel.hostReady() || duel.seat(player) == 1;
		boolean guest = duel.guestReady() || duel.seat(player) == 2;
		duels.ready(id, host, guest, host && guest ? clock.now().plusSeconds(3) : null);
		changed(id);
		return snapshot(id, player);
	}

	public DuelSnapshot cancel(UUID id, String player) {
		var duel = authorized(id, player);
		if (duel.startsAt() != null) throw conflict("Countdown already started");
		duels.finish(id, "CANCELLED", null);
		changed(id);
		return snapshot(id, player);
	}

	public DuelSnapshot snapshot(UUID id, String player) {
		return view(authorized(id, player), player);
	}

	public DuelSnapshot active(String player) {
		return duels.active(player).map(id -> snapshot(id, player)).orElse(null);
	}

	private void validateSource(String source) {
		if (source == null || source.isBlank()
				|| source.getBytes(StandardCharsets.UTF_8).length > JavaJudge.MAX_SOURCE_BYTES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supply up to 64 KiB of Java");
		}
	}

	private void requirePlaying(Duel duel, Instant now) {
		if (duel.outcome() != null || duel.startsAt() == null || now.isBefore(duel.startsAt())
				|| !now.isBefore(duel.deadline())) throw conflict("Submissions are closed");
	}

	public Duel forSamples(UUID id, String player, String source) {
		validateSource(source);
		var duel = authorized(id, player);
		requirePlaying(duel, clock.now());
		return duel;
	}

	public Duel receive(UUID id, String player, UUID request, String source) {
		if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supply a request ID");
		validateSource(source);
		var duel = authorized(id, player);
		int seat = duel.seat(player);
		var previous = receipts.ordered(id).stream().filter(r -> r.seat() == seat).toList();
		if (previous.stream().anyMatch(r -> request.equals(r.requestId()))) return null;
		Instant now = clock.now();
		requirePlaying(duel, now);
		if (previous.stream().anyMatch(r -> r.verdict() == null)) throw conflict("Already judging");
		receipts.insert(id, seat, request, now);
		changed(id);
		return duel;
	}

	public DuelSnapshot complete(UUID id, String player, UUID request, Verdict verdict) {
		var duel = authorized(id, player);
		receipts.complete(id, duel.seat(player), request, verdict);
		changed(id);
		return snapshot(id, player);
	}

	public DuelSnapshot forfeit(UUID id, String player) {
		var duel = authorized(id, player);
		if (duel.outcome() != null) return view(duel, player);
		if (duel.startsAt() == null || !clock.now().isBefore(duel.deadline())) {
			throw conflict("Cannot forfeit now");
		}
		duels.finish(id, "FORFEIT", 3 - duel.seat(player));
		changed(id);
		return snapshot(id, player);
	}

	private void changed(UUID id) {
		events.publishEvent(new DuelChanged(id));
	}

	Duel authorized(UUID id, String player) {
		Duel duel = duels.lock(id).orElseThrow(DuelService::missing);
		if (duel.seat(player) == 0) throw missing();
		if (duel.outcome() != null) return duel;
		Instant now = clock.now();
		if (duel.startsAt() == null) {
			if (now.isBefore(duel.expiresAt())) return duel;
			duels.finish(id, "EXPIRED", null);
		} else {
			// Resolve in database receipt order. A faster worker cannot leapfrog an earlier job.
			receipts.expireStalled(id, now.minusSeconds(120));
			for (var receipt : receipts.ordered(id)) {
				if (receipt.verdict() == null) return duel;
				if (Verdict.ACCEPTED.name().equals(receipt.verdict())) {
					duels.finish(id, "SOLVED", receipt.seat());
					changed(id);
					return duels.lock(id).orElseThrow();
				}
			}
			if (now.isBefore(duel.deadline())) return duel;
			duels.finish(id, "DRAW", null);
		}
		changed(id);
		return duels.lock(id).orElseThrow();
	}

	private DuelSnapshot view(Duel duel, String player) {
		Instant now = clock.now();
		boolean visible = duel.startsAt() != null && !now.isBefore(duel.startsAt());
		String phase = duel.outcome();
		if (phase == null) phase = duel.startsAt() == null ? "LOBBY" : visible ? "PLAYING" : "COUNTDOWN";
		if ("PLAYING".equals(phase) && !now.isBefore(duel.deadline())) phase = "RESOLVING";
		var own = receipts.ordered(duel.id()).stream().filter(r -> r.seat() == duel.seat(player)).toList();
		String last = own.isEmpty() ? null : own.getLast().verdict();
		var detail = visible ? ProblemDetailResponse.from(
				problems.pinned(duel.problemId(), duel.suiteVersion())) : null;
		return new DuelSnapshot(duel.id(), duel.seat(player), phase, duel.guestHash() != null, duel.hostReady(),
				duel.guestReady(), now, duel.expiresAt(), duel.startsAt(), duel.deadline(), duel.durationSeconds(),
				duel.winner(), detail, last, duel.outcome() == null && !own.isEmpty() && last == null);
	}

	static ResponseStatusException conflict(String reason) {
		return new ResponseStatusException(HttpStatus.CONFLICT, reason);
	}

	private static ResponseStatusException missing() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Duel or invitation unavailable");
	}
}
