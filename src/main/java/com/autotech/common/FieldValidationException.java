package com.autotech.common;

/**
 * A form value that only the database can reject, such as the id of a record that does
 * not exist. ApiExceptionHandler reports it on the field like a Bean Validation failure.
 */
public class FieldValidationException extends RuntimeException {

	private final String field;

	public FieldValidationException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}

}
