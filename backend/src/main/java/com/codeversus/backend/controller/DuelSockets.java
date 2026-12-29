package com.codeversus.backend.controller;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.codeversus.backend.service.DuelChanged;
import com.codeversus.backend.service.DuelService;
import com.codeversus.backend.service.GuestTokens;

@RestController
@EnableWebSocket
public class DuelSockets extends TextWebSocketHandler implements WebSocketConfigurer {
	private record Ticket(UUID duel, Instant expires) {}

	private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();
	private final Map<WebSocketSession, UUID> members = new ConcurrentHashMap<>();
	private final DuelService duels;
	private final String origin;

	public DuelSockets(DuelService duels, @Value("${codeversus.client-origin:}") String origin) {
		this.duels = duels;
		this.origin = origin;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		var registration = registry.addHandler(this, "/api/v1/events");
		if (!origin.isBlank()) registration.setAllowedOrigins(origin);
	}

	// HTTP uses a first-party guest cookie. The socket can connect directly to
	// a separate Render origin without relying on third-party cookies.
	@PostMapping(value = "/api/v1/duels/{id}/ticket", headers = "X-CodeVersus=1")
	public ResponseEntity<Map<String, String>> ticket(@CookieValue(DuelController.COOKIE) String token,
			@PathVariable UUID id) {
		duels.snapshot(id, GuestTokens.hash(token));
		var now = Instant.now();
		tickets.values().removeIf(t -> !now.isBefore(t.expires()));
		var key = GuestTokens.issue();
		tickets.put(GuestTokens.hash(key), new Ticket(id, now.plusSeconds(30)));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("ticket", key));
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		session.setTextMessageSizeLimit(128);
		java.util.concurrent.CompletableFuture.delayedExecutor(10, java.util.concurrent.TimeUnit.SECONDS)
				.execute(() -> {
					if (!members.containsKey(session)) close(session);
				});
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
		String key = message.getPayload();
		Ticket ticket = GuestTokens.valid(key) ? tickets.remove(GuestTokens.hash(key)) : null;
		if (ticket == null || !Instant.now().isBefore(ticket.expires()) || members.containsKey(session)) {
			close(session);
			return;
		}
		synchronized (session) {
			members.put(session, ticket.duel());
			session.sendMessage(new TextMessage("refresh"));
		}
	}

	@TransactionalEventListener
	public void changed(DuelChanged change) {
		members.forEach((session, id) -> {
			if (!change.id().equals(id)) return;
			synchronized (session) {
				try {
					session.sendMessage(new TextMessage("refresh"));
				} catch (IOException | IllegalStateException error) {
					close(session);
				}
			}
		});
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		members.remove(session);
	}

	private void close(WebSocketSession session) {
		members.remove(session);
		try {
			session.close(CloseStatus.POLICY_VIOLATION);
		} catch (IOException ignored) {
			// Transport already gone.
		}
	}
}
