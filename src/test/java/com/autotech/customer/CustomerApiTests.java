package com.autotech.customer;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autotech.TestcontainersConfiguration;
import com.autotech.vehicle.Vehicle;
import com.autotech.vehicle.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// Transactional, so the rows each test adds are rolled back afterwards.
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CustomerApiTests {

	private final MockMvc mockMvc;

	private final CustomerRepository customerRepository;

	private final VehicleRepository vehicleRepository;

	private Customer maria;

	@Autowired
	CustomerApiTests(MockMvc mockMvc, CustomerRepository customerRepository, VehicleRepository vehicleRepository) {
		this.mockMvc = mockMvc;
		this.customerRepository = customerRepository;
		this.vehicleRepository = vehicleRepository;
	}

	@BeforeEach
	void saveCustomers() {
		this.maria = save("Maria Gonzalez", "(512) 555-0187", "mg@example.com");
		save("James Whitfield", null, "james42@example.com");
		save("100% Autos_LLC", "n/a", null);
		this.vehicleRepository.save(new Vehicle(this.maria, 2018, "Honda", "Civic", null, "LKT4821", null));
		this.vehicleRepository.save(new Vehicle(this.maria, null, null, null, null, "NOPLATE", null));
	}

	private Customer save(String name, String phone, String email) {
		return this.customerRepository.save(new Customer(name, phone, email, null));
	}

	private ResultActions search(String query) throws Exception {
		return this.mockMvc.perform(get("/api/customers").param("q", query).with(user("staff")))
			.andExpect(status().isOk());
	}

	@Test
	void matchesNamePhoneAndEmailIgnoringCase() throws Exception {
		search("gONZ").andExpect(jsonPath("$[*].name", contains("Maria Gonzalez")))
			.andExpect(jsonPath("$[0].id").value(this.maria.getId()))
			.andExpect(jsonPath("$[0].phone").value("(512) 555-0187"))
			.andExpect(jsonPath("$[0].vehicleCount").value(2))
			.andExpect(jsonPath("$[0].version").value(this.maria.getVersion()));
		search("555-01").andExpect(jsonPath("$[*].name", contains("Maria Gonzalez")));
		search("5125550187").andExpect(jsonPath("$[*].name", contains("Maria Gonzalez")));
		search("JAMES42@").andExpect(jsonPath("$[*].name", contains("James Whitfield")))
			.andExpect(jsonPath("$[0].vehicleCount").value(0));
	}

	@Test
	void likeWildcardsAreMatchedAsTyped() throws Exception {
		search("%").andExpect(jsonPath("$[*].name", contains("100% Autos_LLC")));
		search("_").andExpect(jsonPath("$[*].name", contains("100% Autos_LLC")));
		search("!").andExpect(jsonPath("$", empty()));
	}

	@Test
	void anOverlongQueryIsCutToTheLongestSearchableLength() throws Exception {
		search("mg@example.com" + "x".repeat(10_000)).andExpect(jsonPath("$").isEmpty());
		search("Maria" + " ".repeat(CustomerApiController.MAX_QUERY_LENGTH) + "zzz")
			.andExpect(jsonPath("$[*].name", contains("Maria Gonzalez")));
	}

	@Test
	void blankOrMissingQueryFindsNothing() throws Exception {
		search("  ").andExpect(jsonPath("$", empty()));
		this.mockMvc.perform(get("/api/customers").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", empty()));
	}

	@Test
	void returnsAtMostTenCustomersInNameOrder() throws Exception {
		for (int i = 12; i > 0; i--) {
			save("Repeat %02d".formatted(i), null, null);
		}

		search("repeat").andExpect(jsonPath("$", hasSize(10)))
			.andExpect(jsonPath("$[0].name").value("Repeat 01"))
			.andExpect(jsonPath("$[9].name").value("Repeat 10"));
	}

	@Test
	void listsACustomersVehicles() throws Exception {
		this.mockMvc.perform(get("/api/customers/" + this.maria.getId() + "/vehicles").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(2)))
			.andExpect(jsonPath("$[0].description").value("2018 Honda Civic"))
			.andExpect(jsonPath("$[0].plate").value("LKT4821"))
			.andExpect(jsonPath("$[0].version").value(0))
			.andExpect(jsonPath("$[1].description").value(nullValue()));
	}

	@Test
	void vehiclesOfAnUnknownCustomerAreNotFound() throws Exception {
		this.mockMvc.perform(get("/api/customers/999999/vehicles").with(user("staff")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Customer 999999 not found"));
	}

	@Test
	void requiresSignIn() throws Exception {
		this.mockMvc.perform(get("/api/customers").param("q", "maria")).andExpect(status().isUnauthorized());
		this.mockMvc.perform(get("/api/customers/1/vehicles")).andExpect(status().isUnauthorized());
	}

}
