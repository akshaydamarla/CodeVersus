package com.codeversus.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class GuestTokens {
	private static final SecureRandom RANDOM = new SecureRandom();

	private GuestTokens() {}

	public static String issue() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public static boolean valid(String value) {
		return value != null && value.matches("[A-Za-z0-9_-]{43}");
	}

	public static String hash(String value) {
		if (!valid(value)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token");
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(value.getBytes(StandardCharsets.US_ASCII)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
