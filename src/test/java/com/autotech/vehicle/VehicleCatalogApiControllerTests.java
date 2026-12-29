package com.autotech.vehicle;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.autotech.common.ClockConfig;
import com.autotech.common.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

// Uses the real service with mocked models and vPIC, so the make list is covered too.
@WebMvcTest(VehicleCatalogApiController.class)
@Import({ SecurityConfig.class, ClockConfig.class, VehicleCatalogService.class })
class VehicleCatalogApiControllerTests {

	private final MockMvc mockMvc;

	@MockitoBean
	private VehicleModelRepository modelRepository;

	@MockitoBean
	private VpicClient vpicClient;

	@Autowired
	VehicleCatalogApiControllerTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@Test
	void makesAreListed() throws Exception {
		mockMvc.perform(get("/api/vehicle-catalog/makes").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0]").value("Acura"));
	}

	@Test
	void modelsAreSortedAndTheMakeCanBeInAnyCase() throws Exception {
		given(modelRepository.findNames("Honda", 2015)).willReturn(List.of("Civic", "Accord"));

		mockMvc.perform(get("/api/vehicle-catalog/models?make=honda&year=2015").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[1]").value("Civic"));
	}

	@Test
	void yearsBeforeTheYearListsShowAllModelsOfTheMake() throws Exception {
		given(modelRepository.findNames("Honda")).willReturn(List.of("Prelude"));

		mockMvc.perform(get("/api/vehicle-catalog/models?make=Honda&year=1995").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0]").value("Prelude"));
	}

	@Test
	void unlistedMakeHasNoModels() throws Exception {
		mockMvc.perform(get("/api/vehicle-catalog/models?make=Studebaker").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").isEmpty());
		verifyNoInteractions(modelRepository);
	}

	@Test
	void vinDetailsUseOurSpellingOfTheMake() throws Exception {
		given(vpicClient.decodeVin("1HGCM82633A004352")).willReturn(new VinDetails(2003, "HONDA", "Accord", "EX-V6"));

		mockMvc.perform(get("/api/vehicle-catalog/vins/1HGCM82633A004352").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.make").value("Honda"))
			.andExpect(jsonPath("$.trim").value("EX-V6"));
	}

	@Test
	void malformedVinIsABadRequest() throws Exception {
		mockMvc.perform(get("/api/vehicle-catalog/vins/TOOSHORT").with(user("staff")))
			.andExpect(status().isBadRequest());
		verifyNoInteractions(vpicClient);
	}

	@Test
	void failedVinLookupIsABadGateway() throws Exception {
		given(vpicClient.decodeVin("1HGCM82633A004352")).willThrow(new ResourceAccessException("timed out"));

		mockMvc.perform(get("/api/vehicle-catalog/vins/1HGCM82633A004352").with(user("staff")))
			.andExpect(status().isBadGateway());
	}

	@Test
	void unauthenticatedRequestIsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/vehicle-catalog/makes")).andExpect(status().isUnauthorized());
	}

}
