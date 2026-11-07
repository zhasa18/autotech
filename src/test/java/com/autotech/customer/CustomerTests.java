package com.autotech.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CustomerTests {

	@Test
	void blankNameIsRejected() {
		assertThatThrownBy(() -> new Customer("   ", null, null, null)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void nullNameIsRejected() {
		assertThatThrownBy(() -> new Customer(null, null, null, null)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void validCustomerKeepsItsFields() {
		var customer = new Customer("Jordan Example", "555-0100", "jordan@example.com", "1 Main St");

		assertThat(customer.getName()).isEqualTo("Jordan Example");
		assertThat(customer.getPhone()).isEqualTo("555-0100");
		assertThat(customer.getEmail()).isEqualTo("jordan@example.com");
		assertThat(customer.getAddress()).isEqualTo("1 Main St");
	}

}
