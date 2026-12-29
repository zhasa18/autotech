package com.autotech.invoice;

import com.autotech.vehicle.Vehicle;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * The vehicle's details as they were when the invoice was last saved.
 */
@Embeddable
public record VehicleSnapshot(@Column(name = "vehicle_year") Integer year,
		@Column(name = "vehicle_make", length = 50) String make,
		@Column(name = "vehicle_model", length = 50) String model,
		@Column(name = "vehicle_trim", length = 50) String trim,
		@Column(name = "vehicle_plate", length = 15) String plate,
		@Column(name = "vehicle_vin", length = 17) String vin) {

	static VehicleSnapshot of(Vehicle vehicle) {
		return new VehicleSnapshot(vehicle.getModelYear(), vehicle.getMake(), vehicle.getModel(), vehicle.getTrim(),
				vehicle.getPlate(), vehicle.getVin());
	}

}
