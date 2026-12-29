package com.codeversus.backend.dto;

import java.time.Instant;
import java.util.UUID;

public record DuelSnapshot(UUID id, int seat, String phase, boolean joined, boolean hostReady, boolean guestReady,
		Instant serverTime, Instant expiresAt, Instant startsAt, Instant deadline, int durationSeconds,
		Integer winner, ProblemDetailResponse problem, String lastVerdict, boolean judging) {}
