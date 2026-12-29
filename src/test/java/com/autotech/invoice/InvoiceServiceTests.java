package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.autotech.TestcontainersConfiguration;
import com.autotech.common.FieldValidationException;
import com.autotech.customer.Customer;
import com.autotech.vehicle.Vehicle;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

// A JPA slice: loads entities, repositories and Flyway against real Postgres, but not
// the web layer. Each test runs in a transaction that is rolled back afterwards.
@Import({ TestcontainersConfiguration.class, InvoiceService.class })
@DataJpaTest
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

	private static LineItemForm flat(LineItemType type, String description, String unitPrice) {
		var line = new LineItemForm();
		line.setType(type);
		line.setDescription(description);
		line.setFlat(true);
		line.setUnitPrice(new BigDecimal(unitPrice));
		return line;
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

	private Invoice updateAndReload(long id, InvoiceForm form) {
		invoiceService.update(id, form);
		entityManager.flush();
		entityManager.clear();
		return invoiceRepository.findWithDetailsById(id).orElseThrow();
	}

	private InvoiceForm savedForm(long id) {
		entityManager.flush();
		entityManager.clear();
		return invoiceService.findForm(id).orElseThrow();
	}

	@Test
	void findFormConvertsCentsBackToDollarsAndKeepsEveryField() {
		long id = invoiceService.create(form("Honda", "1HGCM82633A004352", new BigDecimal("20.00"), List
			.of(part("Front bumper cover", "2", "45.50"), line(LineItemType.LABOR, "Body work", "1.5", "85", "rush"))));

		var form = savedForm(id);

		assertThat(form.getCustomerName()).isEqualTo("Jordan Example");
		assertThat(form.getVehicleMake()).isEqualTo("Honda");
		assertThat(form.getVehicleVin()).isEqualTo("1HGCM82633A004352");
		assertThat(form.getInvoiceDate()).isEqualTo(DATE);
		assertThat(form.getOdometer()).isEqualTo(54000);
		assertThat(form.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
		assertThat(form.getAmountPaid()).isEqualByComparingTo("20.00");
		assertThat(form.getLineItems()).extracting(item -> item.getUnitPrice().toPlainString())
			.containsExactly("45.50", "85.00");
		assertThat(form.getLineItems()).extracting(item -> item.getQuantity().toPlainString())
			.containsExactly("2", "1.5");
		assertThat(form.getLineItems().get(1).getNotes()).isEqualTo("rush");
	}

	@Test
	void findFormLeavesAmountPaidEmptyWhenNothingWasPaid() {
		long id = invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"))));

		assertThat(savedForm(id).getAmountPaid()).isNull();
	}

	@Test
	void findFormForUnknownIdIsEmpty() {
		assertThat(invoiceService.findForm(999_999_999L)).isEmpty();
	}

	@Test
	void findFormattedNumberReturnsTheInvoiceNumber() {
		long id = invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"))));
		entityManager.flush();
		entityManager.clear();

		assertThat(invoiceService.findFormattedNumber(id))
			.hasValueSatisfying(number -> assertThat(number).startsWith("INV-"));
		assertThat(invoiceService.findFormattedNumber(999_999_999L)).isEmpty();
	}

	@Test
	void updateKeepsLineIdsForUnchangedPositionsAndChangesTheirValues() {
		long id = invoiceService
			.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"), part("Hose", "1", "2.00"))));
		var before = createdLines(id);

		var edited = savedForm(id);
		edited.getLineItems().get(0).setDescription("  Bolt kit ");
		edited.getLineItems().get(1).setUnitPrice(new BigDecimal("2.50"));
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getLineItems()).extracting(LineItem::getId).containsExactlyElementsOf(before);
		assertThat(invoice.getLineItems()).extracting(LineItem::getDescription).containsExactly("Bolt kit", "Hose");
		assertThat(invoice.getLineItems()).extracting(LineItem::getUnitPriceCents).containsExactly(100L, 250L);
	}

	private List<Long> createdLines(long id) {
		entityManager.flush();
		entityManager.clear();
		return invoiceRepository.findWithDetailsById(id)
			.orElseThrow()
			.getLineItems()
			.stream()
			.map(LineItem::getId)
			.toList();
	}

	@Test
	void updateAppendsExtraFormLinesAfterTheExistingOnes() {
		long id = invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"))));
		var original = createdLines(id);

		var edited = savedForm(id);
		edited.getLineItems().add(line(LineItemType.LABOR, "Install", "2", "40", null));
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getLineItems()).extracting(LineItem::getDescription).containsExactly("Bolt", "Install");
		assertThat(invoice.getLineItems().get(0).getId()).isEqualTo(original.get(0));
		assertThat(invoice.getLineItems()).extracting(LineItem::getSortOrder).containsExactly(0, 1);
		assertThat(invoice.totals().totalCents()).isEqualTo(100 + 8000);
	}

	@Test
	void updateRemovesSurplusExistingLinesFromTheEnd() {
		long id = invoiceService.create(form(null, null, null,
				List.of(part("Bolt", "1", "1.00"), part("Hose", "1", "2.00"), part("Pad", "1", "3.00"))));
		var original = createdLines(id);

		var edited = savedForm(id);
		edited.getLineItems().remove(2);
		edited.getLineItems().remove(1);
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getLineItems()).extracting(LineItem::getId).containsExactly(original.get(0));
		assertThat(invoice.totals().totalCents()).isEqualTo(100);
	}

	@Test
	void updateChangesTheLinkedCustomerAndTrimsValues() {
		long id = invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"))));
		var customerId = createdCustomerId(id);

		var edited = savedForm(id);
		edited.setCustomerName("  Casey Sample ");
		edited.setCustomerPhone("555-0100");
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getCustomer().getId()).isEqualTo(customerId);
		assertThat(invoice.getCustomer().getName()).isEqualTo("Casey Sample");
		assertThat(invoice.getCustomer().getPhone()).isEqualTo("555-0100");
	}

	private Long createdCustomerId(long id) {
		entityManager.flush();
		entityManager.clear();
		return invoiceRepository.findWithDetailsById(id).orElseThrow().getCustomer().getId();
	}

	@Test
	void updateChangesDateOdometerPaymentNotesAndAmountPaid() {
		long id = invoiceService.create(form(null, null, new BigDecimal("20.00"), List.of(part("Bolt", "1", "1.00"))));

		var edited = savedForm(id);
		edited.setInvoiceDate(LocalDate.of(2026, 4, 2));
		edited.setOdometer(60000);
		edited.setPaymentMethod(PaymentMethod.CASH);
		edited.setNotes(" Picked up ");
		edited.setAmountPaid(null);
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getInvoiceDate()).isEqualTo(LocalDate.of(2026, 4, 2));
		assertThat(invoice.getOdometer()).isEqualTo(60000);
		assertThat(invoice.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
		assertThat(invoice.getNotes()).isEqualTo("Picked up");
		assertThat(invoice.getAmountPaidCents()).isZero();
	}

	@Test
	void updateEditsTheExistingVehicleInPlaceAndUppercasesTheVin() {
		long id = invoiceService.create(form("Honda", "1HGCM82633A004352", null, List.of(part("Bolt", "1", "1.00"))));
		var vehicleId = createdVehicleId(id);

		var edited = savedForm(id);
		edited.setVehicleMake("Toyota");
		edited.setVehicleVin("2t1bu4ee9ac000001");
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getVehicle().getId()).isEqualTo(vehicleId);
		assertThat(invoice.getVehicle().getMake()).isEqualTo("Toyota");
		assertThat(invoice.getVehicle().getVin()).isEqualTo("2T1BU4EE9AC000001");
	}

	private Long createdVehicleId(long id) {
		entityManager.flush();
		entityManager.clear();
		return invoiceRepository.findWithDetailsById(id).orElseThrow().getVehicle().getId();
	}

	@Test
	void updateCreatesAVehicleWhenTheInvoiceHadNone() {
		long id = invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"))));

		var edited = savedForm(id);
		edited.setVehicleMake("Honda");
		edited.setVehicleModel("Accord");
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getVehicle()).isNotNull();
		assertThat(invoice.getVehicle().getMake()).isEqualTo("Honda");
		assertThat(invoice.getVehicle().getCustomer().getId()).isEqualTo(invoice.getCustomer().getId());
	}

	@Test
	void trimIsSavedAndCanBeEdited() {
		var form = form("Honda", null, null, List.of(part("Bolt", "1", "1.00")));
		form.setVehicleTrim(" EX-L ");
		long id = invoiceService.create(form);
		var edited = savedForm(id);
		assertThat(edited.getVehicleTrim()).isEqualTo("EX-L");

		edited.setVehicleTrim("Touring");

		assertThat(updateAndReload(id, edited).getVehicle().getTrim()).isEqualTo("Touring");
	}

	@Test
	void updateWithBlankVehicleFieldsDetachesTheVehicle() {
		long id = invoiceService.create(form("Honda", "1HGCM82633A004352", null, List.of(part("Bolt", "1", "1.00"))));

		var edited = savedForm(id);
		edited.setVehicleMake(" ");
		edited.setVehicleModel("");
		edited.setVehiclePlate(null);
		edited.setVehicleVin("");
		edited.setVehicleYear(null);
		var vehicleId = edited.getVehicleId();
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getVehicle()).isNull();
		assertThat(invoice.getVehicleSnapshot()).isNull();
		// The shared record keeps its details for other invoices.
		assertThat(entityManager.find(Vehicle.class, vehicleId).getMake()).isEqualTo("Honda");
	}

	@Test
	void updateDoesNotCreateAnotherInvoice() {
		long id = invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00"))));
		long before = invoiceRepository.count();

		updateAndReload(id, savedForm(id));

		assertThat(invoiceRepository.count()).isEqualTo(before);
	}

	@Test
	void flatLineIsSavedWithoutAQuantityAndReadBackAsFlat() {
		long id = invoiceService
			.create(form(null, null, null, List.of(flat(LineItemType.LABOR, "Body repair", "427.00"))));

		var line = savedForm(id).getLineItems().get(0);

		assertThat(line.isFlat()).isTrue();
		assertThat(line.getQuantity()).isNull();
		assertThat(line.getUnitPrice()).isEqualByComparingTo("427.00");
		var view = invoiceService.findView(id).orElseThrow();
		assertThat(view.lineItems().get(0).quantity()).isNull();
		assertThat(view.lineItems().get(0).flat()).isTrue();
		assertThat(view.totals().laborCents()).isEqualTo(42700);
	}

	@Test
	void updateSwitchesLinesBetweenHourlyAndFlat() {
		long id = invoiceService.create(form(null, null, null, List
			.of(line(LineItemType.LABOR, "Body work", "1.5", "85", null), flat(LineItemType.LABOR, "Paint", "100"))));

		var edited = savedForm(id);
		edited.getLineItems().get(0).setFlat(true);
		edited.getLineItems().get(1).setFlat(false);
		edited.getLineItems().get(1).setQuantity(new BigDecimal("2"));
		var invoice = updateAndReload(id, edited);

		assertThat(invoice.getLineItems()).extracting(LineItem::isFlat).containsExactly(true, false);
		// The quantity still on the first form row is ignored once it is flat.
		assertThat(invoice.getLineItems().get(0).getQuantity()).isNull();
		assertThat(invoice.getLineItems().get(1).getQuantity()).isEqualByComparingTo("2");
		assertThat(invoice.totals().totalCents()).isEqualTo(8500 + 20000);
	}

	@Test
	void missingQuantityOnALineThatIsNotFlatIsNotSavedAsFlat() {
		var line = part("Bolt", "1", "1.00");
		line.setQuantity(null);
		var form = form(null, null, null, List.of(line));

		assertThatThrownBy(() -> invoiceService.create(form)).isInstanceOf(NullPointerException.class);
	}

	@Test
	void updateOfUnknownIdThrowsInvoiceNotFound() {
		var edited = form(null, null, null, List.of(part("Bolt", "1", "1.00")));

		assertThatThrownBy(() -> invoiceService.update(999_999_999L, edited))
			.isInstanceOf(InvoiceNotFoundException.class);
	}

	private static InvoiceForm repeatForm(InvoiceForm saved, String phone, String plate) {
		var form = form("Honda", null, null, List.of(part("Bolt", "1", "1.00")));
		form.setCustomerId(saved.getCustomerId());
		form.setVehicleId(saved.getVehicleId());
		form.setCustomerVersion(saved.getCustomerVersion());
		form.setVehicleVersion(saved.getVehicleVersion());
		form.setCustomerPhone(phone);
		form.setVehiclePlate(plate);
		return form;
	}

	private long createFirstVisit() {
		var form = form("Honda", null, null, List.of(part("Bolt", "1", "1.00")));
		form.setCustomerPhone("555-0100");
		form.setVehiclePlate("OLD111");
		return invoiceService.create(form);
	}

	private long count(Class<?> type) {
		entityManager.flush();
		return entityManager.createQuery("select count(e) from " + type.getSimpleName() + " e", Long.class)
			.getSingleResult();
	}

	@Test
	void anExistingCustomerAndVehicleAreReusedAndTheirRecordsUpdated() {
		var saved = savedForm(createFirstVisit());
		long customers = count(Customer.class);
		long vehicles = count(Vehicle.class);

		var second = createAndReload(repeatForm(saved, "555-0199", "NEW222"));

		assertThat(count(Customer.class)).isEqualTo(customers);
		assertThat(count(Vehicle.class)).isEqualTo(vehicles);
		assertThat(second.getCustomer().getId()).isEqualTo(saved.getCustomerId());
		assertThat(second.getVehicle().getId()).isEqualTo(saved.getVehicleId());
		assertThat(second.getCustomer().getPhone()).isEqualTo("555-0199");
		assertThat(second.getVehicle().getPlate()).isEqualTo("NEW222");
	}

	@Test
	void aNewCustomerAndVehicleCreateExactlyOneOfEach() {
		long customers = count(Customer.class);
		long vehicles = count(Vehicle.class);

		createFirstVisit();

		assertThat(count(Customer.class)).isEqualTo(customers + 1);
		assertThat(count(Vehicle.class)).isEqualTo(vehicles + 1);
	}

	@Test
	void anExistingCustomerCanBringANewVehicle() {
		var saved = savedForm(createFirstVisit());
		long customers = count(Customer.class);
		long vehicles = count(Vehicle.class);
		var form = repeatForm(saved, "555-0100", "SECOND1");
		form.setVehicleId(null);

		var second = createAndReload(form);

		assertThat(count(Customer.class)).isEqualTo(customers);
		assertThat(count(Vehicle.class)).isEqualTo(vehicles + 1);
		assertThat(second.getVehicle().getId()).isNotEqualTo(saved.getVehicleId());
		assertThat(second.getVehicle().getCustomer().getId()).isEqualTo(saved.getCustomerId());
	}

	@Test
	void olderInvoicesKeepTheDetailsTheyWereSavedWith() {
		long first = createFirstVisit();
		var saved = savedForm(first);

		long second = invoiceService.create(repeatForm(saved, "555-0199", "NEW222"));
		entityManager.flush();
		entityManager.clear();

		var oldView = invoiceService.findView(first).orElseThrow();
		assertThat(oldView.customerPhone()).isEqualTo("555-0100");
		assertThat(oldView.vehiclePlate()).isEqualTo("OLD111");
		var oldPrint = invoiceService.findPrintView(first).orElseThrow().invoice();
		assertThat(oldPrint.customerPhone()).isEqualTo("555-0100");
		assertThat(oldPrint.vehiclePlate()).isEqualTo("OLD111");
		var oldForm = invoiceService.findForm(first).orElseThrow();
		assertThat(oldForm.getCustomerPhone()).isEqualTo("555-0100");
		assertThat(oldForm.getVehiclePlate()).isEqualTo("OLD111");
		var newView = invoiceService.findView(second).orElseThrow();
		assertThat(newView.customerPhone()).isEqualTo("555-0199");
		assertThat(newView.vehiclePlate()).isEqualTo("NEW222");
	}

	// Invoice A, then invoice B for the same customer and vehicle with a newer phone and
	// plate. Returns A's id.
	private long createOldInvoiceThenANewerOne() {
		long old = createFirstVisit();
		invoiceService.create(repeatForm(savedForm(old), "555-0222", "NEW222"));
		return old;
	}

	@Test
	void resavingAnOldInvoiceDoesNotRevertNewerCustomerAndVehicleDetails() {
		long old = createOldInvoiceThenANewerOne();
		var edited = savedForm(old);
		edited.setAmountPaid(new BigDecimal("1.00"));

		var invoice = updateAndReload(old, edited);

		assertThat(invoice.getCustomer().getPhone()).isEqualTo("555-0222");
		assertThat(invoice.getVehicle().getPlate()).isEqualTo("NEW222");
		assertThat(invoice.getCustomerSnapshot().phone()).isEqualTo("555-0100");
		assertThat(invoice.getVehicleSnapshot().plate()).isEqualTo("OLD111");
		assertThat(invoice.getAmountPaidCents()).isEqualTo(100);
	}

	@Test
	void onlyTheCustomerFieldsEditedOnAnOldInvoiceReachTheSharedRecord() {
		long old = createOldInvoiceThenANewerOne();
		var edited = savedForm(old);
		edited.setCustomerEmail(" new@example.com ");

		var invoice = updateAndReload(old, edited);

		assertThat(invoice.getCustomer().getEmail()).isEqualTo("new@example.com");
		assertThat(invoice.getCustomer().getPhone()).isEqualTo("555-0222");
		assertThat(invoice.getCustomerSnapshot().email()).isEqualTo("new@example.com");
		assertThat(invoice.getCustomerSnapshot().phone()).isEqualTo("555-0100");
	}

	@Test
	void onlyTheVehicleFieldsEditedOnAnOldInvoiceReachTheSharedRecord() {
		long old = createOldInvoiceThenANewerOne();
		var edited = savedForm(old);
		edited.setVehicleModel("Civic");

		var invoice = updateAndReload(old, edited);

		assertThat(invoice.getVehicle().getModel()).isEqualTo("Civic");
		assertThat(invoice.getVehicle().getPlate()).isEqualTo("NEW222");
		assertThat(invoice.getVehicleSnapshot().model()).isEqualTo("Civic");
		assertThat(invoice.getVehicleSnapshot().plate()).isEqualTo("OLD111");
	}

	@Test
	void switchingToAnotherCustomerAndVehicleWritesAllTheFormsDetails() {
		long old = createOldInvoiceThenANewerOne();
		var other = form("Toyota", null, null, List.of(part("Bolt", "1", "1.00")));
		other.setCustomerName("Casey Sample");
		other.setCustomerPhone("555-0300");
		var target = savedForm(invoiceService.create(other));
		var edited = savedForm(old);
		edited.setCustomerId(target.getCustomerId());
		edited.setVehicleId(target.getVehicleId());
		edited.setCustomerVersion(target.getCustomerVersion());
		edited.setVehicleVersion(target.getVehicleVersion());

		var invoice = updateAndReload(old, edited);

		assertThat(invoice.getCustomer().getName()).isEqualTo("Jordan Example");
		assertThat(invoice.getCustomer().getPhone()).isEqualTo("555-0100");
		assertThat(invoice.getVehicle().getMake()).isEqualTo("Honda");
		assertThat(invoice.getVehicle().getPlate()).isEqualTo("OLD111");
	}

	@Test
	void eachInvoiceKeepsItsOwnOdometer() {
		long first = createFirstVisit();
		var saved = savedForm(first);
		long second = invoiceService.create(repeatForm(saved, "555-0100", "OLD111"));
		var edited = savedForm(second);
		edited.setOdometer(99999);

		updateAndReload(second, edited);

		assertThat(invoiceService.findView(first).orElseThrow().odometer()).isEqualTo(54000);
		assertThat(invoiceService.findView(second).orElseThrow().odometer()).isEqualTo(99999);
	}

	@Test
	void updateCanSwitchToAnotherCustomerAndVehicleWithoutTouchingOtherInvoices() {
		long first = createFirstVisit();
		var other = form("Toyota", null, null, List.of(part("Bolt", "1", "1.00")));
		other.setCustomerName("Casey Sample");
		var target = savedForm(invoiceService.create(other));
		long unchanged = invoiceService.create(repeatForm(savedForm(first), "555-0100", "OLD111"));
		var edited = savedForm(first);
		edited.setCustomerId(target.getCustomerId());
		edited.setVehicleId(target.getVehicleId());
		edited.setCustomerVersion(target.getCustomerVersion());
		edited.setVehicleVersion(target.getVehicleVersion());
		edited.setCustomerName(target.getCustomerName());
		edited.setVehicleMake(target.getVehicleMake());

		var invoice = updateAndReload(first, edited);

		assertThat(invoice.getCustomer().getId()).isEqualTo(target.getCustomerId());
		assertThat(invoice.getVehicle().getId()).isEqualTo(target.getVehicleId());
		assertThat(invoiceService.findView(first).orElseThrow().customerName()).isEqualTo("Casey Sample");
		var untouched = invoiceService.findView(unchanged).orElseThrow();
		assertThat(untouched.customerName()).isEqualTo("Jordan Example");
		assertThat(untouched.vehicleMake()).isEqualTo("Honda");
	}

	private void assertFieldError(InvoiceForm form, String field, String message) {
		long customers = count(Customer.class);
		long vehicles = count(Vehicle.class);
		long invoices = invoiceRepository.count();

		assertThatThrownBy(() -> invoiceService.create(form)).isInstanceOfSatisfying(FieldValidationException.class,
				error -> {
					assertThat(error.getField()).isEqualTo(field);
					assertThat(error.getMessage()).isEqualTo(message);
				});

		assertThat(count(Customer.class)).isEqualTo(customers);
		assertThat(count(Vehicle.class)).isEqualTo(vehicles);
		assertThat(invoiceRepository.count()).isEqualTo(invoices);
	}

	@Test
	void anotherCustomersVehicleIsRejectedBeforeAnythingChanges() {
		var saved = savedForm(createFirstVisit());
		var other = savedForm(invoiceService.create(form(null, null, null, List.of(part("Bolt", "1", "1.00")))));
		var form = repeatForm(saved, "555-0199", "NEW222");
		form.setCustomerId(other.getCustomerId());
		form.setCustomerVersion(other.getCustomerVersion());

		assertFieldError(form, "vehicleId", "Vehicle does not belong to this customer");
		form.setCustomerId(null);
		assertFieldError(form, "vehicleId", "Vehicle does not belong to this customer");

		assertThat(entityManager.find(Vehicle.class, saved.getVehicleId()).getPlate()).isEqualTo("OLD111");
	}

	@Test
	void unknownCustomerAndVehicleIdsAreRejected() {
		var saved = savedForm(createFirstVisit());
		var form = repeatForm(saved, "555-0100", "OLD111");
		form.setCustomerId(999_999_999L);
		assertFieldError(form, "customerId", "Customer not found");

		form.setCustomerId(saved.getCustomerId());
		form.setVehicleId(999_999_999L);
		assertFieldError(form, "vehicleId", "Vehicle not found");
	}

	@Test
	void listReturnsSummariesNewestInvoiceNumberFirst() {
		long older = invoiceService
			.create(form("Honda", null, new BigDecimal("20.00"), List.of(part("Bolt", "2", "45.50"))));
		long newer = invoiceService.create(form(null, null, null, List.of(part("Hose", "1", "10.00"))));
		entityManager.flush();
		entityManager.clear();

		var page = invoiceService.list(PageRequest.of(0, 25, Sort.by(Sort.Direction.DESC, "invoiceNumber")));

		var ids = page.getContent().stream().map(InvoiceSummary::id).toList();
		assertThat(ids.indexOf(newer)).isLessThan(ids.indexOf(older));
		var olderSummary = page.getContent().stream().filter(s -> s.id() == older).findFirst().orElseThrow();
		assertThat(olderSummary.customerName()).isEqualTo("Jordan Example");
		assertThat(olderSummary.vehicleDescription()).isEqualTo("Honda");
		assertThat(olderSummary.totalCents()).isEqualTo(9100);
		assertThat(olderSummary.balanceCents()).isEqualTo(7100);
		assertThat(olderSummary.formattedNumber()).startsWith("INV-");
		var newerSummary = page.getContent().stream().filter(s -> s.id() == newer).findFirst().orElseThrow();
		assertThat(newerSummary.vehicleDescription()).isNull();
	}

}
