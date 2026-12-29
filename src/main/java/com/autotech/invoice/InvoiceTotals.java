package com.autotech.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public record InvoiceTotals(long partsCents, long laborCents, long totalCents, long amountPaidCents,
		long balanceCents) {

	public static InvoiceTotals of(List<LineItem> lineItems, long amountPaidCents) {
		long parts = 0;
		long labor = 0;
		for (LineItem item : lineItems) {
			long lineTotal = item.lineTotalCents();
			// "case null" makes this an enhanced switch, which javac requires to be
			// exhaustive, so adding a LineItemType constant breaks the build here.
			switch (item.getType()) {
				case null -> throw new IllegalStateException("Line item has no type");
				case PART -> parts = Math.addExact(parts, lineTotal);
				case LABOR -> labor = Math.addExact(labor, lineTotal);
			}
		}
		long total = Math.addExact(parts, labor);
		return new InvoiceTotals(parts, labor, total, amountPaidCents, Math.subtractExact(total, amountPaidCents));
	}

	// The only place money is rounded; each line is rounded on its own so printed lines
	// always sum to the total.
	public static long lineTotalCents(BigDecimal quantity, long unitPriceCents) {
		// A flat line has no quantity; its price is the whole amount.
		if (quantity == null) {
			return unitPriceCents;
		}
		return quantity.multiply(BigDecimal.valueOf(unitPriceCents)).setScale(0, RoundingMode.HALF_UP).longValueExact();
	}

}
