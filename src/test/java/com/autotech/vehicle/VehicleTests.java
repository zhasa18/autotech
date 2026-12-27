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

		assertThatThrownBy(() -> new Vehicle(customer(), 2020, "Honda", "Accord", null, null, shortVin))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void vinLongerThanSeventeenCharactersIsRejected() {
		var longVin = VALID_VIN + "X";

		assertThatThrownBy(() -> new Vehicle(customer(), 2020, "Honda", "Accord", null, null, longVin))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void nullVinIsAllowed() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, null, null);

		assertThat(vehicle.getVin()).isNull();
	}

	@Test
	void seventeenCharacterVinIsAccepted() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, null, VALID_VIN);

		assertThat(vehicle.getVin()).isEqualTo(VALID_VIN);
	}

	@Test
	void updateReplacesAllFields() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, "ABC123", null);

		vehicle.update(2018, "Toyota", "Camry", null, null, VALID_VIN);

		assertThat(vehicle.getModelYear()).isEqualTo(2018);
		assertThat(vehicle.getMake()).isEqualTo("Toyota");
		assertThat(vehicle.getModel()).isEqualTo("Camry");
		assertThat(vehicle.getPlate()).isNull();
		assertThat(vehicle.getVin()).isEqualTo(VALID_VIN);
	}

	@Test
	void updateWithShortVinIsRejectedAndKeepsTheOldValues() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, null, null);
		var shortVin = VALID_VIN.substring(0, 16);

		assertThatThrownBy(() -> vehicle.update(2018, "Toyota", "Camry", null, null, shortVin))
			.isInstanceOf(IllegalArgumentException.class);
		assertThat(vehicle.getMake()).isEqualTo("Honda");
		assertThat(vehicle.getVin()).isNull();
	}

	@Test
	void updateWithNullVinClearsTheVin() {
		var vehicle = new Vehicle(customer(), 2020, "Honda", "Accord", null, null, VALID_VIN);

		vehicle.update(2020, "Honda", "Accord", null, null, null);

		assertThat(vehicle.getVin()).isNull();
	}

	@Test
	void nullCustomerIsRejected() {
		assertThatThrownBy(() -> new Vehicle(null, 2020, "Honda", "Accord", null, null, VALID_VIN))
			.isInstanceOf(NullPointerException.class);
	}

}
