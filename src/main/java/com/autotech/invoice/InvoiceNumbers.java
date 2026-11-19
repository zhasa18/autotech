package com.autotech.invoice;

import java.util.Locale;

public final class InvoiceNumbers {

	private InvoiceNumbers() {
	}

	/**
	 * Formats 1001 as "INV-1001" and 7 as "INV-0007"; longer numbers are not truncated.
	 */
	public static String format(long number) {
		return String.format(Locale.ROOT, "INV-%04d", number);
	}

}
