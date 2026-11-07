package com.autotech.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.autotech.customer.Customer;
import org.junit.jupiter.api.Test;

class VehicleTests {

	private static final String VALID_VIN = "1HGCM82633A004352";

	private static Customer customer() {
		return new Customer("Jordan Example", null, null, null);
	}

	@Test
	void vinShorterThanSeventeenCharactersIsRejected() {
		var shortVin = VALID_VIN.substring(0, 16);

		assertThatThrownBy(() -> new Vehicle(customer(), 2020, "Honda", "Accord", null, shortVin))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void vinLongerThanSeventeenCharactersIsRejected() {
		var longVin = VALID_VIN + "X";

		assertThatThrownBy(() -> new Vehicle(customer(), 2020, "Honda", "Accord", null, longVin))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void nullVinIsAllowed() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, null);

		assertThat(vehicle.getVin()).isNull();
	}

	@Test
	void seventeenCharacterVinIsAccepted() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, VALID_VIN);

		assertThat(vehicle.getVin()).isEqualTo(VALID_VIN);
	}

	@Test
	void nullCustomerIsRejected() {
		assertThatThrownBy(() -> new Vehicle(null, 2020, "Honda", "Accord", null, VALID_VIN))
			.isInstanceOf(NullPointerException.class);
	}

}
