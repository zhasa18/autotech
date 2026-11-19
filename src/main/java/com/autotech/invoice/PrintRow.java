package com.autotech.invoice;

/**
 * One numbered row on a printed page; {@code item} is null for blank padding rows.
 */
public record PrintRow(int number, LineItemView item) {

	public boolean blank() {
		return item == null;
	}

}
