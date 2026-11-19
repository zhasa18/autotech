package com.autotech.invoice;

import java.time.LocalDate;
import java.util.List;

/**
 * Read-only snapshot of an invoice for templates. Vehicle fields, odometer, payment
 * method and notes are null when not recorded.
 */
public record InvoiceView(long id, Long invoiceNumber, LocalDate invoiceDate, String customerName, String customerPhone,
		String customerEmail, String customerAddress, Integer vehicleYear, String vehicleMake, String vehicleModel,
		String vehiclePlate, String vehicleVin, Integer odometer, String paymentMethodLabel, String notes,
		List<LineItemView> lineItems, InvoiceTotals totals) {

	public String formattedNumber() {
		return InvoiceNumbers.format(invoiceNumber);
	}

}
