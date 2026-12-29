// Formatting helpers. Money always travels as whole cents; it is only turned into
// dollars for display, the same way Money.format does on the server.

const DOLLARS = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export function formatMoney(cents: number): string {
	const text = '$' + DOLLARS.format(Math.abs(cents) / 100);
	return cents < 0 ? '-' + text : text;
}

/** "2026-03-10" to "Mar 10, 2026", without time zone shifts. */
export function formatDate(isoDate: string): string {
	const [year, month, day] = isoDate.split('-').map(Number);
	return new Date(year, month - 1, day).toLocaleDateString('en-US', {
		month: 'short',
		day: 'numeric',
		year: 'numeric',
	});
}

export function formatMiles(miles: number): string {
	return miles.toLocaleString('en-US');
}

/** A number typed as text, or null when it is blank or not a number. */
export function parseAmount(text: string): number | null {
	const trimmed = text.trim();
	if (trimmed === '' || !/^-?\d*\.?\d*$/.test(trimmed)) {
		return null;
	}
	const value = Number(trimmed);
	return Number.isFinite(value) ? value : null;
}

/**
 * Line total in cents for the live preview on the form. The server recalculates totals
 * exactly when the invoice is saved (InvoiceTotals.lineTotalCents). A flat line ignores
 * the quantity: its price is the whole amount.
 */
export function previewLineTotalCents(quantity: string, unitPrice: string, flat = false): number | null {
	if (flat) {
		const amount = parseAmount(unitPrice);
		return amount === null ? null : Math.round(amount * 100);
	}
	const qty = parseAmount(quantity);
	const price = parseAmount(unitPrice);
	if (qty === null || price === null) {
		return null;
	}
	return Math.round(qty * Math.round(price * 100));
}
