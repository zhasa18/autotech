package com.autotech.invoice;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.autotech.common.Money;
import com.autotech.customer.Customer;
import com.autotech.customer.CustomerRepository;
import com.autotech.vehicle.Vehicle;
import com.autotech.vehicle.VehicleRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {

	private final CustomerRepository customerRepository;

	private final VehicleRepository vehicleRepository;

	private final InvoiceRepository invoiceRepository;

	public InvoiceService(CustomerRepository customerRepository, VehicleRepository vehicleRepository,
			InvoiceRepository invoiceRepository) {
		this.customerRepository = customerRepository;
		this.vehicleRepository = vehicleRepository;
		this.invoiceRepository = invoiceRepository;
	}

	@Transactional
	public long create(InvoiceForm form) {
		var customer = customerRepository
			.save(new Customer(form.getCustomerName().trim(), blankToNull(form.getCustomerPhone()),
					blankToNull(form.getCustomerEmail()), blankToNull(form.getCustomerAddress())));

		var vehicleFields = VehicleFields.from(form);
		var vehicle = vehicleFields.isEmpty() ? null : vehicleRepository.save(vehicleFields.newVehicle(customer));

		var invoice = new Invoice(customer, vehicle, form.getInvoiceDate(), form.getOdometer(), form.getPaymentMethod(),
				blankToNull(form.getNotes()));
		for (var line : form.getLineItems()) {
			addLine(invoice, line);
		}
		invoice.correctAmountPaid(amountPaidCents(form));
		return invoiceRepository.save(invoice).getId();
	}

	@Transactional
	public void update(long id, InvoiceForm form) {
		var invoice = invoiceRepository.findWithDetailsById(id).orElseThrow(() -> new InvoiceNotFoundException(id));

		// create never reuses a customer row, so this edit cannot affect other invoices.
		invoice.getCustomer()
			.update(form.getCustomerName().trim(), blankToNull(form.getCustomerPhone()),
					blankToNull(form.getCustomerEmail()), blankToNull(form.getCustomerAddress()));

		var vehicleFields = VehicleFields.from(form);
		if (vehicleFields.isEmpty()) {
			// The old vehicle row is left in place rather than deleted.
			invoice.changeVehicle(null);
		}
		else if (invoice.getVehicle() != null) {
			vehicleFields.applyTo(invoice.getVehicle());
		}
		else {
			invoice.changeVehicle(vehicleRepository.save(vehicleFields.newVehicle(invoice.getCustomer())));
		}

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
		var vehicle = invoice.getVehicle();
		var totals = invoice.totals();
		return new InvoiceSummary(invoice.getId(), InvoiceNumbers.format(invoice.getInvoiceNumber()),
				invoice.getInvoiceDate(), invoice.getCustomer().getName(), vehicle == null ? null : describe(vehicle),
				totals.totalCents(), totals.balanceCents());
	}

	private static String describe(Vehicle vehicle) {
		var description = Stream.of(vehicle.getModelYear(), vehicle.getMake(), vehicle.getModel(), vehicle.getTrim())
			.filter(Objects::nonNull)
			.map(Object::toString)
			.collect(Collectors.joining(" "));
		return description.isEmpty() ? null : description;
	}

	private static InvoiceForm toForm(Invoice invoice) {
		var customer = invoice.getCustomer();
		var vehicle = invoice.getVehicle();
		var form = new InvoiceForm();
		form.setCustomerName(customer.getName());
		form.setCustomerPhone(customer.getPhone());
		form.setCustomerEmail(customer.getEmail());
		form.setCustomerAddress(customer.getAddress());
		if (vehicle != null) {
			form.setVehicleYear(vehicle.getModelYear());
			form.setVehicleMake(vehicle.getMake());
			form.setVehicleModel(vehicle.getModel());
			form.setVehicleTrim(vehicle.getTrim());
			form.setVehiclePlate(vehicle.getPlate());
			form.setVehicleVin(vehicle.getVin());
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
		var customer = invoice.getCustomer();
		var vehicle = invoice.getVehicle();
		var lines = invoice.getLineItems()
			.stream()
			.map(item -> new LineItemView(item.getType(), item.getType().getLabel(), item.getDescription(),
					item.isFlat() ? null : withoutTrailingZeros(item.getQuantity()).toPlainString(), item.isFlat(),
					item.getUnitPriceCents(), item.lineTotalCents(), item.getNotes()))
			.toList();
		var paymentLabel = invoice.getPaymentMethod() == null ? null : invoice.getPaymentMethod().getLabel();
		return new InvoiceView(invoice.getId(), invoice.getInvoiceNumber(), invoice.getInvoiceDate(),
				customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress(),
				vehicle == null ? null : vehicle.getModelYear(), vehicle == null ? null : vehicle.getMake(),
				vehicle == null ? null : vehicle.getModel(), vehicle == null ? null : vehicle.getTrim(),
				vehicle == null ? null : vehicle.getPlate(), vehicle == null ? null : vehicle.getVin(),
				invoice.getOdometer(), paymentLabel, invoice.getNotes(), lines, invoice.totals());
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
