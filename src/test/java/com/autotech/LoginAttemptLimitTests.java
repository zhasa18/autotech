package com.autotech;

import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// Each test signs in from its own addresses, because the counts outlive a test.
@Import({ TestcontainersConfiguration.class, LoginAttemptLimitTests.MovableClockConfig.class })
@SpringBootTest
@AutoConfigureMockMvc
class LoginAttemptLimitTests {

	@TestConfiguration
	static class MovableClockConfig {

		@Bean
		@Primary
		MovableClock movableClock() {
			return new MovableClock();
		}

	}

	static class MovableClock extends Clock {

		private Instant now = Instant.parse("2026-03-10T15:00:00Z");

		void advance(Duration duration) {
			this.now = this.now.plus(duration);
		}

		@Override
		public Instant instant() {
			return this.now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return Clock.fixed(this.now, zone);
		}

	}

	private final MockMvc mockMvc;

	private final MovableClock clock;

	private final String username;

	private final String password;

	@Autowired
	LoginAttemptLimitTests(MockMvc mockMvc, MovableClock clock, @Value("${spring.security.user.name}") String username,
			@Value("${spring.security.user.password}") String password) {
		this.mockMvc = mockMvc;
		this.clock = clock;
		this.username = username;
		this.password = password;
	}

	@Test
	void fiveFailuresBlockEvenTheCorrectPassword() throws Exception {
		fail("10.0.0.1", 5);

		signIn("10.0.0.1", "wrong").andExpect(status().isTooManyRequests());
		signIn("10.0.0.1", this.password).andExpect(status().isTooManyRequests())
			.andExpect(unauthenticated())
			.andExpect(header().string("Retry-After", "900"))
			.andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
			.andExpect(jsonPath("$.title", is("Too many sign-in attempts")))
			.andExpect(jsonPath("$.detail", is("Try again in 15 minutes.")));
	}

	@Test
	void theBlockEndsWithTheWindow() throws Exception {
		fail("10.0.0.2", 5);

		this.clock.advance(Duration.ofMinutes(15).minusMillis(500));
		signIn("10.0.0.2", this.password).andExpect(status().isTooManyRequests())
			.andExpect(header().string("Retry-After", "1"))
			.andExpect(jsonPath("$.detail", is("Try again in 1 minute.")));

		this.clock.advance(Duration.ofMillis(500));
		signIn("10.0.0.2", this.password).andExpect(status().isNoContent());
	}

	@Test
	void successResetsTheCount() throws Exception {
		fail("10.0.0.3", 4);
		signIn("10.0.0.3", this.password).andExpect(status().isNoContent());
		fail("10.0.0.3", 4);

		signIn("10.0.0.3", this.password).andExpect(status().isNoContent());
	}

	@Test
	void eachAddressIsCountedSeparately() throws Exception {
		fail("10.0.0.4", 5);

		signIn("10.0.0.4", this.password).andExpect(status().isTooManyRequests());
		signIn("10.0.0.5", this.password).andExpect(status().isNoContent());
	}

	@Test
	void forwardedForHeaderDoesNotChangeTheAddress() throws Exception {
		fail("10.0.0.6", 5);

		this.mockMvc.perform(post("/api/login").param("username", this.username)
			.param("password", this.password)
			.header("X-Forwarded-For", "10.9.9.9")
			.with(csrf())
			.with(request -> {
				request.setRemoteAddr("10.0.0.6");
				return request;
			})).andExpect(status().isTooManyRequests());
	}

	@Test
	void requestsWithoutCsrfTokenDoNotCount() throws Exception {
		for (int i = 0; i < 10; i++) {
			this.mockMvc.perform(
					post("/api/login").param("username", this.username).param("password", "wrong").with(request -> {
						request.setRemoteAddr("10.0.0.7");
						return request;
					}))
				.andExpect(status().is4xxClientError())
				.andExpect(unauthenticated());
		}

		fail("10.0.0.7", 4);
		signIn("10.0.0.7", this.password).andExpect(status().isNoContent());
	}

	private void fail(String address, int times) throws Exception {
		for (int i = 0; i < times; i++) {
			signIn(address, "wrong").andExpect(status().isUnauthorized());
		}
	}

	private ResultActions signIn(String address, String password) throws Exception {
		return this.mockMvc.perform(post("/api/login").param("username", this.username)
			.param("password", password)
			.with(csrf())
			.with(request -> {
				request.setRemoteAddr(address);
				return request;
			}));
	}

}
