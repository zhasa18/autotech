package com.autotech.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;

import org.springframework.stereotype.Component;

/**
 * Counts failed sign-ins per client, in memory (the app runs as one instance). The filter
 * decides what a client is.
 * <p>
 * The window is fixed: it starts with an address's first failure and lasts 15 minutes.
 * After 5 failures in it, the client is blocked until it ends.
 * <p>
 * Every attempt is counted when it starts, and given back if it turns out not to be a
 * failure. Counting only afterwards would let many simultaneous requests all get past the
 * limit.
 * <p>
 * The limit is deliberately not per username: the app has a single staff account, so
 * locking the username would let anyone on the network lock the only user out.
 */
@Component
class LoginAttemptLimiter {

	static final int MAX_FAILURES = 5;

	static final Duration WINDOW = Duration.ofMinutes(15);

	static final int MAX_CLIENTS = 10_000;

	// In the order the windows started, so expired entries are always at the front.
	private final LinkedHashMap<String, Attempts> attemptsByClient = new LinkedHashMap<>();

	private final Clock clock;

	LoginAttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Counts an attempt, unless the client is blocked.
	 */
	synchronized Decision tryAcquire(String client) {
		var now = this.clock.instant();
		removeExpired(now);
		var attempts = this.attemptsByClient.get(client);
		// Checked here as well: if the clock has stepped backwards, an expired entry can
		// sit behind one that is still running.
		if (attempts != null && !attempts.end().isAfter(now)) {
			this.attemptsByClient.remove(client);
			attempts = null;
		}
		if (attempts == null) {
			if (this.attemptsByClient.size() >= MAX_CLIENTS) {
				this.attemptsByClient.pollFirstEntry();
			}
			this.attemptsByClient.put(client, new Attempts(now.plus(WINDOW), 1, false));
			return Decision.ALLOWED;
		}
		if (attempts.count() >= MAX_FAILURES) {
			this.attemptsByClient.put(client, new Attempts(attempts.end(), attempts.count(), true));
			return new Decision(Duration.between(now, attempts.end()), !attempts.refused());
		}
		this.attemptsByClient.put(client, new Attempts(attempts.end(), attempts.count() + 1, attempts.refused()));
		return Decision.ALLOWED;
	}

	/** Gives back an attempt that failed for a reason other than wrong credentials. */
	synchronized void release(String client) {
		this.attemptsByClient.computeIfPresent(client, (key, attempts) -> (attempts.count() > 1)
				? new Attempts(attempts.end(), attempts.count() - 1, attempts.refused()) : null);
	}

	/** Forgets the client's failures, after a successful sign-in. */
	synchronized void reset(String client) {
		this.attemptsByClient.remove(client);
	}

	synchronized int trackedClients() {
		return this.attemptsByClient.size();
	}

	private void removeExpired(Instant now) {
		var entries = this.attemptsByClient.values().iterator();
		while (entries.hasNext() && !entries.next().end().isAfter(now)) {
			entries.remove();
		}
	}

	/**
	 * @param blockedFor zero if the attempt may go ahead, otherwise how long the client
	 * stays blocked
	 * @param firstRefusal whether this is the first attempt refused in the window
	 */
	record Decision(Duration blockedFor, boolean firstRefusal) {

		private static final Decision ALLOWED = new Decision(Duration.ZERO, false);

		boolean allowed() {
			return this.blockedFor.isZero();
		}

	}

	private record Attempts(Instant end, int count, boolean refused) {
	}

}
