package com.autotech.vehicle;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls vPIC, the free US government (NHTSA) vehicle database. No API key is needed. See
 * https://vpic.nhtsa.dot.gov/api/. Failures throw RestClientException.
 */
@Component
class VpicClient {

	// Asking by type leaves out motorcycles, trailers and buses. vPIC matches part of the
	// type name, and SUVs and minivans are "Multipurpose Passenger Vehicle (MPV)".
	private static final List<String> VEHICLE_TYPES = List.of("car", "truck", "mpv");

	// vPIC only filters by model year after 1995.
	private static final int FIRST_YEAR_WITH_MODELS = 1996;

	private static final String WRONG_CHECK_DIGIT = "1";

	private final RestClient restClient;

	VpicClient(RestClient.Builder builder, @Value("${autotech.vpic.base-url}") String baseUrl) {
		this.restClient = builder.baseUrl(baseUrl).build();
	}

	/**
	 * Model names for a make, sorted. Without a year, or for a year vPIC can't filter by,
	 * returns every model the make has sold.
	 */
	@Cacheable(cacheNames = "vehicle-models", unless = "#result.isEmpty()")
	public List<String> findModels(String make, Integer year) {
		return VEHICLE_TYPES.stream()
			.flatMap(type -> fetchModels(make, year, type))
			.distinct()
			.sorted(String.CASE_INSENSITIVE_ORDER)
			.toList();
	}

	private Stream<String> fetchModels(String make, Integer year, String type) {
		var request = restClient.get();
		var response = ((year != null && year >= FIRST_YEAR_WITH_MODELS)
				? request.uri(
						"/vehicles/GetModelsForMakeYear/make/{make}/modelyear/{year}/vehicletype/{type}?format=json",
						make, year, type)
				: request.uri("/vehicles/GetModelsForMakeYear/make/{make}/vehicletype/{type}?format=json", make, type))
			.retrieve()
			.body(ModelsResponse.class);
		if (response == null || response.results() == null) {
			return Stream.empty();
		}
		return response.results()
			.stream()
			// vPIC also returns makes whose name only contains the one asked for.
			.filter(model -> make.equalsIgnoreCase(model.make()))
			.map(VpicModel::name);
	}

	public VinDetails decodeVin(String vin) {
		var response = restClient.get()
			.uri("/vehicles/DecodeVinValues/{vin}?format=json", vin)
			.retrieve()
			.body(VinResponse.class);
		if (response == null || response.results() == null || response.results().isEmpty()) {
			return VinDetails.UNKNOWN;
		}
		var result = response.results().getFirst();
		// A wrong check digit means the VIN was probably mistyped, so don't trust the
		// rest.
		if (result.hasError(WRONG_CHECK_DIGIT)) {
			return VinDetails.UNKNOWN;
		}
		return result.toDetails();
	}

	private record ModelsResponse(@JsonProperty("Results") List<VpicModel> results) {
	}

	private record VpicModel(@JsonProperty("Make_Name") String make, @JsonProperty("Model_Name") String name) {
	}

	private record VinResponse(@JsonProperty("Results") List<VpicVin> results) {
	}

	// vPIC sends every value as text, and "" when it doesn't know. ErrorCode can hold
	// several codes, such as "1,14".
	private record VpicVin(@JsonProperty("ModelYear") String year, @JsonProperty("Make") String make,
			@JsonProperty("Model") String model, @JsonProperty("Trim") String trim,
			@JsonProperty("ErrorCode") String errorCode) {

		boolean hasError(String code) {
			return errorCode != null && Arrays.stream(errorCode.split(",")).map(String::trim).anyMatch(code::equals);
		}

		VinDetails toDetails() {
			var yearText = blankToNull(year);
			return new VinDetails(yearText == null ? null : Integer.valueOf(yearText), blankToNull(make),
					blankToNull(model), blankToNull(trim));
		}

		private static String blankToNull(String value) {
			return value == null || value.isBlank() ? null : value.trim();
		}

	}

}
