package com.codeversus.backend.model;

import java.time.Instant;
import java.util.UUID;

public record Duel(UUID id, String hostHash, String guestHash, long problemId, int suiteVersion,
		Instant expiresAt, boolean hostReady, boolean guestReady, Instant startsAt,
		int durationSeconds, String outcome, Integer winner) {

	public int seat(String player) {
		if (player.equals(hostHash)) return 1;
		if (player.equals(guestHash)) return 2;
		return 0;
	}

	public Instant deadline() {
		return startsAt == null ? null : startsAt.plusSeconds(durationSeconds);
	}
}
