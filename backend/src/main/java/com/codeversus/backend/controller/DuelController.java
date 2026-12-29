package com.codeversus.backend.controller;

import java.time.Duration;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

import com.codeversus.backend.dto.DuelSnapshot;
import com.codeversus.backend.dto.SampleRunResponse;
import com.codeversus.backend.enums.Difficulty;
import com.codeversus.backend.service.DuelService;
import com.codeversus.backend.service.GuestTokens;
import com.codeversus.backend.service.SubmissionService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/v1/duels")
public class DuelController {
	public static final String COOKIE = "cv_guest";
	private final DuelService duels;
	private final SubmissionService submissions;

	public DuelController(DuelService duels, SubmissionService submissions) {
		this.duels = duels;
		this.submissions = submissions;
	}

	public record Create(Difficulty difficulty) {}
	public record SampleRun(String source) {
		@Override public String toString() { return "SampleRun[private]"; }
	}
	public record Submission(UUID requestId, String source) {
		@Override public String toString() { return "Submission[private]"; }
	}
	public record Join(String token) {
		@Override public String toString() { return "Join[private]"; }
	}

	@PostMapping(value = "/guest", headers = "X-CodeVersus=1")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void guest(@CookieValue(name = COOKIE, required = false) String token,
			HttpServletRequest request, HttpServletResponse response) {
		if (!GuestTokens.valid(token)) {
			var cookie = ResponseCookie.from(COOKIE, GuestTokens.issue()).httpOnly(true).secure(request.isSecure())
					.sameSite("Strict").path("/").maxAge(Duration.ofDays(7)).build();
			response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
		}
	}

	@PostMapping(headers = "X-CodeVersus=1")
	public DuelService.Invitation create(@CookieValue(COOKIE) String token, @RequestBody Create body) {
		return duels.create(GuestTokens.hash(token), body.difficulty());
	}

	@PostMapping(value = "/join", headers = "X-CodeVersus=1")
	public DuelSnapshot join(@CookieValue(COOKIE) String token, @RequestBody Join body) {
		return duels.join(GuestTokens.hash(token), body.token());
	}

	@GetMapping("/{id}")
	public DuelSnapshot get(@CookieValue(COOKIE) String token, @PathVariable UUID id) {
		return duels.snapshot(id, GuestTokens.hash(token));
	}

	@GetMapping("/active")
	public DuelSnapshot active(@CookieValue(COOKIE) String token) {
		return duels.active(GuestTokens.hash(token));
	}

	@PostMapping(value = "/{id}/run", headers = "X-CodeVersus=1")
	public SampleRunResponse run(@CookieValue(COOKIE) String token, @PathVariable UUID id,
			@RequestBody SampleRun body) {
		return submissions.run(id, GuestTokens.hash(token), body.source());
	}

	@PostMapping(value = "/{id}/submit", headers = "X-CodeVersus=1")
	public DuelSnapshot submit(@CookieValue(COOKIE) String token, @PathVariable UUID id,
			@RequestBody Submission body) {
		return submissions.submit(id, GuestTokens.hash(token), body.requestId(), body.source());
	}

	@PostMapping(value = "/{id}/forfeit", headers = "X-CodeVersus=1")
	public DuelSnapshot forfeit(@CookieValue(COOKIE) String token, @PathVariable UUID id) {
		return duels.forfeit(id, GuestTokens.hash(token));
	}

	@PostMapping(value = "/{id}/ready", headers = "X-CodeVersus=1")
	public DuelSnapshot ready(@CookieValue(COOKIE) String token, @PathVariable UUID id) {
		return duels.ready(id, GuestTokens.hash(token));
	}

	@PostMapping(value = "/{id}/cancel", headers = "X-CodeVersus=1")
	public DuelSnapshot cancel(@CookieValue(COOKIE) String token, @PathVariable UUID id) {
		return duels.cancel(id, GuestTokens.hash(token));
	}
}
