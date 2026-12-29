package com.autotech.invoice;

/** One line ready for display; {@code quantity} is null for a flat line. */
public record LineItemView(LineItemType type, String typeLabel, String description, String quantity, boolean flat,
		long unitPriceCents, long lineTotalCents, String notes) {

}
