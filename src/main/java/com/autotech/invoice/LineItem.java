package com.autotech.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "line_item")
public class LineItem {

	private static final int QUANTITY_SCALE = 2;

	private static final BigDecimal MAX_QUANTITY = new BigDecimal("999999.99");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invoice_id", nullable = false)
	private Invoice invoice;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 10)
	private LineItemType type;

	@Column(name = "description", nullable = false, length = 300)
	private String description;

	// Null for a flat line: unitPriceCents is then the whole amount.
	@Column(name = "quantity", precision = 8, scale = 2)
	private BigDecimal quantity;

	@Column(name = "unit_price_cents", nullable = false)
	private long unitPriceCents;

	@Column(name = "notes", length = 1000)
	private String notes;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	@Generated
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	@Version
	@Column(name = "version")
	private long version;

	protected LineItem() {
	}

	// Package-private so line items can only be created through Invoice.addLineItem.
	LineItem(Invoice invoice, LineItemType type, String description, BigDecimal quantity, long unitPriceCents,
			String notes, int sortOrder) {
		this.invoice = Objects.requireNonNull(invoice, "invoice");
		validate(type, description, quantity, unitPriceCents);
		this.type = type;
		this.description = description;
		this.quantity = quantity;
		this.unitPriceCents = unitPriceCents;
		this.notes = notes;
		this.sortOrder = sortOrder;
	}

	// Validates first, so a failed update leaves the item unchanged.
	void update(LineItemType type, String description, BigDecimal quantity, long unitPriceCents, String notes) {
		validate(type, description, quantity, unitPriceCents);
		this.type = type;
		this.description = description;
		this.quantity = quantity;
		this.unitPriceCents = unitPriceCents;
		this.notes = notes;
	}

	void setSortOrder(int sortOrder) {
		this.sortOrder = sortOrder;
	}

	private static void validate(LineItemType type, String description, BigDecimal quantity, long unitPriceCents) {
		Objects.requireNonNull(type, "type");
		if (description == null || description.isBlank()) {
			throw new IllegalArgumentException("Line item description must not be blank");
		}
		if (quantity != null) {
			validateQuantity(quantity);
		}
		if (unitPriceCents < 0) {
			throw new IllegalArgumentException("Unit price must not be negative");
		}
	}

	private static void validateQuantity(BigDecimal quantity) {
		if (quantity.signum() <= 0) {
			throw new IllegalArgumentException("Quantity must be greater than zero");
		}
		// stripTrailingZeros so 1.50 and 1.5000 are accepted; scale can go negative for
		// 100, which is fine.
		if (quantity.stripTrailingZeros().scale() > QUANTITY_SCALE) {
			throw new IllegalArgumentException("Quantity may have at most " + QUANTITY_SCALE + " decimal places");
		}
		if (quantity.compareTo(MAX_QUANTITY) > 0) {
			throw new IllegalArgumentException("Quantity must not exceed " + MAX_QUANTITY);
		}
	}

	public boolean isFlat() {
		return quantity == null;
	}

	public long lineTotalCents() {
		return InvoiceTotals.lineTotalCents(quantity, unitPriceCents);
	}

	public Long getId() {
		return id;
	}

	public Invoice getInvoice() {
		return invoice;
	}

	public LineItemType getType() {
		return type;
	}

	public String getDescription() {
		return description;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public long getUnitPriceCents() {
		return unitPriceCents;
	}

	public String getNotes() {
		return notes;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public long getVersion() {
		return version;
	}

}
