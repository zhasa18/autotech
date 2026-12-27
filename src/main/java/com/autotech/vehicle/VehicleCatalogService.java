package com.autotech.vehicle;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

/**
 * The makes and models offered on the invoice form, and VIN lookup. Makes and models are
 * stored in the app, so only VIN lookup needs the internet.
 */
@Service
public class VehicleCatalogService {

	// Car and light truck makes sold in the US. Kept here because vPIC lists thousands of
	// makes, most of them trailer and equipment builders. Spelled the way they should
	// appear on an invoice; vPIC ignores upper and lower case.
	static final List<String> MAKES = List.of("Acura", "Alfa Romeo", "Aston Martin", "Audi", "Bentley", "BMW", "Buick",
			"Cadillac", "Chevrolet", "Chrysler", "Daewoo", "Dodge", "Eagle", "Ferrari", "Fiat", "Fisker", "Ford",
			"Genesis", "Geo", "GMC", "Honda", "Hummer", "Hyundai", "Infiniti", "Isuzu", "Jaguar", "Jeep", "Kia",
			"Lamborghini", "Land Rover", "Lexus", "Lincoln", "Lotus", "Lucid", "Maserati", "Maybach", "Mazda",
			"McLaren", "Mercedes-Benz", "Mercury", "MINI", "Mitsubishi", "Nissan", "Oldsmobile", "Plymouth", "Polestar",
			"Pontiac", "Porsche", "Ram", "Rivian", "Rolls-Royce", "Saab", "Saturn", "Scion", "Smart", "Subaru",
			"Suzuki", "Tesla", "Toyota", "VinFast", "Volkswagen", "Volvo");

	private static final int FIRST_YEAR_WITH_MODELS = 1996;

	private final VehicleModelRepository modelRepository;

	private final VpicClient vpicClient;

	VehicleCatalogService(VehicleModelRepository modelRepository, VpicClient vpicClient) {
		this.modelRepository = modelRepository;
		this.vpicClient = vpicClient;
	}

	public List<String> makes() {
		return MAKES;
	}

	/**
	 * Models of a listed make from our own database, sorted; empty for any other make.
	 * Without a year, or for a year vPIC has no lists for, returns every model of the
	 * make.
	 */
	public List<String> models(String make, Integer year) {
		var hasYearList = year != null && year >= FIRST_YEAR_WITH_MODELS;
		return listedMake(make)
			.map(listed -> hasYearList ? modelRepository.findNames(listed, year) : modelRepository.findNames(listed))
			.orElse(List.of())
			.stream()
			.sorted(String.CASE_INSENSITIVE_ORDER)
			.toList();
	}

	public VinDetails decodeVin(String vin) {
		var details = vpicClient.decodeVin(vin);
		// vPIC sends makes in capitals; use our spelling where we have one.
		var make = listedMake(details.make()).orElse(details.make());
		return new VinDetails(details.year(), make, details.model(), details.trim());
	}

	private static Optional<String> listedMake(String make) {
		return MAKES.stream().filter(listed -> listed.equalsIgnoreCase(make)).findFirst();
	}

}
