package com.codeversus.backend.service;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.codeversus.backend.dto.DuelSnapshot;
import com.codeversus.backend.dto.ProblemDetailResponse;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.model.Duel;
import com.codeversus.backend.repository.DuelRepository;
import com.codeversus.backend.repository.ProblemTestSuiteRepository;

@Service
@Transactional
public class DuelService {
	private final DuelRepository duels;
	private final ProblemTestSuiteRepository suites;
	private final ProblemService problems;
	private final ServerTime clock;

	public DuelService(DuelRepository duels, ProblemTestSuiteRepository suites, ProblemService problems,
			ServerTime clock) {
		this.duels = duels;
		this.suites = suites;
		this.problems = problems;
		this.clock = clock;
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
		duels.create(id, player, GuestTokens.hash(token), clock.now().plusSeconds(900), suite);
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
		return snapshot(id, player);
	}

	public DuelSnapshot cancel(UUID id, String player) {
		var duel = authorized(id, player);
		if (duel.startsAt() != null) throw conflict("Countdown already started");
		duels.finish(id, "CANCELLED", null);
		return snapshot(id, player);
	}

	public DuelSnapshot snapshot(UUID id, String player) {
		return view(authorized(id, player), player);
	}

	Duel authorized(UUID id, String player) {
		Duel duel = duels.lock(id).orElseThrow(DuelService::missing);
		if (duel.seat(player) == 0) throw missing();
		if (duel.outcome() == null && duel.startsAt() == null && !clock.now().isBefore(duel.expiresAt())) {
			duels.finish(id, "EXPIRED", null);
			return duels.lock(id).orElseThrow();
		}
		return duel;
	}

	private DuelSnapshot view(Duel duel, String player) {
		Instant now = clock.now();
		boolean visible = duel.startsAt() != null && !now.isBefore(duel.startsAt());
		String phase = duel.outcome();
		if (phase == null) phase = duel.startsAt() == null ? "LOBBY" : visible ? "PLAYING" : "COUNTDOWN";
		var detail = visible ? ProblemDetailResponse.from(
				problems.pinned(duel.problemId(), duel.suiteVersion())) : null;
		return new DuelSnapshot(duel.id(), duel.seat(player), phase, duel.guestHash() != null, duel.hostReady(),
				duel.guestReady(), now, duel.expiresAt(), duel.startsAt(), duel.deadline(), duel.durationSeconds(),
				duel.winner(), detail);
	}

	static ResponseStatusException conflict(String reason) {
		return new ResponseStatusException(HttpStatus.CONFLICT, reason);
	}

	private static ResponseStatusException missing() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Duel or invitation unavailable");
	}
}
