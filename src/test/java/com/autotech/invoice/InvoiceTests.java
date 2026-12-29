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
		return new Vehicle(owner, 2020, "Honda", "Accord", null, null, null);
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
	void nullQuantityMakesAFlatLine() {
		var item = newInvoice().addLineItem(LineItemType.LABOR, "Body repair", null, 42700);

		assertThat(item.isFlat()).isTrue();
		assertThat(item.getQuantity()).isNull();
		assertThat(item.lineTotalCents()).isEqualTo(42700);
	}

	@Test
	void negativeQuantityIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(LineItemType.PART, "Bolt", new BigDecimal("-1"), 100))
			.isInstanceOf(IllegalArgumentException.class);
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

	@Test
	void addLineItemWithNotesStoresNotes() {
		var item = newInvoice().addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100, "OEM only");

		assertThat(item.getNotes()).isEqualTo("OEM only");
	}

	@Test
	void addLineItemWithoutNotesLeavesNotesNull() {
		var item = newInvoice().addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100);

		assertThat(item.getNotes()).isNull();
	}

	@Test
	void updateLineItemReplacesAllFieldsAndChangesTotals() {
		var invoice = newInvoice();
		var item = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100, "old");

		invoice.updateLineItem(item, LineItemType.LABOR, "Install", new BigDecimal("2.5"), 4000, "new");

		assertThat(item.getType()).isEqualTo(LineItemType.LABOR);
		assertThat(item.getDescription()).isEqualTo("Install");
		assertThat(item.getQuantity()).isEqualByComparingTo(new BigDecimal("2.5"));
		assertThat(item.getUnitPriceCents()).isEqualTo(4000);
		assertThat(item.getNotes()).isEqualTo("new");
		assertThat(invoice.totals().partsCents()).isZero();
		assertThat(invoice.totals().laborCents()).isEqualTo(10000);
	}

	@Test
	void updateLineItemWithBlankDescriptionThrowsAndLeavesItemUnchanged() {
		var invoice = newInvoice();
		var item = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100, "old");

		assertThatThrownBy(() -> invoice.updateLineItem(item, LineItemType.LABOR, " ", BigDecimal.TEN, 500, "new"))
			.isInstanceOf(IllegalArgumentException.class);

		assertItemUnchanged(item);
	}

	@Test
	void updateLineItemWithZeroQuantityThrowsAndLeavesItemUnchanged() {
		var invoice = newInvoice();
		var item = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100, "old");

		assertThatThrownBy(
				() -> invoice.updateLineItem(item, LineItemType.LABOR, "Install", BigDecimal.ZERO, 500, "new"))
			.isInstanceOf(IllegalArgumentException.class);

		assertItemUnchanged(item);
	}

	@Test
	void updateLineItemWithNegativeUnitPriceThrowsAndLeavesItemUnchanged() {
		var invoice = newInvoice();
		var item = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100, "old");

		assertThatThrownBy(() -> invoice.updateLineItem(item, LineItemType.LABOR, "Install", BigDecimal.TEN, -1, "new"))
			.isInstanceOf(IllegalArgumentException.class);

		assertItemUnchanged(item);
	}

	@Test
	void updateLineItemWithNullItemIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.updateLineItem(null, LineItemType.PART, "Nut", BigDecimal.ONE, 100, null))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	void removeLineItemWithNullItemIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.removeLineItem(null)).isInstanceOf(NullPointerException.class);
	}

	@Test
	void updateLineItemAfterItWasRemovedIsRejected() {
		var invoice = newInvoice();
		var item = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100, "old");
		invoice.removeLineItem(item);

		assertThatThrownBy(() -> invoice.updateLineItem(item, LineItemType.PART, "Nut", BigDecimal.ONE, 100, null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Line item does not belong to this invoice");
		assertItemUnchanged(item);
	}

	@Test
	void removingTheOnlyLineItemLeavesEmptyListAndZeroTotal() {
		var invoice = newInvoice();
		var only = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100);

		invoice.removeLineItem(only);

		assertThat(invoice.getLineItems()).isEmpty();
		assertThat(invoice.totals().totalCents()).isZero();
	}

	private static void assertItemUnchanged(LineItem item) {
		assertThat(item.getType()).isEqualTo(LineItemType.PART);
		assertThat(item.getDescription()).isEqualTo("Bolt");
		assertThat(item.getQuantity()).isEqualByComparingTo(BigDecimal.ONE);
		assertThat(item.getUnitPriceCents()).isEqualTo(100);
		assertThat(item.getNotes()).isEqualTo("old");
	}

	@Test
	void updateLineItemFromAnotherInvoiceIsRejected() {
		var other = newInvoice().addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100);
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.updateLineItem(other, LineItemType.PART, "Nut", BigDecimal.ONE, 100, null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Line item does not belong to this invoice");
		assertThat(other.getDescription()).isEqualTo("Bolt");
	}

	@Test
	void removeLineItemRemovesItAndRenumbersSortOrder() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "First", BigDecimal.ONE, 100);
		var middle = invoice.addLineItem(LineItemType.PART, "Second", BigDecimal.ONE, 200);
		invoice.addLineItem(LineItemType.PART, "Third", BigDecimal.ONE, 300);

		invoice.removeLineItem(middle);

		assertThat(invoice.getLineItems()).extracting(LineItem::getDescription).containsExactly("First", "Third");
		assertThat(invoice.getLineItems()).extracting(LineItem::getSortOrder).containsExactly(0, 1);
		assertThat(invoice.totals().totalCents()).isEqualTo(400);
	}

	@Test
	void lineItemAddedAfterRemovalGetsNextSortOrderWithoutDuplicates() {
		var invoice = newInvoice();
		var first = invoice.addLineItem(LineItemType.PART, "First", BigDecimal.ONE, 100);
		invoice.addLineItem(LineItemType.PART, "Second", BigDecimal.ONE, 200);

		invoice.removeLineItem(first);
		invoice.addLineItem(LineItemType.PART, "Third", BigDecimal.ONE, 300);

		assertThat(invoice.getLineItems()).extracting(LineItem::getSortOrder).containsExactly(0, 1);
	}

	@Test
	void removeLineItemFromAnotherInvoiceIsRejected() {
		var other = newInvoice().addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100);
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "Nut", BigDecimal.ONE, 100);

		assertThatThrownBy(() -> invoice.removeLineItem(other)).isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Line item does not belong to this invoice");
		assertThat(invoice.getLineItems()).hasSize(1);
	}

	@Test
	void updateDetailsSetsOdometerPaymentMethodAndNotes() {
		var invoice = newInvoice();

		invoice.updateDetails(54000, PaymentMethod.CASH, "Left keys at desk");

		assertThat(invoice.getOdometer()).isEqualTo(54000);
		assertThat(invoice.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
		assertThat(invoice.getNotes()).isEqualTo("Left keys at desk");
	}

	@Test
	void updateDetailsWithNegativeOdometerThrowsAndKeepsPreviousValues() {
		var invoice = new Invoice(customer("Jordan Example"), null, DATE, 1000, PaymentMethod.CASH, "before");

		assertThatThrownBy(() -> invoice.updateDetails(-1, PaymentMethod.CARD, "after"))
			.isInstanceOf(IllegalArgumentException.class);

		assertThat(invoice.getOdometer()).isEqualTo(1000);
		assertThat(invoice.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
		assertThat(invoice.getNotes()).isEqualTo("before");
	}

	@Test
	void updateDetailsWithNullsClearsValues() {
		var invoice = new Invoice(customer("Jordan Example"), null, DATE, 1000, PaymentMethod.CASH, "before");

		invoice.updateDetails(null, null, null);

		assertThat(invoice.getOdometer()).isNull();
		assertThat(invoice.getPaymentMethod()).isNull();
		assertThat(invoice.getNotes()).isNull();
	}

	@Test
	void correctAmountPaidOverwritesPreviousPayments() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "Bumper", BigDecimal.ONE, 1000);
		invoice.recordPayment(1000);

		invoice.correctAmountPaid(400);

		assertThat(invoice.getAmountPaidCents()).isEqualTo(400);
		assertThat(invoice.totals().balanceCents()).isEqualTo(600);
	}

	@Test
	void correctAmountPaidAllowsZero() {
		var invoice = newInvoice();
		invoice.recordPayment(1000);

		invoice.correctAmountPaid(0);

		assertThat(invoice.getAmountPaidCents()).isZero();
	}

	@Test
	void correctAmountPaidRejectsNegative() {
		var invoice = newInvoice();
		invoice.recordPayment(1000);

		assertThatThrownBy(() -> invoice.correctAmountPaid(-1)).isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Amount paid must not be negative");
		assertThat(invoice.getAmountPaidCents()).isEqualTo(1000);
	}

	@Test
	void changeInvoiceDateReplacesTheDate() {
		var invoice = newInvoice();

		invoice.changeInvoiceDate(LocalDate.of(2026, 2, 1));

		assertThat(invoice.getInvoiceDate()).isEqualTo(LocalDate.of(2026, 2, 1));
	}

	@Test
	void changeInvoiceDateRejectsNullAndKeepsTheOldDate() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.changeInvoiceDate(null)).isInstanceOf(NullPointerException.class);
		assertThat(invoice.getInvoiceDate()).isEqualTo(DATE);
	}

	@Test
	void changeVehicleAttachesAVehicleOwnedByTheInvoiceCustomer() {
		var customer = customer("Jordan Example");
		var invoice = new Invoice(customer, null, DATE, null, null, null);
		var vehicle = vehicleOf(customer);

		invoice.changeVehicle(vehicle);

		assertThat(invoice.getVehicle()).isSameAs(vehicle);
	}

	@Test
	void changeVehicleWithNullDetachesTheVehicle() {
		var customer = customer("Jordan Example");
		var invoice = new Invoice(customer, vehicleOf(customer), DATE, null, null, null);

		invoice.changeVehicle(null);

		assertThat(invoice.getVehicle()).isNull();
	}

	@Test
	void changeVehicleRejectsAVehicleOwnedByAnotherCustomerAndKeepsTheOldOne() {
		var customer = customer("Jordan Example");
		var original = vehicleOf(customer);
		var invoice = new Invoice(customer, original, DATE, null, null, null);
		var foreign = vehicleOf(customer("Casey Sample"));

		assertThatThrownBy(() -> invoice.changeVehicle(foreign)).isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Vehicle does not belong to this customer");
		assertThat(invoice.getVehicle()).isSameAs(original);
	}

}
