package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.autotech.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class InvoiceServiceTests {

	private static final LocalDate DATE = LocalDate.of(2026, 3, 10);

	private final InvoiceService invoiceService;

	private final InvoiceRepository invoiceRepository;

	private final EntityManager entityManager;

	@Autowired
	InvoiceServiceTests(InvoiceService invoiceService, InvoiceRepository invoiceRepository,
			EntityManager entityManager) {
		this.invoiceService = invoiceService;
		this.invoiceRepository = invoiceRepository;
		this.entityManager = entityManager;
	}

	private static LineItemForm line(LineItemType type, String description, String quantity, String unitPrice,
			String notes) {
		var line = new LineItemForm();
		line.setType(type);
		line.setDescription(description);
		line.setQuantity(new BigDecimal(quantity));
		line.setUnitPrice(new BigDecimal(unitPrice));
		line.setNotes(notes);
		return line;
	}

	private static LineItemForm part(String description, String quantity, String unitPrice) {
		return line(LineItemType.PART, description, quantity, unitPrice, null);
	}

	private static InvoiceForm form(String vehicleMake, String vehicleVin, BigDecimal amountPaid,
			List<LineItemForm> lines) {
		var form = new InvoiceForm();
		form.setCustomerName("  Jordan Example ");
		form.setCustomerPhone(" ");
		form.setCustomerEmail("");
		form.setVehicleMake(vehicleMake);
		form.setVehicleModel("");
		form.setVehiclePlate(" ");
		form.setVehicleVin(vehicleVin);
		form.setInvoiceDate(DATE);
		form.setOdometer(54000);
		form.setPaymentMethod(PaymentMethod.CARD);
		form.setAmountPaid(amountPaid);
		form.setNotes("  ");
		form.setLineItems(lines);
		return form;
	}

	private Invoice createAndReload(InvoiceForm form) {
		long id = invoiceService.create(form);
		entityManager.flush();
		entityManager.clear();
		return invoiceRepository.findWithDetailsById(id).orElseThrow();
	}

	@Test
	void createSavesCustomerInvoiceAndLineItemsWithPricesInCents() {
		var form = form("Honda", "1HGCM82633A004352", new BigDecimal("20.00"),
				List.of(part("Front bumper cover", "2", "45.50"),
						line(LineItemType.LABOR, " Body work ", "1.5", "85", "  rush  ")));

		var invoice = createAndReload(form);

		assertThat(invoice.getCustomer().getName()).isEqualTo("Jordan Example");
		assertThat(invoice.getCustomer().getPhone()).isNull();
		assertThat(invoice.getCustomer().getEmail()).isNull();
		assertThat(invoice.getInvoiceDate()).isEqualTo(DATE);
		assertThat(invoice.getOdometer()).isEqualTo(54000);
		assertThat(invoice.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
		assertThat(invoice.getNotes()).isNull();
		assertThat(invoice.getLineItems()).extracting(LineItem::getDescription)
			.containsExactly("Front bumper cover", "Body work");
		assertThat(invoice.getLineItems()).extracting(LineItem::getUnitPriceCents).containsExactly(4550L, 8500L);
		assertThat(invoice.getLineItems().get(1).getNotes()).isEqualTo("rush");
		assertThat(invoice.getAmountPaidCents()).isEqualTo(2000);
		assertThat(invoice.totals().totalCents()).isEqualTo(9100 + 12750);
	}

	@Test
	void createWithoutAmountPaidLeavesItAtZero() {
		var invoice = createAndReload(form(null, null, null, List.of(part("Bolt", "1", "0.99"))));

		assertThat(invoice.getAmountPaidCents()).isZero();
	}

	@Test
	void createWithBlankVehicleFieldsSavesNoVehicle() {
		var invoice = createAndReload(form("  ", "", null, List.of(part("Bolt", "1", "1.00"))));

		assertThat(invoice.getVehicle()).isNull();
	}

	@Test
	void createStoresVinInUpperCase() {
		var invoice = createAndReload(form(null, "1hgcm82633a004352", null, List.of(part("Bolt", "1", "1.00"))));

		assertThat(invoice.getVehicle()).isNotNull();
		assertThat(invoice.getVehicle().getVin()).isEqualTo("1HGCM82633A004352");
		assertThat(invoice.getVehicle().getMake()).isNull();
	}

	@Test
	void findViewReturnsLineAndInvoiceTotalsReadyForDisplay() {
		long id = invoiceService.create(form("Honda", "1HGCM82633A004352", new BigDecimal("20.00"),
				List.of(part("Front bumper cover", "2", "45.50"))));
		entityManager.flush();
		entityManager.clear();

		var view = invoiceService.findView(id).orElseThrow();

		assertThat(view.id()).isEqualTo(id);
		assertThat(view.invoiceNumber()).isNotNull();
		assertThat(view.customerName()).isEqualTo("Jordan Example");
		assertThat(view.vehicleMake()).isEqualTo("Honda");
		assertThat(view.vehicleVin()).isEqualTo("1HGCM82633A004352");
		assertThat(view.paymentMethodLabel()).isEqualTo("Card");
		assertThat(view.lineItems()).hasSize(1);
		var line = view.lineItems().get(0);
		assertThat(line.typeLabel()).isEqualTo("Part");
		assertThat(line.unitPriceCents()).isEqualTo(4550);
		assertThat(line.lineTotalCents()).isEqualTo(9100);
		assertThat(view.totals().totalCents()).isEqualTo(9100);
		assertThat(view.totals().amountPaidCents()).isEqualTo(2000);
		assertThat(view.totals().balanceCents()).isEqualTo(7100);
	}

	@Test
	void findViewShowsQuantitiesWithoutTrailingZeros() {
		long id = invoiceService.create(form(null, null, null,
				List.of(part("Bolt", "2.00", "1.00"), part("Hose", "1.50", "1.00"), part("Pad", "100", "1.00"))));
		entityManager.flush();
		entityManager.clear();

		var view = invoiceService.findView(id).orElseThrow();

		assertThat(view.lineItems()).extracting(LineItemView::quantity).containsExactly("2", "1.5", "100");
	}

	@Test
	void findViewForUnknownIdIsEmpty() {
		assertThat(invoiceService.findView(999_999_999L)).isEmpty();
	}

}
