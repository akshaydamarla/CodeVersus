package com.codeversus.backend.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.judge.JavaJudge;
import com.codeversus.backend.judge.JavaJudge.Verdict;

@SpringBootTest
class DuelIntegrationTest {
	@Autowired DuelService service;
	@Autowired SubmissionService submissions;
	@MockitoBean JavaJudge judge;
	@Autowired JdbcTemplate db;
	@MockitoBean ServerTime clock;
	private final Instant now = Instant.parse("2026-05-10T08:00:00Z");
	private final String host = player(), guest = player(), third = player();

	static String player() {
		return GuestTokens.hash(GuestTokens.issue());
	}

	@BeforeEach
	void start() {
		when(clock.now()).thenReturn(now);
	}

	@Test
	void invitationIsHashedSingleUseAndMemberOnly() {
		var invite = service.create(host, Difficulty.MEDIUM);
		var id = invite.duel().id();
		assertThat(db.queryForObject("select invitation_hash from duels where id=?", String.class, id))
				.isEqualTo(GuestTokens.hash(invite.token()));
		assertThatThrownBy(() -> service.join(host, invite.token())).isInstanceOf(ResponseStatusException.class);
		assertThatThrownBy(() -> service.ready(id, host)).isInstanceOf(ResponseStatusException.class);
		assertThat(service.join(guest, invite.token()).seat()).isEqualTo(2);
		assertThatThrownBy(() -> service.join(third, invite.token())).isInstanceOf(ResponseStatusException.class);
		assertThatThrownBy(() -> service.snapshot(id, third)).isInstanceOf(ResponseStatusException.class);
		assertThatThrownBy(() -> service.create(guest, Difficulty.HARD)).isInstanceOf(ResponseStatusException.class);
		assertThat(service.cancel(id, guest).phase()).isEqualTo("CANCELLED");
		assertThat(service.create(host, Difficulty.HARD).duel().id()).isNotEqualTo(id);
	}

	@Test
	void expiredLobbyFreesBothSeatsAndRejectsInvitation() {
		var invite = service.create(host, Difficulty.EASY);
		when(clock.now()).thenReturn(invite.duel().expiresAt());
		assertThatThrownBy(() -> service.join(guest, invite.token())).isInstanceOf(ResponseStatusException.class);
		assertThat(service.snapshot(invite.duel().id(), host).phase()).isEqualTo("EXPIRED");
		var next = service.create(host, Difficulty.HARD);
		service.join(guest, next.token());
		when(clock.now()).thenReturn(next.duel().expiresAt());
		assertThat(service.create(guest, Difficulty.HARD).duel().phase()).isEqualTo("LOBBY");
		assertThat(service.snapshot(next.duel().id(), host).phase()).isEqualTo("EXPIRED");
	}

	@Test
	void concurrentJoinClaimsOneSeatOnly() throws Exception {
		var invite = service.create(host, Difficulty.HARD);
		var gate = new CountDownLatch(1);
		try (var pool = Executors.newFixedThreadPool(2)) {
			var results = List.of(guest, third).stream().map(p -> pool.submit(() -> {
				gate.await();
				try {
					return service.join(p, invite.token()).seat();
				} catch (ResponseStatusException ex) {
					return ex.getStatusCode().value();
				}
			})).toList();
			gate.countDown();
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(2, 404);
		}
	}

	@Test
	void retriesCannotMoveCountdownOrRevealProblemEarly() {
		var invite = service.create(host, Difficulty.MEDIUM);
		var id = invite.duel().id();
		service.join(guest, invite.token());
		assertThat(service.ready(id, host).phase()).isEqualTo("LOBBY");
		var both = service.ready(id, guest);
		assertThat(both.phase()).isEqualTo("COUNTDOWN");
		assertThat(both.problem()).isNull();
		assertThat(both.startsAt()).isEqualTo(now.plusSeconds(3));
		assertThat(both.deadline()).isEqualTo(both.startsAt().plusSeconds(960));
		when(clock.now()).thenReturn(now.plusSeconds(2));
		assertThat(service.ready(id, guest).startsAt()).isEqualTo(both.startsAt());
		when(clock.now()).thenReturn(both.startsAt());
		var a = service.snapshot(id, host);
		var b = service.snapshot(id, guest);
		assertThat(a.phase()).isEqualTo("PLAYING");
		assertThat(a.problem()).isEqualTo(b.problem());
		assertThat(a.problem().difficulty()).isEqualTo(Difficulty.MEDIUM);
		assertThat(a.problem().samples()).hasSize(2);
	}

