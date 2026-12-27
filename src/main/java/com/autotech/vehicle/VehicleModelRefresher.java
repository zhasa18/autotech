package com.autotech.vehicle;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Adds newly released models to the stored list about once a month. It checks daily
 * whether a refresh is due rather than running on a fixed date, so a computer that was
 * off or offline that day catches up later. Stored models are never removed.
 */
@Component
@EnableScheduling
@ConditionalOnProperty("autotech.vehicle-models.refresh-enabled")
class VehicleModelRefresher {

	private static final Logger log = LoggerFactory.getLogger(VehicleModelRefresher.class);

	private static final Duration REFRESH_AFTER = Duration.ofDays(30);

	private final VehicleModelRepository modelRepository;

	private final VehicleModelRefreshRepository refreshRepository;

	private final VpicClient vpicClient;

	private final Clock clock;

	VehicleModelRefresher(VehicleModelRepository modelRepository, VehicleModelRefreshRepository refreshRepository,
			VpicClient vpicClient, Clock clock) {
		this.modelRepository = modelRepository;
		this.refreshRepository = refreshRepository;
		this.vpicClient = vpicClient;
		this.clock = clock;
	}

	@Scheduled(initialDelay = 1, fixedDelay = 24 * 60, timeUnit = TimeUnit.MINUTES)
	void refreshIfDue() {
		var now = clock.instant();
		var last = refreshRepository.findById(VehicleModelRefresh.ONLY_ID).orElseThrow().getRefreshedAt();
		if (last.plus(REFRESH_AFTER).isAfter(now)) {
			return;
		}
		// Starts at the year of the last refresh, so years missed while the app was off
		// are
		// filled in. Next year's cars go on sale this year.
		int firstYear = LocalDate.ofInstant(last, clock.getZone()).getYear();
		int lastYear = LocalDate.ofInstant(now, clock.getZone()).getYear() + 1;
		try {
			int added = 0;
			for (var make : VehicleCatalogService.MAKES) {
				for (int year = firstYear; year <= lastYear; year++) {
					added += addNewModels(make, year);
				}
			}
			refreshRepository.save(new VehicleModelRefresh(now));
			log.info("Vehicle model list refreshed, {} models added", added);
		}
		catch (RestClientException ex) {
			// What was added so far stays, and the next daily check tries again.
			log.warn("Vehicle model list not refreshed, will retry tomorrow: {}", ex.getMessage());
		}
	}

	private int addNewModels(String make, int year) {
		var known = new HashSet<>(modelRepository.findNames(make, year));
		var added = vpicClient.findModels(make, year)
			.stream()
			.filter(name -> !known.contains(name))
			.map(name -> new VehicleModel(make, name, year))
			.toList();
		modelRepository.saveAll(added);
		return added.size();
	}

}
