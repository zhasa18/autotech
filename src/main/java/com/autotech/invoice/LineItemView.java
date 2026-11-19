package com.autotech.invoice;

public record LineItemView(String typeLabel, String description, String quantity, long unitPriceCents,
		long lineTotalCents, String notes) {

}
