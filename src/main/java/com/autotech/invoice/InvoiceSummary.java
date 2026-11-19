package com.autotech.invoice;

import java.time.LocalDate;

/**
 * One row of the invoice list. {@code vehicleDescription} is null when no vehicle is
 * recorded.
 */
public record InvoiceSummary(long id, String formattedNumber, LocalDate invoiceDate, String customerName,
		String vehicleDescription, long totalCents, long balanceCents) {
}
