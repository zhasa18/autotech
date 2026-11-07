package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.autotech.customer.Customer;
import com.autotech.vehicle.Vehicle;
import org.junit.jupiter.api.Test;

class InvoiceTests {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 15);

	private static Customer customer(String name) {
		return new Customer(name, null, null, null);
	}

	private static Vehicle vehicleOf(Customer owner) {
		return new Vehicle(owner, 2020, "Honda", "Accord", null, null);
	}

	private static Invoice newInvoice() {
		return new Invoice(customer("Jordan Example"), null, DATE, null, null, null);
	}

	@Test
	void nullCustomerIsRejected() {
		assertThatThrownBy(() -> new Invoice(null, null, DATE, null, null, null))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	void nullInvoiceDateIsRejected() {
		var customer = customer("Jordan Example");

		assertThatThrownBy(() -> new Invoice(customer, null, null, null, null, null))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	void negativeOdometerIsRejected() {
		var customer = customer("Jordan Example");

		assertThatThrownBy(() -> new Invoice(customer, null, DATE, -1, null, null))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void zeroOdometerIsAccepted() {
		var invoice = new Invoice(customer("Jordan Example"), null, DATE, 0, null, null);

		assertThat(invoice.getOdometer()).isZero();
	}

	@Test
	void vehicleOwnedByDifferentCustomerIsRejected() {
		var customer = customer("Jordan Example");
		var vehicle = vehicleOf(customer("Casey Sample"));

		assertThatThrownBy(() -> new Invoice(customer, vehicle, DATE, null, null, null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Vehicle does not belong to this customer");
	}

	@Test
	void vehicleOwnedByTheSameCustomerIsAccepted() {
		var customer = customer("Jordan Example");
		var vehicle = vehicleOf(customer);

		var invoice = new Invoice(customer, vehicle, DATE, null, null, null);

		assertThat(invoice.getVehicle()).isSameAs(vehicle);
	}

	@Test
	void nullVehicleIsAccepted() {
		assertThat(newInvoice().getVehicle()).isNull();
	}

	@Test
	void nullLineItemTypeIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(null, "Bolt", BigDecimal.ONE, 100))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	void quantityAboveColumnMaximumIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(LineItemType.PART, "Bolt", new BigDecimal("1000000"), 100))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void quantityAtColumnMaximumIsAccepted() {
		var invoice = newInvoice();

		assertThatCode(() -> invoice.addLineItem(LineItemType.PART, "Bolt", new BigDecimal("999999.99"), 1))
			.doesNotThrowAnyException();
	}

	@Test
	void overpaymentYieldsNegativeBalance() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "Bumper", BigDecimal.ONE, 1000);
		invoice.recordPayment(1500);

		assertThat(invoice.totals().balanceCents()).isEqualTo(-500);
	}

	@Test
	void paymentOverflowThrowsArithmeticException() {
		var invoice = newInvoice();
		invoice.recordPayment(Long.MAX_VALUE);

		assertThatThrownBy(() -> invoice.recordPayment(1)).isInstanceOf(ArithmeticException.class);
	}

}
