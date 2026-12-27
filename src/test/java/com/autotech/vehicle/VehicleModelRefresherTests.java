package com.autotech.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import com.autotech.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.ResourceAccessException;

// Real database, including the starting list from the migration; only vPIC is mocked.
@Import(TestcontainersConfiguration.class)
@DataJpaTest
class VehicleModelRefresherTests {

	private static final Instant NOW = Instant.parse("2028-03-10T18:00:00Z");

	private final VehicleModelRepository modelRepository;

	private final VehicleModelRefreshRepository refreshRepository;

	private final VpicClient vpicClient = mock();

	private final VehicleModelRefresher refresher;

	@Autowired
	VehicleModelRefresherTests(VehicleModelRepository modelRepository,
			VehicleModelRefreshRepository refreshRepository) {
		this.modelRepository = modelRepository;
		this.refreshRepository = refreshRepository;
		this.refresher = new VehicleModelRefresher(modelRepository, refreshRepository, vpicClient,
				Clock.fixed(NOW, ZoneId.of("America/Chicago")));
	}

	@BeforeEach
	void vpicKnowsNothingUnlessToldOtherwise() {
		given(vpicClient.findModels(anyString(), anyInt())).willReturn(List.of());
	}

	private void lastRefreshedAt(String instant) {
		refreshRepository.saveAndFlush(new VehicleModelRefresh(Instant.parse(instant)));
	}

	private Instant lastRefresh() {
		return refreshRepository.findById(VehicleModelRefresh.ONLY_ID).orElseThrow().getRefreshedAt();
	}

	@Test
	void migrationProvidesModelsToStartWith() {
		assertThat(modelRepository.findNames("Honda", 2015)).contains("Accord", "CR-V", "Ridgeline");
		assertThat(modelRepository.findNames("Honda")).contains("Prelude").doesNotHaveDuplicates();
	}

	@Test
	void addsOnlyNewModelsFromTheLastRefreshThroughNextYear() {
		lastRefreshedAt("2027-06-01T00:00:00Z");
		modelRepository.save(new VehicleModel("Honda", "Known", 2028));
		given(vpicClient.findModels("Honda", 2028)).willReturn(List.of("Known", "New"));

		refresher.refreshIfDue();

		assertThat(modelRepository.findNames("Honda", 2028)).containsOnlyOnce("Known", "New");
		verify(vpicClient, never()).findModels("Honda", 2026);
		verify(vpicClient).findModels("Honda", 2027);
		verify(vpicClient).findModels("Honda", 2029);
		assertThat(lastRefresh()).isEqualTo(NOW);
	}

	@Test
	void doesNothingWithinAMonthOfTheLastRefresh() {
		lastRefreshedAt("2028-02-20T00:00:00Z");
		clearInvocations(vpicClient);

		refresher.refreshIfDue();

		verifyNoInteractions(vpicClient);
	}

	@Test
	void failedRefreshKeepsTheListAndIsStillDue() {
		lastRefreshedAt("2027-06-01T00:00:00Z");
		given(vpicClient.findModels("Honda", 2028)).willThrow(new ResourceAccessException("offline"));

		refresher.refreshIfDue();

		assertThat(modelRepository.findNames("Honda", 2015)).contains("Accord");
		assertThat(lastRefresh()).isEqualTo(Instant.parse("2027-06-01T00:00:00Z"));
	}

}
