package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.autotech.TestcontainersConfiguration;
import com.autotech.customer.CustomerRepository;
import com.autotech.vehicle.VehicleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

// Not @Transactional: each request must commit for real, as it does in production, so
// that a second request sees what the first one wrote.
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class InvoiceEditFlowTests {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final MockMvc mockMvc;

	private final InvoiceRepository invoiceRepository;

	private final VehicleRepository vehicleRepository;

	private final CustomerRepository customerRepository;

	private final InvoiceService invoiceService;

	private final TransactionTemplate transactionTemplate;

	@Autowired
	InvoiceEditFlowTests(MockMvc mockMvc, InvoiceRepository invoiceRepository, VehicleRepository vehicleRepository,
			CustomerRepository customerRepository, InvoiceService invoiceService,
			TransactionTemplate transactionTemplate) {
		this.mockMvc = mockMvc;
		this.invoiceRepository = invoiceRepository;
		this.vehicleRepository = vehicleRepository;
		this.customerRepository = customerRepository;
		this.invoiceService = invoiceService;
		this.transactionTemplate = transactionTemplate;
	}

	// Foreign keys point from invoice to vehicle and customer, so delete in that order.
	@AfterEach
	void cleanUp() {
		invoiceRepository.deleteAll();
		vehicleRepository.deleteAll();
		customerRepository.deleteAll();
	}

	private static Map<String, Object> line(String type, String description, String quantity, String unitPrice) {
		var line = new LinkedHashMap<String, Object>();
		line.put("type", type);
		line.put("description", description);
		line.put("quantity", quantity);
		line.put("unitPrice", unitPrice);
		return line;
	}

	private static Map<String, Object> twoLineInvoice(String customerName) {
		var invoice = new LinkedHashMap<String, Object>();
		invoice.put("customerName", customerName);
		invoice.put("vehicleMake", "Honda");
		invoice.put("vehicleModel", "Accord");
		invoice.put("invoiceDate", "2026-03-10");
		invoice.put("amountPaid", "20.00");
		invoice.put("lineItems", new ArrayList<>(
				List.of(line("PART", "Front bumper cover", "2", "45.50"), line("LABOR", "Body work", "1", "85.00"))));
		return invoice;
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> lines(Map<String, Object> invoice) {
		return (List<Map<String, Object>>) invoice.get("lineItems");
	}

	private long createInvoice(String customerName) throws Exception {
		var body = create(twoLineInvoice(customerName)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JSON.readTree(body).get("id").asLong();
	}

	private ResultActions create(Map<String, Object> invoice) throws Exception {
		return mockMvc.perform(post("/api/invoices").with(user("staff"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(JSON.writeValueAsString(invoice)));
	}

	// Saves as a form loaded just now would, unless the test says which version it has.
	private ResultActions update(long id, Map<String, Object> invoice) throws Exception {
		var body = new LinkedHashMap<>(invoice);
		body.putIfAbsent("version", invoiceRepository.findById(id).map(Invoice::getVersion).orElse(0L));
		return put(id, body);
	}

	private ResultActions put(long id, Map<String, Object> invoice) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.put("/api/invoices/" + id)
			.with(user("staff"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(JSON.writeValueAsString(invoice)));
	}

	private ResultActions show(long id) throws Exception {
		return mockMvc.perform(get("/api/invoices/" + id).with(user("staff"))).andExpect(status().isOk());
	}

	private int savedLineCount(long id) {
		return invoiceRepository.findWithDetailsById(id).orElseThrow().getLineItems().size();
	}

	@Test
	void editingAnInvoiceChangesItInPlaceWithoutCreatingADuplicate() throws Exception {
		long id = createInvoice("Jordan Example");
		long countBefore = invoiceRepository.count();

		mockMvc.perform(get("/api/invoices/" + id + "/form").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.form.customerName").value("Jordan Example"))
			.andExpect(jsonPath("$.form.lineItems[0].unitPrice").value(45.5))
			.andExpect(jsonPath("$.form.lineItems[1].unitPrice").value(85.0))
			.andExpect(jsonPath("$.form.amountPaid").value(20.0));

		var edited = twoLineInvoice("Casey Sample");
		lines(edited).get(0).put("unitPrice", "50.00");
		lines(edited).remove(1);
		edited.put("amountPaid", "10.00");
		update(id, edited).andExpect(status().isNoContent());

		assertThat(invoiceRepository.count()).isEqualTo(countBefore);
		show(id).andExpect(jsonPath("$.customerName").value("Casey Sample"))
			.andExpect(jsonPath("$.lineItems.length()").value(1))
			.andExpect(jsonPath("$.lineItems[0].description").value("Front bumper cover"))
			.andExpect(jsonPath("$.totals.totalCents").value(10000))
			.andExpect(jsonPath("$.totals.amountPaidCents").value(1000))
			.andExpect(jsonPath("$.totals.balanceCents").value(9000));
	}

	@Test
	void editCanGrowAnInvoiceToThreeLinesAndShrinkItBackToOne() throws Exception {
		long id = createInvoice("Jordan Example");

		var grown = twoLineInvoice("Jordan Example");
		lines(grown).add(line("PART", "Touch-up paint", "3", "10.00"));
		update(id, grown).andExpect(status().isNoContent());

		assertThat(savedLineCount(id)).isEqualTo(3);
		show(id).andExpect(jsonPath("$.lineItems[2].description").value("Touch-up paint"))
			.andExpect(jsonPath("$.totals.totalCents").value(20600))
			.andExpect(jsonPath("$.totals.balanceCents").value(18600));

		var shrunk = twoLineInvoice("Jordan Example");
		lines(shrunk).remove(1);
		update(id, shrunk).andExpect(status().isNoContent());

		assertThat(savedLineCount(id)).isEqualTo(1);
		show(id).andExpect(jsonPath("$.totals.totalCents").value(9100))
			.andExpect(jsonPath("$.totals.balanceCents").value(7100));
		assertThat(invoiceRepository.count()).isEqualTo(1);
	}

	@Test
	void editCanRemoveTheVehicleAndThenAddItBack() throws Exception {
		long id = createInvoice("Jordan Example");
		show(id).andExpect(jsonPath("$.vehicleMake").value("Honda"));

		var withoutVehicle = twoLineInvoice("Jordan Example");
		withoutVehicle.put("vehicleMake", "");
		withoutVehicle.put("vehicleModel", "");
		update(id, withoutVehicle).andExpect(status().isNoContent());

		show(id).andExpect(jsonPath("$.vehicleMake").doesNotExist())
			.andExpect(jsonPath("$.vehicleModel").doesNotExist());

		var withVehicle = twoLineInvoice("Jordan Example");
		withVehicle.put("vehicleMake", "Toyota");
		withVehicle.put("vehicleModel", "Camry");
		update(id, withVehicle).andExpect(status().isNoContent());

		show(id).andExpect(jsonPath("$.vehicleMake").value("Toyota"))
			.andExpect(jsonPath("$.vehicleModel").value("Camry"));
		assertThat(invoiceRepository.count()).isEqualTo(1);
	}

	@Test
	void invalidEditLeavesTheSavedInvoiceUntouched() throws Exception {
		long id = createInvoice("Jordan Example");

		update(id, twoLineInvoice(" ")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.customerName").exists());

		show(id).andExpect(jsonPath("$.customerName").value("Jordan Example"));
	}

	@Test
	void laborOnlyInvoiceWithOneFlatLineCanBeSavedAndShown() throws Exception {
		var invoice = twoLineInvoice("Jordan Example");
		var flatLabor = line("LABOR", "Body repair", null, "427.00");
		flatLabor.put("flat", true);
		invoice.put("lineItems", List.of(flatLabor));
		invoice.remove("amountPaid");

		var body = mockMvc
			.perform(post("/api/invoices").with(user("staff"))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(JSON.writeValueAsString(invoice)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();

		show(JSON.readTree(body).get("id").asLong()).andExpect(jsonPath("$.totals.laborCents").value(42700))
			.andExpect(jsonPath("$.totals.partsCents").value(0))
			.andExpect(jsonPath("$.totals.totalCents").value(42700))
			.andExpect(jsonPath("$.lineItems[0].quantity").value(nullValue()))
			.andExpect(jsonPath("$.lineItems[0].flat").value(true));
	}

	@Test
	void listShowsTheNewestInvoiceFirst() throws Exception {
		long older = createInvoice("Older Customer");
		long newer = createInvoice("Newer Customer");

		mockMvc.perform(get("/api/invoices").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].id").value(newer))
			.andExpect(jsonPath("$.content[1].id").value(older))
			.andExpect(jsonPath("$.content[0].vehicleDescription").value("Honda Accord"))
			.andExpect(jsonPath("$.content[0].totalCents").value(17600))
			.andExpect(jsonPath("$.content[0].balanceCents").value(15600));
	}

	private Map<String, Object> savedInvoice(long id, String customerName) throws Exception {
		var body = mockMvc.perform(get("/api/invoices/" + id + "/form").with(user("staff")))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		var form = JSON.readTree(body).get("form");
		var invoice = twoLineInvoice(customerName);
		invoice.put("customerId", form.get("customerId").asLong());
		invoice.put("vehicleId", form.get("vehicleId").asLong());
		invoice.put("customerVersion", form.get("customerVersion").asLong());
		invoice.put("vehicleVersion", form.get("vehicleVersion").asLong());
		return invoice;
	}

	@Test
	void savingWithTheSavedIdsReusesTheCustomerAndVehicle() throws Exception {
		long id = createInvoice("Jordan Example");

		update(id, savedInvoice(id, "Casey Sample")).andExpect(status().isNoContent());

		assertThat(customerRepository.count()).isEqualTo(1);
		assertThat(vehicleRepository.count()).isEqualTo(1);
		show(id).andExpect(jsonPath("$.customerName").value("Casey Sample"));
	}

	@Test
	void unknownCustomerAndVehicleIdsAreReportedOnTheirFields() throws Exception {
		long id = createInvoice("Jordan Example");

		var unknownCustomer = savedInvoice(id, "Casey Sample");
		unknownCustomer.put("customerId", 999999);
		update(id, unknownCustomer).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Please fix the highlighted fields."))
			.andExpect(jsonPath("$.errors.customerId").value("Customer not found"));

		var unknownVehicle = savedInvoice(id, "Casey Sample");
		unknownVehicle.put("vehicleId", 999999);
		update(id, unknownVehicle).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.vehicleId").value("Vehicle not found"));

		show(id).andExpect(jsonPath("$.customerName").value("Jordan Example"));
	}

	// Exactly what the edit page loads and sends back.
	@SuppressWarnings("unchecked")
	private Map<String, Object> loadForm(long id) throws Exception {
		var body = mockMvc.perform(get("/api/invoices/" + id + "/form").with(user("staff")))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JSON.convertValue(JSON.readTree(body).get("form"), LinkedHashMap.class);
	}

	private String savedState(long id) throws Exception {
		return show(id).andReturn().getResponse().getContentAsString() + loadForm(id) + customerRepository.count()
				+ vehicleRepository.count() + invoiceRepository.count();
	}

	private static void expectConflict(ResultActions result, String changed) throws Exception {
		result.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("This " + changed + " was changed by someone else"));
	}

	@Test
	void savingFromAStaleFormIsRejectedAndChangesNothing() throws Exception {
		long id = createInvoice("Jordan Example");
		var firstTab = loadForm(id);
		var secondTab = loadForm(id);
		firstTab.put("notes", "First");
		put(id, firstTab).andExpect(status().isNoContent());
		var before = savedState(id);

		secondTab.put("customerName", "Casey Sample");
		secondTab.put("vehicleMake", "Toyota");
		lines(secondTab).remove(1);
		expectConflict(put(id, secondTab), "invoice");

		assertThat(savedState(id)).isEqualTo(before);
	}

	@Test
	void aSaveThatChangesOnlyALineItemStillMakesOtherFormsStale() throws Exception {
		long id = createInvoice("Jordan Example");
		var firstTab = loadForm(id);
		var secondTab = loadForm(id);
		lines(firstTab).get(0).put("description", "Rear bumper cover");
		put(id, firstTab).andExpect(status().isNoContent());

		secondTab.put("notes", "Second");
		expectConflict(put(id, secondTab), "invoice");

		show(id).andExpect(jsonPath("$.lineItems[0].description").value("Rear bumper cover"))
			.andExpect(jsonPath("$.notes").value(nullValue()));
	}

	@Test
	void everySuccessfulSaveRaisesTheInvoiceVersion() throws Exception {
		long id = createInvoice("Jordan Example");
		long version = invoiceRepository.findById(id).orElseThrow().getVersion();

		put(id, loadForm(id)).andExpect(status().isNoContent());

		assertThat(invoiceRepository.findById(id).orElseThrow().getVersion()).isGreaterThan(version);
		put(id, loadForm(id)).andExpect(status().isNoContent());
	}

	private void changeCustomerElsewhere() {
		var customer = customerRepository.findAll().get(0);
		customer.update(customer.getName(), "555-0199", null, null);
		customerRepository.save(customer);
	}

	private void changeVehicleElsewhere() {
		var vehicle = vehicleRepository.findAll().get(0);
		vehicle.update(null, "Honda", "Accord", null, "NEW222", null);
		vehicleRepository.save(vehicle);
	}

	private void assertStaleRecordIsRejected(Runnable change, String changed) throws Exception {
		long id = createInvoice("Jordan Example");
		var edit = loadForm(id);
		var repeatVisit = savedInvoice(id, "Casey Sample");
		change.run();
		var before = savedState(id);

		edit.put("notes", "Stale");
		expectConflict(put(id, edit), changed);
		expectConflict(create(repeatVisit), changed);

		assertThat(savedState(id)).isEqualTo(before);
	}

	@Test
	void aCustomerChangedSinceItWasLoadedIsRejectedOnCreateAndUpdate() throws Exception {
		assertStaleRecordIsRejected(this::changeCustomerElsewhere, "customer");
	}

	@Test
	void aVehicleChangedSinceItWasLoadedIsRejectedOnCreateAndUpdate() throws Exception {
		assertStaleRecordIsRejected(this::changeVehicleElsewhere, "vehicle");
	}

	@Test
	void aPickedRecordWithoutItsVersionIsRejected() throws Exception {
		long id = createInvoice("Jordan Example");

		var noCustomerVersion = savedInvoice(id, "Casey Sample");
		noCustomerVersion.remove("customerVersion");
		expectConflict(create(noCustomerVersion), "customer");

		var noVehicleVersion = savedInvoice(id, "Casey Sample");
		noVehicleVersion.remove("vehicleVersion");
		expectConflict(update(id, noVehicleVersion), "vehicle");

		assertThat(invoiceRepository.count()).isEqualTo(1);
	}

	@Test
	void aCurrentPickedCustomerAndVehicleCanBeUsedOnANewInvoice() throws Exception {
		long id = createInvoice("Jordan Example");
		changeCustomerElsewhere();
		changeVehicleElsewhere();

		create(savedInvoice(id, "Casey Sample")).andExpect(status().isCreated());

		assertThat(customerRepository.count()).isEqualTo(1);
		assertThat(vehicleRepository.count()).isEqualTo(1);
	}

	@Test
	void updateWithoutTheInvoiceVersionIsReportedAgainstIt() throws Exception {
		long id = createInvoice("Jordan Example");

		put(id, twoLineInvoice("Casey Sample")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.version").exists());

		show(id).andExpect(jsonPath("$.customerName").value("Jordan Example"));
	}

	// The other save commits after this one has passed the version check.
	@Test
	void aSaveOvertakenBeforeItCommitsFails() throws Exception {
		long id = createInvoice("Jordan Example");
		var slow = invoiceService.findForm(id).orElseThrow();
		slow.getLineItems().get(0).setDescription("Slow");
		var fast = loadForm(id);
		lines(fast).get(0).put("description", "Fast");

		assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(transaction -> {
			invoiceService.update(id, slow);
			CompletableFuture.runAsync(() -> {
				try {
					put(id, fast).andExpect(status().isNoContent());
				}
				catch (Exception ex) {
					throw new IllegalStateException(ex);
				}
			}).join();
		})).isInstanceOf(OptimisticLockingFailureException.class);

		show(id).andExpect(jsonPath("$.lineItems[0].description").value("Fast"));
	}

	@Test
	void unknownInvoiceIsNotFoundWithoutAStackTrace() throws Exception {
		var body = mockMvc.perform(get("/api/invoices/999999").with(user("staff")))
			.andExpect(status().isNotFound())
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(body).doesNotContain("Exception").doesNotContain("at com.");
	}

	@Test
	void editingAnUnknownInvoiceIsNotFound() throws Exception {
		mockMvc.perform(get("/api/invoices/999999/form").with(user("staff"))).andExpect(status().isNotFound());
		update(999999, twoLineInvoice("Jordan Example")).andExpect(status().isNotFound());
	}

}
