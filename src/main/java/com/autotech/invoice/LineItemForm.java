package com.autotech.invoice;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * One row of the invoice form. {@code unitPrice} is dollars exactly as typed; the service
 * converts it to cents.
 * <p>
 * This is a mutable class rather than a record: with setter binding a value that fails
 * type conversion is left null and reported as a field error, whereas a record cannot be
 * constructed at all when one argument fails to convert.
 */
@QuantityUnlessFlat
public class LineItemForm {

	@NotNull
	private LineItemType type;

	@NotBlank
	@Size(max = 300)
	private String description;

	private boolean flat;

	@Positive
	@Digits(integer = 4, fraction = 2, message = "Enter at most 2 decimal places, up to 9999.99")
	private BigDecimal quantity;

	@NotNull
	@PositiveOrZero
	@Digits(integer = 6, fraction = 2, message = "Enter a price up to 999999.99 with at most 2 decimal places")
	private BigDecimal unitPrice;

	@Size(max = 1000)
	private String notes;

	public LineItemForm() {
	}

	public static LineItemForm blank(LineItemType type) {
		var line = new LineItemForm();
		line.setType(type);
		line.setDescription("");
		line.setQuantity(BigDecimal.ONE);
		line.setNotes("");
		return line;
	}

	public LineItemType getType() {
		return type;
	}

	public void setType(LineItemType type) {
		this.type = type;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public boolean isFlat() {
		return flat;
	}

	public void setFlat(boolean flat) {
		this.flat = flat;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public void setQuantity(BigDecimal quantity) {
		this.quantity = quantity;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public void setUnitPrice(BigDecimal unitPrice) {
		this.unitPrice = unitPrice;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

}
