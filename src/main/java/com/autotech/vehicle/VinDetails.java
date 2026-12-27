package com.autotech.vehicle;

/**
 * What a VIN says about a car. Any field is null when the lookup doesn't know it; trim in
 * particular is often missing.
 */
public record VinDetails(Integer year, String make, String model, String trim) {

	static final VinDetails UNKNOWN = new VinDetails(null, null, null, null);

}
