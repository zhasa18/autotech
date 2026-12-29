package com.autotech.invoice;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * A line needs a quantity unless it is flat. A class-level constraint because it reads
 * two fields; the error is reported on {@code quantity} so the form shows it on that
 * input.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = QuantityUnlessFlat.Validator.class)
@interface QuantityUnlessFlat {

	String message() default "Enter a quantity";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<QuantityUnlessFlat, LineItemForm> {

		@Override
		public boolean isValid(LineItemForm line, ConstraintValidatorContext context) {
			if (line == null || line.isFlat() || line.getQuantity() != null) {
				return true;
			}
			context.disableDefaultConstraintViolation();
			context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
				.addPropertyNode("quantity")
				.addConstraintViolation();
			return false;
		}

	}

}
