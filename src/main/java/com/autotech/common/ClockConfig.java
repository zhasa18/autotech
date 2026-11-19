package com.autotech.common;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ClockConfig {

	// A bean so tests can swap in a fixed clock instead of depending on today's date. The
	// zone is explicit because servers (e.g. EC2) default to UTC, which would show
	// tomorrow's date to the shop in the evening.
	@Bean
	Clock clock(@Value("${autotech.time-zone:America/Chicago}") ZoneId zone) {
		return Clock.system(zone);
	}

}
