package com.autotech.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;

import org.junit.jupiter.api.Test;

class ClockConfigTests {

	@Test
	void clockUsesTheGivenZone() {
		var clock = new ClockConfig().clock(ZoneId.of("America/Chicago"));

		assertThat(clock.getZone()).isEqualTo(ZoneId.of("America/Chicago"));
	}

}
