package com.autotech.customer;

/**
 * One match of the customer search on the invoice form.
 */
public record CustomerSearchResult(long id, String name, String phone, String email, String address, long vehicleCount,
		long version) {
}
