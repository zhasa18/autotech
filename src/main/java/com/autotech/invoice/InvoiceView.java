package com.autotech.invoice;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Read-only snapshot of an invoice, sent to the React app as JSON. Vehicle fields,
 * odometer, payment method and notes are null when not recorded.
 */
public record InvoiceView(long id, Long invoiceNumber, LocalDate invoiceDate, String customerName, String customerPhone,
		String customerEmail, String customerAddress, Integer vehicleYear, String vehicleMake, String vehicleModel,
		String vehicleTrim, String vehiclePlate, String vehicleVin, Integer odometer, String paymentMethodLabel,
		String notes, List<LineItemView> lineItems, InvoiceTotals totals) {

	@JsonProperty
	public String formattedNumber() {
		return InvoiceNumbers.format(invoiceNumber);
	}

}
