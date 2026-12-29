package com.codeversus.backend.service;

import java.time.Instant;

import org.springframework.stereotype.Component;

@Component
public class ServerTime {
	public Instant now() {
		return Instant.now();
	}
}
