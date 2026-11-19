package com.autotech.invoice;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class InvoiceNotFoundException extends RuntimeException {

	public InvoiceNotFoundException(long id) {
		super("Invoice " + id + " not found");
	}

}