	@ParameterizedTest
	@CsvSource({"EASY,480", "MEDIUM,960", "HARD,1440"})
	void difficultySetsBothPlayersDeadlineAndClosesRunAndSubmitTogether(Difficulty level, int seconds) {
		var invite = service.create(host, level);
		var id = invite.duel().id();
		assertThat(invite.duel().durationSeconds()).isEqualTo(seconds);
		assertThat(service.join(guest, invite.token()).durationSeconds()).isEqualTo(seconds);
		service.ready(id, host);
		var countdown = service.ready(id, guest);
		var deadline = countdown.startsAt().plusSeconds(seconds);
		assertThat(countdown.deadline()).isEqualTo(deadline);

		when(clock.now()).thenReturn(deadline.minusMillis(1));
		assertThat(service.active(guest).deadline()).isEqualTo(deadline);
		assertThat(service.forSamples(id, host, "source").deadline()).isEqualTo(deadline);
		var request = UUID.randomUUID();
		service.receive(id, host, request, "source");
		when(clock.now()).thenReturn(deadline);
		assertThat(service.snapshot(id, guest).phase()).isEqualTo("RESOLVING");
		assertThatThrownBy(() -> service.forSamples(id, guest, "source")).isInstanceOf(ResponseStatusException.class);
		assertThatThrownBy(() -> service.receive(id, guest, UUID.randomUUID(), "late"))
				.isInstanceOf(ResponseStatusException.class);
		assertThat(service.complete(id, host, request, Verdict.ACCEPTED).winner()).isEqualTo(1);
	}

	private UUID play() {
		var invite = service.create(host, Difficulty.EASY);
		var id = invite.duel().id();
		service.join(guest, invite.token());
		service.ready(id, host);
		service.ready(id, guest);
		assertThatThrownBy(() -> service.receive(id, host, UUID.randomUUID(), "source"))
				.isInstanceOf(ResponseStatusException.class);
		when(clock.now()).thenReturn(now.plusSeconds(3));
		return id;
	}

	@Test
	void sampleRunsCannotScoreOrChangeEitherSnapshot() {
		var id = play();
		var mine = service.snapshot(id, host);
		var theirs = service.snapshot(id, guest);
		var result = new JavaJudge.ExampleResult(Verdict.ACCEPTED, "only-for-the-author", false);
		when(judge.runSamples(any())).thenReturn(new JavaJudge.Report(Verdict.ACCEPTED, List.of(result, result)));
		var response = submissions.run(id, host, "class Main {}");
		assertThat(response.examples()).hasSize(2);
		assertThat(response.examples().getFirst().output()).isEqualTo("only-for-the-author");
		assertThat(service.snapshot(id, host)).isEqualTo(mine);
		assertThat(service.snapshot(id, guest)).isEqualTo(theirs);
		assertThat(db.queryForObject("select count(*) from duel_receipts where duel_id=?", Integer.class, id)).isZero();
	}

	@Test
	void invalidRunsNeverReachTheWorker() {
		var invite = service.create(host, Difficulty.EASY);
		var id = invite.duel().id();
		assertThatThrownBy(() -> submissions.run(id, host, "source")).isInstanceOf(ResponseStatusException.class);
		service.join(guest, invite.token());
		service.ready(id, host);
		service.ready(id, guest);
		assertThatThrownBy(() -> submissions.run(id, guest, "source")).isInstanceOf(ResponseStatusException.class);
		when(clock.now()).thenReturn(now.plusSeconds(3));
		assertThatThrownBy(() -> submissions.run(id, third, "source")).isInstanceOf(ResponseStatusException.class);
		assertThatThrownBy(() -> submissions.run(id, host, " ")).isInstanceOf(ResponseStatusException.class);
		assertThatThrownBy(() -> submissions.run(id, host, "é".repeat(33000))).isInstanceOf(ResponseStatusException.class);
		when(clock.now()).thenReturn(now.plusSeconds(483));
		assertThatThrownBy(() -> submissions.run(id, host, "source")).isInstanceOf(ResponseStatusException.class);
		verifyNoInteractions(judge);
	}

