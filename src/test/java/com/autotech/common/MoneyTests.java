package com.autotech.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyTests {

	@Test
	void wholeDollarsConvertToCents() {
		assertThat(Money.toCents(new BigDecimal("12"))).isEqualTo(1200);
		assertThat(Money.toCents(new BigDecimal("45"))).isEqualTo(4500);
	}

	@Test
	void dollarsWithCentsConvertToCents() {
		assertThat(Money.toCents(new BigDecimal("45.50"))).isEqualTo(4550);
	}

	@Test
	void singleDecimalPlaceConvertsToCents() {
		assertThat(Money.toCents(new BigDecimal("0.5"))).isEqualTo(50);
		assertThat(Money.toCents(new BigDecimal("45.5"))).isEqualTo(4550);
	}

	@Test
	void zeroConvertsToZeroCents() {
		assertThat(Money.toCents(BigDecimal.ZERO)).isZero();
	}

	@Test
	void trailingZerosBeyondTwoPlacesAreAccepted() {
		assertThat(Money.toCents(new BigDecimal("45.500"))).isEqualTo(4550);
	}

	@Test
	void moreThanTwoDecimalPlacesAreRejected() {
		assertThatThrownBy(() -> Money.toCents(new BigDecimal("12.345"))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void amountsTooLargeForALongAreRejectedWithIllegalArgument() {
		assertThatThrownBy(() -> Money.toCents(new BigDecimal("99999999999999999999")))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void nullDollarsAreRejected() {
		assertThatThrownBy(() -> Money.toCents(null)).isInstanceOf(NullPointerException.class);
	}

	@Test
	void centsConvertToDollarsWithTwoDecimalPlaces() {
		assertThat(Money.toDollars(4550)).isEqualTo(new BigDecimal("45.50"));
	}

	@Test
	void zeroCentsConvertToZeroDollarsWithScaleTwo() {
		assertThat(Money.toDollars(0)).isEqualTo(new BigDecimal("0.00"));
	}

	@Test
	void subDollarCentsConvertToDollarsWithLeadingZero() {
		assertThat(Money.toDollars(5)).isEqualTo(new BigDecimal("0.05"));
	}

	@Test
	void dollarsRoundTripThroughCents() {
		assertThat(Money.toCents(Money.toDollars(123456))).isEqualTo(123456);
	}

	@Test
	void formatsZero() {
		assertThat(Money.format(0)).isEqualTo("$0.00");
	}

	@Test
	void formatsCents() {
		assertThat(Money.format(4550)).isEqualTo("$45.50");
	}

	@Test
	void formatsSubDollarAmountsWithLeadingZero() {
		assertThat(Money.format(5)).isEqualTo("$0.05");
	}

	@Test
	void formatsThousandsWithGroupingSeparator() {
		assertThat(Money.format(123456)).isEqualTo("$1,234.56");
	}

	@Test
	void formatsNegativeAmountsWithLeadingMinus() {
		assertThat(Money.format(-500)).isEqualTo("-$5.00");
	}

}
