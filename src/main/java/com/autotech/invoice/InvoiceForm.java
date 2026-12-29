package com.autotech.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * The invoice as the React form sends and receives it (JSON body of POST and PUT
 * /api/invoices). Validated with Bean Validation; failures go back to the form as
 * per-field errors.
 */
public class InvoiceForm {

	// The saved customer and vehicle picked on the form; null means a new one.
	private Long customerId;

	private Long vehicleId;

	// The versions of the invoice and of the picked records as the form loaded them, so
	// that saving a stale form is rejected. The invoice's is null for a new one.
	private Long version;

	private Long customerVersion;

	private Long vehicleVersion;

	@NotBlank
	@Size(max = 200)
	private String customerName;

	@Size(max = 30)
	private String customerPhone;

	@Email
	@Size(max = 254)
	private String customerEmail;

	@Size(max = 300)
	private String customerAddress;

	@Min(1900)
	@Max(2100)
	private Integer vehicleYear;

	@Size(max = 50)
	private String vehicleMake;

	@Size(max = 50)
	private String vehicleModel;

	@Size(max = 50)
	private String vehicleTrim;

	@Size(max = 15)
	private String vehiclePlate;

	@Pattern(regexp = "^$|^[A-HJ-NPR-Z0-9]{17}$", flags = Pattern.Flag.CASE_INSENSITIVE,
			message = "VIN must be 17 letters/digits (no I, O or Q)")
	private String vehicleVin;

	@NotNull
	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	private LocalDate invoiceDate;

	@PositiveOrZero
	private Integer odometer;

	private PaymentMethod paymentMethod;

	@PositiveOrZero
	@Digits(integer = 7, fraction = 2, message = "Enter an amount up to 9999999.99 with at most 2 decimal places")
	private BigDecimal amountPaid;

	@Size(max = 1000)
	private String notes;

	// Each element is validated, and a null element is an error rather than a crash.
	@NotEmpty(message = "Add at least one line item")
	@Size(max = 100, message = "An invoice can have at most 100 line items")
	private List<@NotNull(message = "Remove the empty line") @Valid LineItemForm> lineItems = new ArrayList<>();

	public InvoiceForm() {
	}

	public static InvoiceForm blank(LocalDate today) {
		var form = new InvoiceForm();
		form.setCustomerName("");
		form.setCustomerPhone("");
		form.setCustomerEmail("");
		form.setCustomerAddress("");
		form.setVehicleMake("");
		form.setVehicleModel("");
		form.setVehicleTrim("");
		form.setVehiclePlate("");
		form.setVehicleVin("");
		form.setInvoiceDate(today);
		form.setNotes("");
		form.addLine(LineItemType.LABOR);
		return form;
	}

	public void addLine(LineItemType type) {
		lineItems.add(LineItemForm.blank(type));
	}

	public Long getCustomerId() {
		return customerId;
	}

	public void setCustomerId(Long customerId) {
		this.customerId = customerId;
	}

	public Long getVehicleId() {
		return vehicleId;
	}

	public void setVehicleId(Long vehicleId) {
		this.vehicleId = vehicleId;
	}

	public Long getVersion() {
		return version;
	}

	public void setVersion(Long version) {
		this.version = version;
	}

	public Long getCustomerVersion() {
		return customerVersion;
	}

	public void setCustomerVersion(Long customerVersion) {
		this.customerVersion = customerVersion;
	}

	public Long getVehicleVersion() {
		return vehicleVersion;
	}

	public void setVehicleVersion(Long vehicleVersion) {
		this.vehicleVersion = vehicleVersion;
	}

	public String getCustomerName() {
		return customerName;
	}

	public void setCustomerName(String customerName) {
		this.customerName = customerName;
	}

	public String getCustomerPhone() {
		return customerPhone;
	}

	public void setCustomerPhone(String customerPhone) {
		this.customerPhone = customerPhone;
	}

	public String getCustomerEmail() {
		return customerEmail;
	}

	public void setCustomerEmail(String customerEmail) {
		this.customerEmail = customerEmail;
	}

	public String getCustomerAddress() {
		return customerAddress;
	}

	public void setCustomerAddress(String customerAddress) {
		this.customerAddress = customerAddress;
	}

	public Integer getVehicleYear() {
		return vehicleYear;
	}

	public void setVehicleYear(Integer vehicleYear) {
		this.vehicleYear = vehicleYear;
	}

	public String getVehicleMake() {
		return vehicleMake;
	}

	public void setVehicleMake(String vehicleMake) {
		this.vehicleMake = vehicleMake;
	}

	public String getVehicleModel() {
		return vehicleModel;
	}

	public void setVehicleModel(String vehicleModel) {
		this.vehicleModel = vehicleModel;
	}

	public String getVehicleTrim() {
		return vehicleTrim;
	}

	public void setVehicleTrim(String vehicleTrim) {
		this.vehicleTrim = vehicleTrim;
	}

	public String getVehiclePlate() {
		return vehiclePlate;
	}

	public void setVehiclePlate(String vehiclePlate) {
		this.vehiclePlate = vehiclePlate;
	}

	public String getVehicleVin() {
		return vehicleVin;
	}

	public void setVehicleVin(String vehicleVin) {
		this.vehicleVin = vehicleVin;
	}

	public LocalDate getInvoiceDate() {
		return invoiceDate;
	}

	public void setInvoiceDate(LocalDate invoiceDate) {
		this.invoiceDate = invoiceDate;
	}

	public Integer getOdometer() {
		return odometer;
	}

	public void setOdometer(Integer odometer) {
		this.odometer = odometer;
	}

	public PaymentMethod getPaymentMethod() {
		return paymentMethod;
	}

	public void setPaymentMethod(PaymentMethod paymentMethod) {
		this.paymentMethod = paymentMethod;
	}

	public BigDecimal getAmountPaid() {
		return amountPaid;
	}

	public void setAmountPaid(BigDecimal amountPaid) {
		this.amountPaid = amountPaid;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public List<LineItemForm> getLineItems() {
		return lineItems;
	}

	public void setLineItems(List<LineItemForm> lineItems) {
		this.lineItems = lineItems == null ? new ArrayList<>() : new ArrayList<>(lineItems);
	}

}