	@Test
	void earlierAcceptedWinsEvenWhenItsVerdictArrivesAfterDeadline() {
		var id = play();
		var a = UUID.randomUUID();
		var b = UUID.randomUUID();
		when(clock.now()).thenReturn(now.plusSeconds(482));
		service.receive(id, host, a, "source");
		assertThat(service.receive(id, host, a, "source")).isNull();
		service.receive(id, guest, b, "source");
		assertThat(service.complete(id, guest, b, Verdict.ACCEPTED).winner()).isNull();
		when(clock.now()).thenReturn(now.plusSeconds(483));
		assertThat(service.snapshot(id, host).phase()).isEqualTo("RESOLVING");
		assertThatThrownBy(() -> service.receive(id, guest, UUID.randomUUID(), "late"))
				.isInstanceOf(ResponseStatusException.class);
		assertThat(service.complete(id, host, a, Verdict.ACCEPTED).winner()).isEqualTo(1);
		assertThat(service.complete(id, host, a, Verdict.WRONG_ANSWER).winner()).isEqualTo(1);
		assertThat(service.active(guest)).isNull();
	}

	@Test
	void simultaneousCreationsCannotReserveTwoSeatsForTheSameGuest() throws Exception {
		var gate = new CountDownLatch(1);
		try (var pool = Executors.newFixedThreadPool(2)) {
			var results = List.of(Difficulty.EASY, Difficulty.HARD).stream().map(level -> pool.submit(() -> {
				gate.await();
				try {
					service.create(host, level);
					return 200;
				} catch (ResponseStatusException ex) {
					return ex.getStatusCode().value();
				}
			})).toList();
			gate.countDown();
			assertThat(List.of(results.getFirst().get(), results.getLast().get())).containsExactlyInAnyOrder(200, 409);
		}
	}

	@Test
	void simultaneousAcceptsHaveOnlyOneWinner() throws Exception {
		var id = play();
		var a = UUID.randomUUID();
		var b = UUID.randomUUID();
		service.receive(id, guest, a, "source");
		service.receive(id, host, b, "source");
		try (var pool = Executors.newFixedThreadPool(2)) {
			var gate = new CountDownLatch(1);
			var first = pool.submit(() -> { gate.await(); return service.complete(id, guest, a, Verdict.ACCEPTED); });
			var second = pool.submit(() -> { gate.await(); return service.complete(id, host, b, Verdict.ACCEPTED); });
			gate.countDown();
			assertThat(first.get().winner()).isEqualTo(2);
			assertThat(second.get().winner()).isIn(null, 2);
			assertThat(service.snapshot(id, host).winner()).isEqualTo(2);
		}
	}

	@Test
	void disconnectedGuestsReturnToDrawAtExactDeadline() {
		var id = play();
		var request = UUID.randomUUID();
		service.receive(id, host, request, "source");
		service.complete(id, host, request, Verdict.WRONG_ANSWER);
		assertThat(service.snapshot(id, guest).lastVerdict()).isNull();
		when(clock.now()).thenReturn(now.plusSeconds(483));
		var result = service.snapshot(id, guest);
		assertThat(result.phase()).isEqualTo("DRAW");
		assertThat(result.winner()).isNull();
		assertThat(service.snapshot(id, host).phase()).isEqualTo("DRAW");
	}

	@Test
	void forfeitSurvivesLateVerdict() {
		var id = play();
		var request = UUID.randomUUID();
		service.receive(id, host, request, "source");
		assertThat(service.forfeit(id, host).winner()).isEqualTo(2);
		assertThat(service.complete(id, host, request, Verdict.ACCEPTED).winner()).isEqualTo(2);
	}

	@Test
	void laterAcceptedWaitsForEarlierFailureAndCannotLeakSource() {
		var id = play();
		var first = UUID.randomUUID();
		var second = UUID.randomUUID();
		service.receive(id, host, first, "private-source");
		assertThatThrownBy(() -> service.receive(id, host, UUID.randomUUID(), "another"))
				.isInstanceOf(ResponseStatusException.class);
		service.receive(id, guest, second, "other-source");
		var pending = service.complete(id, guest, second, Verdict.ACCEPTED);
		assertThat(pending.winner()).isNull();
		assertThat(pending.toString()).doesNotContain("private-source", "other-source");
		assertThat(service.complete(id, host, first, Verdict.WRONG_ANSWER).winner()).isEqualTo(2);
	}

	@Test
	void abandonedWorkerDoesNotHoldDuelOpenForever() {
		var id = play();
		service.receive(id, host, UUID.randomUUID(), "source");
		when(clock.now()).thenReturn(now.plusSeconds(124));
		assertThat(service.snapshot(id, host).lastVerdict()).isEqualTo("INFRASTRUCTURE_ERROR");
		assertThat(service.snapshot(id, guest).winner()).isNull();
	}
}
