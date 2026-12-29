package com.autotech.common;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Turns bad request bodies into a 400 problem detail with an {@code errors} map from
 * field path (for example {@code lineItems[0].unitPrice}) to a message the React form
 * shows next to that field, and stale saves into a 409 problem detail.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	static final String INVALID_TITLE = "Please fix the highlighted fields.";

	private final MessageSource messageSource;

	ApiExceptionHandler(MessageSource messageSource) {
		this.messageSource = messageSource;
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		var errors = new LinkedHashMap<String, String>();
		// Keep the first message per field so the form shows one error at a time.
		ex.getBindingResult()
			.getFieldErrors()
			.forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
		return ResponseEntity.badRequest().body(validationProblem(errors));
	}

	@ExceptionHandler(FieldValidationException.class)
	ResponseEntity<ProblemDetail> handleFieldValidation(FieldValidationException ex) {
		return ResponseEntity.badRequest().body(validationProblem(Map.of(ex.getField(), ex.getMessage())));
	}

	@ExceptionHandler(StaleDataException.class)
	ResponseEntity<ProblemDetail> handleStaleData(StaleDataException ex) {
		return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.toProblemDetail());
	}

	// A value of the wrong type (such as "abc" for a price) fails while reading the JSON,
	// before validation runs. Report it against the field it came from.
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (ex.getCause() instanceof MismatchedInputException mismatch && !mismatch.getPath().isEmpty()) {
			var path = fieldPath(mismatch);
			var message = typeMismatchMessage(mismatch.getTargetType());
			return ResponseEntity.badRequest().body(validationProblem(Map.of(path, message)));
		}
		return ResponseEntity.badRequest()
			.body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request body could not be read."));
	}

	private static ProblemDetail validationProblem(Map<String, String> errors) {
		var problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problem.setTitle(INVALID_TITLE);
		problem.setProperty("errors", errors);
		return problem;
	}

	// Builds "lineItems[0].unitPrice" from Jackson's path of property names and indexes.
	private static String fieldPath(MismatchedInputException ex) {
		var path = new StringBuilder();
		for (var reference : ex.getPath()) {
			if (reference.getPropertyName() != null) {
				if (!path.isEmpty()) {
					path.append('.');
				}
				path.append(reference.getPropertyName());
			}
			else if (reference.getIndex() >= 0) {
				path.append('[').append(reference.getIndex()).append(']');
			}
		}
		return path.toString();
	}

	// Messages live in messages.properties as typeMismatch.<class name>.
	private String typeMismatchMessage(Class<?> targetType) {
		var code = (targetType != null) ? "typeMismatch." + targetType.getName() : "typeMismatch";
		return messageSource.getMessage(code, null, "Enter a valid value", Locale.US);
	}

}
