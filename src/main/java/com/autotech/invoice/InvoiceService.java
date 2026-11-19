package com.autotech.invoice;

import java.util.Locale;
import java.util.Optional;

import com.autotech.common.Money;
import com.autotech.customer.Customer;
import com.autotech.customer.CustomerRepository;
import com.autotech.vehicle.Vehicle;
import com.autotech.vehicle.VehicleRepository;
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

		var vehicle = createVehicle(customer, form);

		var invoice = new Invoice(customer, vehicle, form.getInvoiceDate(), form.getOdometer(), form.getPaymentMethod(),
				blankToNull(form.getNotes()));
		for (var line : form.getLineItems()) {
			invoice.addLineItem(line.getType(), line.getDescription().trim(), line.getQuantity(),
					Money.toCents(line.getUnitPrice()), blankToNull(line.getNotes()));
		}
		if (form.getAmountPaid() != null) {
			invoice.correctAmountPaid(Money.toCents(form.getAmountPaid()));
		}
		return invoiceRepository.save(invoice).getId();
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

	private Vehicle createVehicle(Customer customer, InvoiceForm form) {
		var make = blankToNull(form.getVehicleMake());
		var model = blankToNull(form.getVehicleModel());
		var plate = blankToNull(form.getVehiclePlate());
		var vin = blankToNull(form.getVehicleVin());
		if (vin != null) {
			// Locale.ROOT so the Turkish dotless-i rule cannot change the result.
			vin = vin.toUpperCase(Locale.ROOT);
		}
		var year = form.getVehicleYear();
		if (year == null && make == null && model == null && plate == null && vin == null) {
			return null;
		}
		return vehicleRepository.save(new Vehicle(customer, year, make, model, plate, vin));
	}

	private static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		var trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private static InvoiceView toView(Invoice invoice) {
		var customer = invoice.getCustomer();
		var vehicle = invoice.getVehicle();
		// toPlainString because stripping the zeros of 100 would otherwise print as 1E+2.
		var lines = invoice.getLineItems()
			.stream()
			.map(item -> new LineItemView(item.getType().getLabel(), item.getDescription(),
					item.getQuantity().stripTrailingZeros().toPlainString(), item.getUnitPriceCents(),
					item.lineTotalCents(), item.getNotes()))
			.toList();
		var paymentLabel = invoice.getPaymentMethod() == null ? null : invoice.getPaymentMethod().getLabel();
		return new InvoiceView(invoice.getId(), invoice.getInvoiceNumber(), invoice.getInvoiceDate(),
				customer.getName(), customer.getPhone(), customer.getEmail(), customer.getAddress(),
				vehicle == null ? null : vehicle.getModelYear(), vehicle == null ? null : vehicle.getMake(),
				vehicle == null ? null : vehicle.getModel(), vehicle == null ? null : vehicle.getPlate(),
				vehicle == null ? null : vehicle.getVin(), invoice.getOdometer(), paymentLabel, invoice.getNotes(),
				lines, invoice.totals());
	}

}
