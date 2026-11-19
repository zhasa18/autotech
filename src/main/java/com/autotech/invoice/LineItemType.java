package com.autotech.invoice;

public enum LineItemType {

	PART("Part"), LABOR("Labor");

	private final String label;

	LineItemType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}

}
