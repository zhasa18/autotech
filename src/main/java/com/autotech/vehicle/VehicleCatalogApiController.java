package com.autotech.vehicle;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

/**
 * Suggestions for the vehicle part of the invoice form. They are only a typing aid: the
 * form accepts any make and model, so it keeps working when the lookup answers 502.
 */
@RestController
@RequestMapping("/api/vehicle-catalog")
class VehicleCatalogApiController {

	private static final Logger log = LoggerFactory.getLogger(VehicleCatalogApiController.class);

	private final VehicleCatalogService catalogService;

	VehicleCatalogApiController(VehicleCatalogService catalogService) {
		this.catalogService = catalogService;
	}

	@GetMapping("/makes")
	List<String> makes() {
		return catalogService.makes();
	}

	@GetMapping("/models")
	List<String> models(@RequestParam("make") String make,
			@RequestParam(name = "year", required = false) @Min(1900) @Max(2100) Integer year) {
		return catalogService.models(make, year);
	}

	@GetMapping("/vins/{vin}")
	VinDetails vin(@PathVariable("vin") @Pattern(regexp = "[A-HJ-NPR-Za-hj-npr-z0-9]{17}") String vin) {
		return catalogService.decodeVin(vin);
	}

	@ExceptionHandler(RestClientException.class)
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	ProblemDetail lookupFailed(RestClientException ex) {
		// The type only: the message can contain the VIN.
		log.warn("Vehicle lookup failed: {}", ex.getClass().getSimpleName());
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "The vehicle lookup is not available.");
	}

}
