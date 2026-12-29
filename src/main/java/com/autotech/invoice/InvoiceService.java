package com.autotech.invoice;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.autotech.common.FieldValidationException;
import com.autotech.common.Money;
import com.autotech.common.StaleDataException;
import com.autotech.customer.Customer;
import com.autotech.customer.CustomerRepository;
import com.autotech.vehicle.Vehicle;
import com.autotech.vehicle.VehicleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {

	private final CustomerRepository customerRepository;

	private final VehicleRepository vehicleRepository;

	private final InvoiceRepository invoiceRepository;

	private final EntityManager entityManager;

	public InvoiceService(CustomerRepository customerRepository, VehicleRepository vehicleRepository,
			InvoiceRepository invoiceRepository, EntityManager entityManager) {
		this.customerRepository = customerRepository;
		this.vehicleRepository = vehicleRepository;
		this.invoiceRepository = invoiceRepository;
		this.entityManager = entityManager;
	}

	@Transactional
	public long create(InvoiceForm form) {
		var parties = saveParties(form, null);
		var invoice = new Invoice(parties.customer(), parties.vehicle(), form.getInvoiceDate(), form.getOdometer(),
				form.getPaymentMethod(), blankToNull(form.getNotes()));
		for (var line : form.getLineItems()) {
			addLine(invoice, line);
		}
		invoice.correctAmountPaid(amountPaidCents(form));
		return invoiceRepository.save(invoice).getId();
	}

	@Transactional
	public void update(long id, InvoiceForm form) {
		var invoice = invoiceRepository.findWithDetailsById(id).orElseThrow(() -> new InvoiceNotFoundException(id));
		requireCurrentVersion(form, invoice);
		// Raises the version even if only line items change, which by itself would leave
		// the invoice row alone and let another stale form save over them.
		this.entityManager.lock(invoice, LockModeType.OPTIMISTIC_FORCE_INCREMENT);

		// Customers and vehicles are shared between invoices, and this invoice's copy of
		// their details may be older than the shared records. So while it stays on the
		// same customer or vehicle, only the fields edited here (those differing from its
		// copy) are written to the shared record: saving an old invoice must not undo
		// newer details. A newly picked record gets all the form's details, as in create.
		// The invoice's copy is always what the form says; other invoices keep their own.
		var parties = saveParties(form, invoice);
		// The old vehicle comes off first: it may not belong to the new customer.
		invoice.changeVehicle(null);
		invoice.changeCustomer(parties.customer());
		invoice.changeVehicle(parties.vehicle());
		// Linking copied the shared records, which can differ from what was submitted.
		invoice.keepDetails(parties.customerDetails(), parties.vehicleDetails());

		invoice.changeInvoiceDate(form.getInvoiceDate());
		invoice.updateDetails(form.getOdometer(), form.getPaymentMethod(), blankToNull(form.getNotes()));
		invoice.correctAmountPaid(amountPaidCents(form));
		reconcileLines(invoice, form.getLineItems());
	}

	@Transactional(readOnly = true)
	public Optional<InvoiceForm> findForm(long id) {
		return invoiceRepository.findWithDetailsById(id).map(InvoiceService::toForm);
	}

	@Transactional(readOnly = true)
	public Optional<String> findFormattedNumber(long id) {
		return invoiceRepository.findById(id).map(invoice -> InvoiceNumbers.format(invoice.getInvoiceNumber()));
	}

	@Transactional(readOnly = true)
	public Page<InvoiceSummary> list(Pageable pageable) {
		return invoiceRepository.findAll(pageable).map(InvoiceService::toSummary);
	}

	@Transactional(readOnly = true)
	public Optional<InvoiceView> findView(long id) {
		return invoiceRepository.findWithDetailsById(id).map(InvoiceService::toView);
	}

	@Transactional(readOnly = true)
	public Optional<InvoicePrintView> findPrintView(long id) {
		return invoiceRepository.findWithDetailsById(id)
			.map(InvoiceService::toView)
			.map(view -> new InvoicePrintView(view, PrintLayout.paginate(view.lineItems())));
	}

	private static void requireCurrentVersion(InvoiceForm form, Invoice invoice) {
		if (form.getVersion() == null) {
			throw new FieldValidationException("version", "Reload the page, then save again");
		}
		if (form.getVersion().longValue() != invoice.getVersion()) {
			throw StaleDataException.invoice();
		}
	}

	// Finds or creates the customer and vehicle the form names and writes the form's
	// details to them. Both ids and versions are checked before anything is changed. The
	// invoice is the one being updated, or null for a new one.
	private Parties saveParties(InvoiceForm form, Invoice invoice) {
		var existingCustomer = form.getCustomerId() == null ? null : customerRepository.findById(form.getCustomerId())
			.orElseThrow(() -> new FieldValidationException("customerId", "Customer not found"));
		var existingVehicle = form.getVehicleId() == null ? null : findVehicle(form.getVehicleId(), existingCustomer);
		if (existingCustomer != null && !Objects.equals(form.getCustomerVersion(), existingCustomer.getVersion())) {
			throw StaleDataException.customer();
		}
		if (existingVehicle != null && !Objects.equals(form.getVehicleVersion(), existingVehicle.getVersion())) {
			throw StaleDataException.vehicle();
		}

		var customerDetails = new CustomerSnapshot(form.getCustomerName().trim(), blankToNull(form.getCustomerPhone()),
				blankToNull(form.getCustomerEmail()), blankToNull(form.getCustomerAddress()));
		Customer customer;
		if (existingCustomer == null) {
			customer = customerRepository.save(new Customer(customerDetails.name(), customerDetails.phone(),
					customerDetails.email(), customerDetails.address()));
		}
		else {
			boolean sameCustomer = invoice != null && existingCustomer.getId().equals(invoice.getCustomer().getId());
			updateCustomer(existingCustomer, customerDetails, sameCustomer ? invoice.getCustomerSnapshot() : null);
			customer = existingCustomer;
		}

		var vehicleFields = VehicleFields.from(form);
		if (vehicleFields.isEmpty()) {
			// No vehicle on this invoice. A picked vehicle's record is not wiped.
			return new Parties(customer, null, customerDetails, null);
		}
		Vehicle vehicle;
		if (existingVehicle == null) {
			vehicle = vehicleRepository.save(vehicleFields.newVehicle(customer));
		}
		else {
			boolean sameVehicle = invoice != null && invoice.getVehicle() != null
					&& existingVehicle.getId().equals(invoice.getVehicle().getId());
			updateVehicle(existingVehicle, vehicleFields,
					sameVehicle ? VehicleFields.from(invoice.getVehicleSnapshot()) : null);
			vehicle = existingVehicle;
		}
		return new Parties(customer, vehicle, customerDetails, vehicleFields.toSnapshot());
	}

	// With a "before" copy, only the fields that differ from it are written; without one,
	// all of them are.
	private static void updateCustomer(Customer customer, CustomerSnapshot form, CustomerSnapshot before) {
		if (before == null) {
			customer.update(form.name(), form.phone(), form.email(), form.address());
			return;
		}
		customer.update(edited(form.name(), before.name(), customer.getName()),
				edited(form.phone(), before.phone(), customer.getPhone()),
				edited(form.email(), before.email(), customer.getEmail()),
				edited(form.address(), before.address(), customer.getAddress()));
	}

	private static void updateVehicle(Vehicle vehicle, VehicleFields form, VehicleFields before) {
		if (before == null) {
			form.applyTo(vehicle);
			return;
		}
		vehicle.update(edited(form.year(), before.year(), vehicle.getModelYear()),
				edited(form.make(), before.make(), vehicle.getMake()),
				edited(form.model(), before.model(), vehicle.getModel()),
				edited(form.trim(), before.trim(), vehicle.getTrim()),
				edited(form.plate(), before.plate(), vehicle.getPlate()),
				edited(form.vin(), before.vin(), vehicle.getVin()));
	}

	// The submitted value if the user changed it, otherwise the shared record's own.
	private static <T> T edited(T submitted, T before, T shared) {
		return Objects.equals(submitted, before) ? shared : submitted;
	}

	// The owner is null for a new customer, who cannot own a saved vehicle yet.
	private Vehicle findVehicle(long id, Customer owner) {
		var vehicle = vehicleRepository.findById(id)
			.orElseThrow(() -> new FieldValidationException("vehicleId", "Vehicle not found"));
		if (owner == null || !vehicle.getCustomer().getId().equals(owner.getId())) {
			throw new FieldValidationException("vehicleId", "Vehicle does not belong to this customer");
		}
		return vehicle;
	}

	private static void addLine(Invoice invoice, LineItemForm line) {
		invoice.addLineItem(line.getType(), line.getDescription().trim(), quantityOf(line),
				Money.toCents(line.getUnitPrice()), blankToNull(line.getNotes()));
	}

	// Null means a flat line, so only the flat flag may produce it: a quantity that is
	// merely missing is an error.
	private static BigDecimal quantityOf(LineItemForm line) {
		return line.isFlat() ? null : Objects.requireNonNull(line.getQuantity(), "quantity");
	}

	private static long amountPaidCents(InvoiceForm form) {
		return form.getAmountPaid() == null ? 0 : Money.toCents(form.getAmountPaid());
	}

	// Matches form rows to saved lines by position so unchanged positions keep their ids.
	private static void reconcileLines(Invoice invoice, List<LineItemForm> formLines) {
		var existing = new ArrayList<>(invoice.getLineItems());
		int shared = Math.min(existing.size(), formLines.size());
		for (int i = 0; i < shared; i++) {
			var line = formLines.get(i);
			invoice.updateLineItem(existing.get(i), line.getType(), line.getDescription().trim(), quantityOf(line),
					Money.toCents(line.getUnitPrice()), blankToNull(line.getNotes()));
		}
		for (int i = existing.size() - 1; i >= shared; i--) {
			invoice.removeLineItem(existing.get(i));
		}
		for (int i = shared; i < formLines.size(); i++) {
			addLine(invoice, formLines.get(i));
		}
	}

	private static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		var trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private static InvoiceSummary toSummary(Invoice invoice) {
		var vehicle = invoice.getVehicleSnapshot();
		var totals = invoice.totals();
		return new InvoiceSummary(invoice.getId(), InvoiceNumbers.format(invoice.getInvoiceNumber()),
				invoice.getInvoiceDate(), invoice.getCustomerSnapshot().name(),
				vehicle == null ? null
						: Vehicle.describe(vehicle.year(), vehicle.make(), vehicle.model(), vehicle.trim()),
				totals.totalCents(), totals.balanceCents());
	}

	private static InvoiceForm toForm(Invoice invoice) {
		var customer = invoice.getCustomerSnapshot();
		var vehicle = invoice.getVehicleSnapshot();
		var form = new InvoiceForm();
		form.setVersion(invoice.getVersion());
		form.setCustomerId(invoice.getCustomer().getId());
		form.setCustomerVersion(invoice.getCustomer().getVersion());
		if (invoice.getVehicle() != null) {
			form.setVehicleId(invoice.getVehicle().getId());
			form.setVehicleVersion(invoice.getVehicle().getVersion());
		}
		form.setCustomerName(customer.name());
		form.setCustomerPhone(customer.phone());
		form.setCustomerEmail(customer.email());
		form.setCustomerAddress(customer.address());
		if (vehicle != null) {
			form.setVehicleYear(vehicle.year());
			form.setVehicleMake(vehicle.make());
			form.setVehicleModel(vehicle.model());
			form.setVehicleTrim(vehicle.trim());
			form.setVehiclePlate(vehicle.plate());
			form.setVehicleVin(vehicle.vin());
		}
		form.setInvoiceDate(invoice.getInvoiceDate());
		form.setOdometer(invoice.getOdometer());
		form.setPaymentMethod(invoice.getPaymentMethod());
		if (invoice.getAmountPaidCents() != 0) {
			form.setAmountPaid(Money.toDollars(invoice.getAmountPaidCents()));
		}
		form.setNotes(invoice.getNotes());
		form.setLineItems(invoice.getLineItems().stream().map(InvoiceService::toLineForm).toList());
		return form;
	}

	// Stripping the zeros of 100 gives 1E+2, so the scale is raised back to 0.
	private static BigDecimal withoutTrailingZeros(BigDecimal quantity) {
		if (quantity == null) {
			return null;
		}
		var stripped = quantity.stripTrailingZeros();
		return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
	}

	private static LineItemForm toLineForm(LineItem item) {
		var line = new LineItemForm();
		line.setType(item.getType());
		line.setDescription(item.getDescription());
		line.setFlat(item.isFlat());
		line.setQuantity(withoutTrailingZeros(item.getQuantity()));
		line.setUnitPrice(Money.toDollars(item.getUnitPriceCents()));
		line.setNotes(item.getNotes());
		return line;
	}

	private static InvoiceView toView(Invoice invoice) {
		var customer = invoice.getCustomerSnapshot();
		var vehicle = invoice.getVehicleSnapshot();
		var lines = invoice.getLineItems()
			.stream()
			.map(item -> new LineItemView(item.getType(), item.getType().getLabel(), item.getDescription(),
					item.isFlat() ? null : withoutTrailingZeros(item.getQuantity()).toPlainString(), item.isFlat(),
					item.getUnitPriceCents(), item.lineTotalCents(), item.getNotes()))
			.toList();
		var paymentLabel = invoice.getPaymentMethod() == null ? null : invoice.getPaymentMethod().getLabel();
		return new InvoiceView(invoice.getId(), invoice.getInvoiceNumber(), invoice.getInvoiceDate(), customer.name(),
				customer.phone(), customer.email(), customer.address(), vehicle == null ? null : vehicle.year(),
				vehicle == null ? null : vehicle.make(), vehicle == null ? null : vehicle.model(),
				vehicle == null ? null : vehicle.trim(), vehicle == null ? null : vehicle.plate(),
				vehicle == null ? null : vehicle.vin(), invoice.getOdometer(), paymentLabel, invoice.getNotes(), lines,
				invoice.totals());
	}

	// The linked records, and the details the invoice keeps its own copy of.
	private record Parties(Customer customer, Vehicle vehicle, CustomerSnapshot customerDetails,
			VehicleSnapshot vehicleDetails) {
	}

	// Form vehicle fields after trimming and blank-to-null, shared by create and update.
	private record VehicleFields(Integer year, String make, String model, String trim, String plate, String vin) {

		static VehicleFields from(InvoiceForm form) {
			var vin = blankToNull(form.getVehicleVin());
			if (vin != null) {
				// Locale.ROOT so the Turkish dotless-i rule cannot change the result.
				vin = vin.toUpperCase(Locale.ROOT);
			}
			return new VehicleFields(form.getVehicleYear(), blankToNull(form.getVehicleMake()),
					blankToNull(form.getVehicleModel()), blankToNull(form.getVehicleTrim()),
					blankToNull(form.getVehiclePlate()), vin);
		}

		// A null snapshot is a vehicle whose details were all blank.
		static VehicleFields from(VehicleSnapshot snapshot) {
			if (snapshot == null) {
				return new VehicleFields(null, null, null, null, null, null);
			}
			return new VehicleFields(snapshot.year(), snapshot.make(), snapshot.model(), snapshot.trim(),
					snapshot.plate(), snapshot.vin());
		}

		VehicleSnapshot toSnapshot() {
			return new VehicleSnapshot(year, make, model, trim, plate, vin);
		}

		boolean isEmpty() {
			return year == null && make == null && model == null && trim == null && plate == null && vin == null;
		}

		Vehicle newVehicle(Customer owner) {
			return new Vehicle(owner, year, make, model, trim, plate, vin);
		}

		void applyTo(Vehicle vehicle) {
			vehicle.update(year, make, model, trim, plate, vin);
		}

	}

}
