package com.autotech.customer;

import com.autotech.vehicle.Vehicle;

/**
 * One of a customer's vehicles. {@code description} is null when year, make, model and
 * trim are all unknown.
 */
public record CustomerVehicle(long id, Integer year, String make, String model, String trim, String plate, String vin,
		String description, long version) {

	static CustomerVehicle of(Vehicle vehicle) {
		return new CustomerVehicle(vehicle.getId(), vehicle.getModelYear(), vehicle.getMake(), vehicle.getModel(),
				vehicle.getTrim(), vehicle.getPlate(), vehicle.getVin(),
				Vehicle.describe(vehicle.getModelYear(), vehicle.getMake(), vehicle.getModel(), vehicle.getTrim()),
				vehicle.getVersion());
	}

}
