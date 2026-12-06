package com.timerdar.farmCrm.ui.print;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class BillPrintStore {

	private static final long TTL_MS = Duration.ofMinutes(15).toMillis();

	private record Entry(String text, long expiresAt) {
	}

	private final Map<String, Entry> entries = new ConcurrentHashMap<>();

	public String put(String text) {
		cleanup();
		String token = UUID.randomUUID().toString();
		entries.put(token, new Entry(text == null ? "" : text, System.currentTimeMillis() + TTL_MS));
		return token;
	}

	public String get(String token) {
		Entry entry = entries.get(token);
		if (entry == null) {
			return null;
		}
		if (entry.expiresAt < System.currentTimeMillis()) {
			entries.remove(token);
			return null;
		}
		return entry.text;
	}

	private void cleanup() {
		long now = System.currentTimeMillis();
		entries.entrySet().removeIf(e -> e.getValue().expiresAt < now);
	}
}
