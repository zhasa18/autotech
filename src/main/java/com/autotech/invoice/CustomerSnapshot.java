package com.autotech.invoice;

import com.autotech.customer.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * The customer's details as they were when the invoice was last saved.
 */
@Embeddable
public record CustomerSnapshot(@Column(name = "customer_name", nullable = false, length = 200) String name,
		@Column(name = "customer_phone", length = 30) String phone,
		@Column(name = "customer_email", length = 254) String email,
		@Column(name = "customer_address", length = 300) String address) {

	static CustomerSnapshot of(Customer customer) {
		return new CustomerSnapshot(customer.getName(), customer.getPhone(), customer.getEmail(),
				customer.getAddress());
	}

}
