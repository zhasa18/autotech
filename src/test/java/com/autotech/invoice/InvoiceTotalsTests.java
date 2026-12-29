package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.autotech.customer.Customer;
import org.junit.jupiter.api.Test;

class InvoiceTotalsTests {

	private static Invoice newInvoice() {
		return new Invoice(new Customer("Jordan Example", null, null, null), null, LocalDate.of(2026, 1, 15), null,
				null, null);
	}

	@Test
	void emptyInvoiceHasZeroTotalsAndBalance() {
		var totals = newInvoice().totals();

		assertThat(totals).isEqualTo(new InvoiceTotals(0, 0, 0, 0, 0));
	}

	@Test
	void partsOnlySumsIntoPartsCents() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "Bumper", new BigDecimal("2"), 4599);
		invoice.addLineItem(LineItemType.PART, "Clips", new BigDecimal("10"), 125);

		var totals = invoice.totals();

		assertThat(totals.partsCents()).isEqualTo(10448);
		assertThat(totals.laborCents()).isZero();
		assertThat(totals.totalCents()).isEqualTo(10448);
		assertThat(totals.balanceCents()).isEqualTo(10448);
	}

	@Test
	void laborOnlySumsIntoLaborCents() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.LABOR, "Paint", new BigDecimal("3"), 6000);

		var totals = invoice.totals();

		assertThat(totals.partsCents()).isZero();
		assertThat(totals.laborCents()).isEqualTo(18000);
		assertThat(totals.totalCents()).isEqualTo(18000);
	}

	@Test
	void flatLaborLineCountsItsPriceAsLabor() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.LABOR, "Body repair", null, 42700);

		var totals = invoice.totals();

		assertThat(totals.partsCents()).isZero();
		assertThat(totals.laborCents()).isEqualTo(42700);
		assertThat(totals.totalCents()).isEqualTo(42700);
	}

	@Test
	void flatPartLineCountsItsPriceAsParts() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "Trim kit", null, 3500);

		var totals = invoice.totals();

		assertThat(totals.partsCents()).isEqualTo(3500);
		assertThat(totals.laborCents()).isZero();
	}

	@Test
	void flatAndHourlyLinesAddTogether() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.LABOR, "Body repair", null, 42700);
		invoice.addLineItem(LineItemType.LABOR, "Body work", new BigDecimal("1.5"), 8533);
		invoice.addLineItem(LineItemType.PART, "Trim kit", null, 3500);
		invoice.addLineItem(LineItemType.PART, "Bumper", new BigDecimal("2"), 4599);

		var totals = invoice.totals();

		assertThat(totals.partsCents()).isEqualTo(12698);
		assertThat(totals.laborCents()).isEqualTo(55500);
		assertThat(totals.totalCents()).isEqualTo(68198);
	}

	@Test
	void flatLineTotalIsTheUnitPrice() {
		assertThat(InvoiceTotals.lineTotalCents(null, 42700)).isEqualTo(42700);
	}

	@Test
	void balanceIsTotalMinusAmountPaid() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "Bumper", new BigDecimal("2"), 4599);
		invoice.addLineItem(LineItemType.LABOR, "Body work", new BigDecimal("1.5"), 8533);
		invoice.recordPayment(5000);

		var totals = invoice.totals();

		assertThat(totals.partsCents()).isEqualTo(9198);
		assertThat(totals.laborCents()).isEqualTo(12800);
		assertThat(totals.totalCents()).isEqualTo(21998);
		assertThat(totals.amountPaidCents()).isEqualTo(5000);
		assertThat(totals.balanceCents()).isEqualTo(16998);
	}

	@Test
	void fractionalHoursAreRoundedToWholeCents() {
		assertThat(InvoiceTotals.lineTotalCents(new BigDecimal("1.5"), 8533)).isEqualTo(12800);

		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.LABOR, "Body work", new BigDecimal("1.5"), 8533);
		assertThat(invoice.totals().laborCents()).isEqualTo(12800);
	}

	@Test
	void lineTotalRoundsDownBelowHalfCent() {
		assertThat(InvoiceTotals.lineTotalCents(new BigDecimal("0.33"), 100)).isEqualTo(33);
		assertThat(InvoiceTotals.lineTotalCents(new BigDecimal("0.33"), 101)).isEqualTo(33);
	}

	@Test
	void lineTotalRoundsHalfCentUp() {
		assertThat(InvoiceTotals.lineTotalCents(new BigDecimal("0.25"), 2)).isEqualTo(1);
	}

	@Test
	void eachLineIsRoundedOnItsOwnBeforeSumming() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.LABOR, "A", new BigDecimal("0.25"), 2);
		invoice.addLineItem(LineItemType.LABOR, "B", new BigDecimal("0.25"), 2);

		assertThat(invoice.totals().totalCents()).isEqualTo(2);
	}

	@Test
	void paymentsAccumulate() {
		var invoice = newInvoice();
		invoice.recordPayment(1000);
		invoice.recordPayment(2500);

		assertThat(invoice.getAmountPaidCents()).isEqualTo(3500);
		assertThat(invoice.totals().amountPaidCents()).isEqualTo(3500);
	}

	@Test
	void zeroPaymentIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.recordPayment(0)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void negativePaymentIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.recordPayment(-1)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void zeroQuantityIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ZERO, 100))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void negativeUnitPriceIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, -1))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void blankDescriptionIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(LineItemType.PART, "   ", BigDecimal.ONE, 100))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void quantityWithThreeDecimalPlacesIsRejected() {
		var invoice = newInvoice();

		assertThatThrownBy(() -> invoice.addLineItem(LineItemType.PART, "Bolt", new BigDecimal("1.005"), 100))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void lineItemsListCannotBeModifiedDirectly() {
		var invoice = newInvoice();
		var item = invoice.addLineItem(LineItemType.PART, "Bolt", BigDecimal.ONE, 100);

		assertThatThrownBy(() -> invoice.getLineItems().add(item)).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void sortOrderFollowsInsertionOrder() {
		var invoice = newInvoice();
		invoice.addLineItem(LineItemType.PART, "First", BigDecimal.ONE, 100);
		invoice.addLineItem(LineItemType.LABOR, "Second", BigDecimal.ONE, 100);
		invoice.addLineItem(LineItemType.PART, "Third", BigDecimal.ONE, 100);

		assertThat(invoice.getLineItems()).extracting(LineItem::getSortOrder).containsExactly(0, 1, 2);
	}

}
