package com.autotech;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

// Its own empty database, so invoices can be inserted as they were before V7.
@Testcontainers
class SnapshotBackfillMigrationTests {

	@Container
	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

	@Test
	void existingInvoicesGetTheirCustomerAndVehicleDetails() {
		var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
				POSTGRES.getPassword());
		var jdbc = new JdbcTemplate(dataSource);
		Flyway.configure().dataSource(dataSource).target("6").load().migrate();
		var customerId = jdbc.queryForObject("""
				INSERT INTO customer (name, phone, email, address)
				VALUES ('Sam Rivera', '555-0100', 'sam@example.com', '1 Elm St') RETURNING id""", Long.class);
		var vehicleId = jdbc.queryForObject("""
				INSERT INTO vehicle (customer_id, model_year, make, model, trim_level, plate, vin)
				VALUES (?, 2015, 'Honda', 'Accord', 'EX', 'ABC123', '1HGCM82633A004352') RETURNING id""", Long.class,
				customerId);
		var withVehicle = jdbc.queryForObject(
				"INSERT INTO invoice (customer_id, vehicle_id) VALUES (?, ?) RETURNING id", Long.class, customerId,
				vehicleId);
		var withoutVehicle = jdbc.queryForObject("INSERT INTO invoice (customer_id) VALUES (?) RETURNING id",
				Long.class, customerId);

		Flyway.configure().dataSource(dataSource).target("7").load().migrate();

		var select = """
				SELECT customer_name, customer_phone, customer_email, customer_address, vehicle_year, vehicle_make,
						vehicle_model, vehicle_trim, vehicle_plate, vehicle_vin
				FROM invoice WHERE id = ?""";
		assertThat(jdbc.queryForMap(select, withVehicle)).containsAllEntriesOf(
				Map.of("customer_name", "Sam Rivera", "customer_phone", "555-0100", "customer_email", "sam@example.com",
						"customer_address", "1 Elm St", "vehicle_year", 2015, "vehicle_make", "Honda", "vehicle_model",
						"Accord", "vehicle_trim", "EX", "vehicle_plate", "ABC123", "vehicle_vin", "1HGCM82633A004352"));
		assertThat(jdbc.queryForMap(select, withoutVehicle)).containsEntry("customer_name", "Sam Rivera")
			.containsEntry("vehicle_make", null)
			.containsEntry("vehicle_vin", null);
	}

}
