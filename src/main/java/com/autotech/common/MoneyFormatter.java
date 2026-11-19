package com.autotech.common;

import org.springframework.stereotype.Component;

// A bean so templates can call ${@money.format(cents)} instead of doing any money logic.
@Component("money")
public class MoneyFormatter {

	public String format(long cents) {
		return Money.format(cents);
	}

}
