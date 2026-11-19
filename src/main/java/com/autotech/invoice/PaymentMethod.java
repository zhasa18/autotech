package com.autotech.invoice;

public enum PaymentMethod {

	CASH("Cash"), CARD("Card"), CHECK("Check"), OTHER("Other");

	private final String label;

	PaymentMethod(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}

}
