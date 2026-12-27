package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class InvoiceNumbersTests {

	@Test
	void numberOfFourDigitsIsPrefixedOnly() {
		assertThat(InvoiceNumbers.format(1001)).isEqualTo("INV-1001");
	}

	@Test
	void shortNumbersArePaddedToFourDigits() {
		assertThat(InvoiceNumbers.format(7)).isEqualTo("INV-0007");
	}

	@Test
	void numbersLongerThanFourDigitsAreNotTruncated() {
		assertThat(InvoiceNumbers.format(12345)).isEqualTo("INV-12345");
	}

	@Test
	void invoiceViewExposesTheFormattedNumber() {
		var view = new InvoiceView(1, 7L, LocalDate.of(2026, 3, 10), "Jordan Example", null, null, null, null, null,
				null, null, null, null, null, null, null, List.of(), new InvoiceTotals(0, 0, 0, 0, 0));

		assertThat(view.formattedNumber()).isEqualTo("INV-0007");
	}

}
