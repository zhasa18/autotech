package com.autotech.customer;

import java.util.List;

import com.autotech.vehicle.VehicleRepository;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * JSON API behind the customer and vehicle pickers on the invoice form.
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerApiController {

	static final int SEARCH_LIMIT = 10;

	// The longest column searched (email). A longer query can't match, so it is cut here
	// rather than sent to the database.
	static final int MAX_QUERY_LENGTH = 254;

	private final CustomerRepository customerRepository;

	private final VehicleRepository vehicleRepository;

	public CustomerApiController(CustomerRepository customerRepository, VehicleRepository vehicleRepository) {
		this.customerRepository = customerRepository;
		this.vehicleRepository = vehicleRepository;
	}

	@ExceptionHandler(CustomerNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ProblemDetail customerNotFound(CustomerNotFoundException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@GetMapping
	List<CustomerSearchResult> search(@RequestParam(name = "q", defaultValue = "") String query) {
		var text = query.strip();
		if (text.length() > MAX_QUERY_LENGTH) {
			text = text.substring(0, MAX_QUERY_LENGTH).strip();
		}
		if (text.isEmpty()) {
			return List.of();
		}
		// Digits are compared on their own only for a query without letters, so
		// "5125550187" finds "(512) 555-0187", but an email address with a number in
		// it matches no phones.
		var digits = text.chars().anyMatch(Character::isLetter) ? "" : text.replaceAll("[^0-9]", "");
		return customerRepository.search("%" + escapeLike(text) + "%", digits, Limit.of(SEARCH_LIMIT));
	}

	@GetMapping("/{id}/vehicles")
	List<CustomerVehicle> vehicles(@PathVariable long id) {
		if (!customerRepository.existsById(id)) {
			throw new CustomerNotFoundException(id);
		}
		return vehicleRepository.findByCustomerIdOrderById(id).stream().map(CustomerVehicle::of).toList();
	}

	// So that % and _ typed into the search box are matched as themselves.
	private static String escapeLike(String text) {
		return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}

}
