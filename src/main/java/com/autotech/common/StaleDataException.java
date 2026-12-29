package com.autotech.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * A save made from a copy of a record that has since changed. Nothing is written.
 * ApiExceptionHandler answers 409.
 */
public class StaleDataException extends RuntimeException {

	private final String title;

	private StaleDataException(String title, String detail) {
		super(detail);
		this.title = title;
	}

	public static StaleDataException invoice() {
		return new StaleDataException("This invoice was changed by someone else",
				"It changed after you opened it. Reload to see the latest version, then make your change again.");
	}

	public static StaleDataException customer() {
		return new StaleDataException("This customer was changed by someone else",
				"Their details changed after you loaded them. Reload to see the latest version, "
						+ "then make your change again.");
	}

	/** For a conflict found while saving, when it isn't known which record changed. */
	public static StaleDataException concurrentSave() {
		return new StaleDataException("Someone else saved a change at the same time",
				"Your change was not saved. Reload to see the latest version, then make your change again.");
	}

	public static StaleDataException vehicle() {
		return new StaleDataException("This vehicle was changed by someone else",
				"Its details changed after you loaded them. Reload to see the latest version, "
						+ "then make your change again.");
	}

	public ProblemDetail toProblemDetail() {
		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, getMessage());
		problem.setTitle(title);
		return problem;
	}

}
