package com.autotech.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.autotech.customer.Customer;
import com.autotech.vehicle.Vehicle;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "invoice")
public class Invoice {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Assigned by Postgres from invoice_number_seq and read back after insert.
	@Generated
	@Column(name = "invoice_number", insertable = false, updatable = false)
	private Long invoiceNumber;

	@Column(name = "invoice_date", nullable = false)
	private LocalDate invoiceDate;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private Customer customer;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "vehicle_id")
	private Vehicle vehicle;

	// Copies of the customer's and vehicle's details, so that later edits to those shared
	// records don't change this invoice. The vehicle one is null without a vehicle.
	@Embedded
	private CustomerSnapshot customerSnapshot;

	@Embedded
	private VehicleSnapshot vehicleSnapshot;

	@Column(name = "odometer")
	private Integer odometer;

	@Enumerated(EnumType.STRING)
	@Column(name = "payment_method", length = 30)
	private PaymentMethod paymentMethod;

	@Column(name = "amount_paid_cents", nullable = false)
	private long amountPaidCents;

	@Column(name = "notes", length = 1000)
	private String notes;

	@Generated
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	@Version
	@Column(name = "version")
	private long version;

	@OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder")
	private final List<LineItem> lineItems = new ArrayList<>();

	protected Invoice() {
	}

	public Invoice(Customer customer, Vehicle vehicle, LocalDate invoiceDate, Integer odometer,
			PaymentMethod paymentMethod, String notes) {
		this.customer = Objects.requireNonNull(customer, "customer");
		this.invoiceDate = Objects.requireNonNull(invoiceDate, "invoiceDate");
		requireValidOdometer(odometer);
		if (vehicle != null && !belongsTo(vehicle, customer)) {
			throw new IllegalArgumentException("Vehicle does not belong to this customer");
		}
		this.vehicle = vehicle;
		this.customerSnapshot = CustomerSnapshot.of(customer);
		this.vehicleSnapshot = vehicle == null ? null : VehicleSnapshot.of(vehicle);
		this.odometer = odometer;
		this.paymentMethod = paymentMethod;
		this.notes = notes;
	}

	// Compares ids because one side may be a lazy proxy; getId() doesn't load it.
	private static boolean belongsTo(Vehicle vehicle, Customer customer) {
		if (vehicle.getCustomer() == customer) {
			return true;
		}
		Long ownerId = vehicle.getCustomer().getId();
		return ownerId != null && ownerId.equals(customer.getId());
	}

	private static void requireValidOdometer(Integer odometer) {
		if (odometer != null && odometer < 0) {
			throw new IllegalArgumentException("Odometer must not be negative");
		}
	}

	public LineItem addLineItem(LineItemType type, String description, BigDecimal quantity, long unitPriceCents) {
		return addLineItem(type, description, quantity, unitPriceCents, null);
	}

	public LineItem addLineItem(LineItemType type, String description, BigDecimal quantity, long unitPriceCents,
			String notes) {
		var item = new LineItem(this, type, description, quantity, unitPriceCents, notes, lineItems.size());
		lineItems.add(item);
		return item;
	}

	public void updateLineItem(LineItem item, LineItemType type, String description, BigDecimal quantity,
			long unitPriceCents, String notes) {
		requireOwned(item);
		item.update(type, description, quantity, unitPriceCents, notes);
	}

	public void removeLineItem(LineItem item) {
		requireOwned(item);
		lineItems.remove(item);
		// Renumber: addLineItem uses size() as the next order, so gaps would duplicate.
		for (int i = 0; i < lineItems.size(); i++) {
			lineItems.get(i).setSortOrder(i);
		}
	}

	// Identity comparison on purpose: LineItem does not override equals.
	private void requireOwned(LineItem item) {
		Objects.requireNonNull(item, "item");
		if (lineItems.stream().noneMatch(owned -> owned == item)) {
			throw new IllegalArgumentException("Line item does not belong to this invoice");
		}
	}

	public void updateDetails(Integer odometer, PaymentMethod paymentMethod, String notes) {
		requireValidOdometer(odometer);
		this.odometer = odometer;
		this.paymentMethod = paymentMethod;
		this.notes = notes;
	}

	public void changeInvoiceDate(LocalDate invoiceDate) {
		this.invoiceDate = Objects.requireNonNull(invoiceDate, "invoiceDate");
	}

	/**
	 * Links the invoice to a customer and copies their current details onto it. Remove or
	 * replace a vehicle that belongs to someone else first.
	 */
	public void changeCustomer(Customer customer) {
		Objects.requireNonNull(customer, "customer");
		if (vehicle != null && !belongsTo(vehicle, customer)) {
			throw new IllegalArgumentException("Vehicle does not belong to this customer");
		}
		this.customer = customer;
		this.customerSnapshot = CustomerSnapshot.of(customer);
	}

	/**
	 * Links the invoice to a vehicle, or none, and copies its current details onto it.
	 */
	public void changeVehicle(Vehicle vehicle) {
		if (vehicle != null && !belongsTo(vehicle, customer)) {
			throw new IllegalArgumentException("Vehicle does not belong to this customer");
		}
		this.vehicle = vehicle;
		this.vehicleSnapshot = vehicle == null ? null : VehicleSnapshot.of(vehicle);
	}

	/**
	 * Sets this invoice's own copy of the details, which may differ from the shared
	 * customer and vehicle records. The vehicle details are null without a vehicle.
	 */
	public void keepDetails(CustomerSnapshot customerDetails, VehicleSnapshot vehicleDetails) {
		Objects.requireNonNull(customerDetails, "customerDetails");
		if ((vehicle == null) != (vehicleDetails == null)) {
			throw new IllegalArgumentException("Vehicle details must match whether there is a vehicle");
		}
		this.customerSnapshot = customerDetails;
		this.vehicleSnapshot = vehicleDetails;
	}

	public void correctAmountPaid(long cents) {
		if (cents < 0) {
			throw new IllegalArgumentException("Amount paid must not be negative");
		}
		amountPaidCents = cents;
	}

	public void recordPayment(long cents) {
		if (cents <= 0) {
			throw new IllegalArgumentException("Payment must be greater than zero");
		}
		amountPaidCents = Math.addExact(amountPaidCents, cents);
	}

	public InvoiceTotals totals() {
		return InvoiceTotals.of(lineItems, amountPaidCents);
	}

	public List<LineItem> getLineItems() {
		return Collections.unmodifiableList(lineItems);
	}

	public Long getId() {
		return id;
	}

	public Long getInvoiceNumber() {
		return invoiceNumber;
	}

	public LocalDate getInvoiceDate() {
		return invoiceDate;
	}

	public Customer getCustomer() {
		return customer;
	}

	public Vehicle getVehicle() {
		return vehicle;
	}

	public CustomerSnapshot getCustomerSnapshot() {
		return customerSnapshot;
	}

	public VehicleSnapshot getVehicleSnapshot() {
		return vehicleSnapshot;
	}

	public Integer getOdometer() {
		return odometer;
	}

	public PaymentMethod getPaymentMethod() {
		return paymentMethod;
	}

	public long getAmountPaidCents() {
		return amountPaidCents;
	}

	public String getNotes() {
		return notes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public long getVersion() {
		return version;
	}

}
