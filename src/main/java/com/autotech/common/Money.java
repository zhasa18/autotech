package com.autotech.common;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;

public final class Money {

	private static final int CENT_DIGITS = 2;

	private Money() {
	}

	public static long toCents(BigDecimal dollars) {
		Objects.requireNonNull(dollars, "dollars");
		// Strip zeros so 45.500 is accepted; a negative scale (100) is harmless here.
		if (dollars.stripTrailingZeros().scale() > CENT_DIGITS) {
			throw new IllegalArgumentException("Amount may have at most " + CENT_DIGITS + " decimal places");
		}
		try {
			return dollars.movePointRight(CENT_DIGITS).longValueExact();
		}
		catch (ArithmeticException ex) {
			throw new IllegalArgumentException("Amount is too large", ex);
		}
	}

	public static BigDecimal toDollars(long cents) {
		return BigDecimal.valueOf(cents, CENT_DIGITS);
	}

	public static String format(long cents) {
		// BigDecimal.abs() instead of Math.abs so Long.MIN_VALUE does not overflow.
		var absolute = BigDecimal.valueOf(cents, CENT_DIGITS).abs();
		// DecimalFormat is not thread-safe, so build one per call.
		var formatter = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
		var text = "$" + formatter.format(absolute);
		return cents < 0 ? "-" + text : text;
	}

}
