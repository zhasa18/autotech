package com.autotech.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTests {

	private Instant now = Instant.parse("2026-03-10T15:00:00Z");

	private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(new Clock() {

		@Override
		public Instant instant() {
			return LoginAttemptLimiterTests.this.now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	});

	@Test
	void attemptsStillInProgressCountTowardsTheLimit() {
		useUp("client");
		assertThat(this.limiter.tryAcquire("client").blockedFor()).isEqualTo(Duration.ofMinutes(15));

		this.limiter.release("client");
		assertThat(this.limiter.tryAcquire("client").allowed()).isTrue();
	}

	@Test
	void onlyTheFirstRefusalOfABlockIsMarked() {
		useUp("client");
		assertThat(this.limiter.tryAcquire("client").firstRefusal()).isTrue();
		assertThat(this.limiter.tryAcquire("client").firstRefusal()).isFalse();

		this.now = this.now.plus(LoginAttemptLimiter.WINDOW);
		useUp("client");
		assertThat(this.limiter.tryAcquire("client").firstRefusal()).isTrue();
	}

	@Test
	void expiredBlockEndsEvenBehindALaterOneAfterTheClockStepsBack() {
		this.limiter.tryAcquire("first");
		this.now = this.now.minus(Duration.ofMinutes(10));
		useUp("second");

		// "second" has expired, but "first", which is ahead of it, has not.
		this.now = this.now.plus(Duration.ofMinutes(16));

		assertThat(this.limiter.tryAcquire("second").allowed()).isTrue();
		assertThat(this.limiter.trackedClients()).isEqualTo(2);
	}

	@Test
	void trackedClientsStayBoundedByDroppingTheOldest() {
		useUp("oldest");
		for (int i = 0; i < LoginAttemptLimiter.MAX_CLIENTS + 100; i++) {
			this.limiter.tryAcquire("client-" + i);
		}

		assertThat(this.limiter.trackedClients()).isEqualTo(LoginAttemptLimiter.MAX_CLIENTS);
		assertThat(this.limiter.tryAcquire("oldest").allowed()).isTrue();
	}

	@Test
	void ipv6AddressesInTheSame64AreOneClient() {
		assertThat(LoginAttemptFilter.clientKey("2001:db8:1:2::1"))
			.isEqualTo(LoginAttemptFilter.clientKey("2001:db8:1:2:ffff:ffff:ffff:ffff"))
			.isEqualTo(LoginAttemptFilter.clientKey("2001:0DB8:0001:0002:0:0:0:9%1"))
			.isNotEqualTo(LoginAttemptFilter.clientKey("2001:db8:1:3::1"));
	}

	@Test
	void ipv4AddressesAreKeptWholeAlsoWhenMappedIntoIpv6() {
		assertThat(LoginAttemptFilter.clientKey("192.0.2.1")).isEqualTo("192.0.2.1");
		assertThat(LoginAttemptFilter.clientKey("::ffff:192.0.2.1")).isEqualTo("192.0.2.1");
		assertThat(LoginAttemptFilter.clientKey("192.0.2.2")).isEqualTo("192.0.2.2");
	}

	private void useUp(String client) {
		for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
			assertThat(this.limiter.tryAcquire(client).allowed()).isTrue();
		}
	}

}
