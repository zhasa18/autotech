package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.Map;

import com.autotech.TestcontainersConfiguration;
import com.autotech.customer.CustomerRepository;
import com.autotech.vehicle.VehicleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// Not @Transactional: each request must commit for real, as it does in production, so
// that a second request sees what the first one wrote.
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class InvoiceEditFlowTests {

	private final MockMvc mockMvc;

	private final InvoiceRepository invoiceRepository;

	private final VehicleRepository vehicleRepository;

	private final CustomerRepository customerRepository;

	@Autowired
	InvoiceEditFlowTests(MockMvc mockMvc, InvoiceRepository invoiceRepository, VehicleRepository vehicleRepository,
			CustomerRepository customerRepository) {
		this.mockMvc = mockMvc;
		this.invoiceRepository = invoiceRepository;
		this.vehicleRepository = vehicleRepository;
		this.customerRepository = customerRepository;
	}

	// Foreign keys point from invoice to vehicle and customer, so delete in that order.
	@AfterEach
	void cleanUp() {
		invoiceRepository.deleteAll();
		vehicleRepository.deleteAll();
		customerRepository.deleteAll();
	}

	private static MockHttpServletRequestBuilder form(String path, Map<String, String> params) {
		var request = post(path).with(user("staff")).with(csrf());
		params.forEach(request::param);
		return request;
	}

	private static Map<String, String> twoLineInvoice(String customerName) {
		var params = new LinkedHashMap<String, String>();
		params.put("customerName", customerName);
		params.put("vehicleMake", "Honda");
		params.put("vehicleModel", "Accord");
		params.put("invoiceDate", "2026-03-10");
		params.put("amountPaid", "20.00");
		params.put("lineItems[0].type", "PART");
		params.put("lineItems[0].description", "Front bumper cover");
		params.put("lineItems[0].quantity", "2");
		params.put("lineItems[0].unitPrice", "45.50");
		params.put("lineItems[1].type", "LABOR");
		params.put("lineItems[1].description", "Body work");
		params.put("lineItems[1].quantity", "1");
		params.put("lineItems[1].unitPrice", "85.00");
		return params;
	}

	private long createInvoice(String customerName) throws Exception {
		var location = mockMvc.perform(form("/invoices", twoLineInvoice(customerName)))
			.andExpect(status().is3xxRedirection())
			.andReturn()
			.getResponse()
			.getRedirectedUrl();
		return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
	}

	private String page(String path) throws Exception {
		return mockMvc.perform(get(path).with(user("staff")))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	@Test
	void editingAnInvoiceChangesItInPlaceWithoutCreatingADuplicate() throws Exception {
		long id = createInvoice("Jordan Example");
		long countBefore = invoiceRepository.count();

		mockMvc.perform(get("/invoices/" + id + "/edit").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("value=\"Jordan Example\"")))
			.andExpect(content().string(containsString("value=\"45.50\"")))
			.andExpect(content().string(containsString("value=\"85.00\"")))
			.andExpect(content().string(containsString("value=\"20.00\"")))
			.andExpect(content().string(containsString("name=\"_csrf\"")))
			.andExpect(content().string(containsString("action=\"/invoices/" + id + "\"")));

		var edited = twoLineInvoice("Casey Sample");
		edited.put("lineItems[0].unitPrice", "50.00");
		edited.put("amountPaid", "10.00");
		edited.keySet().removeIf(name -> name.startsWith("lineItems[1]"));
		mockMvc.perform(form("/invoices/" + id, edited))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/invoices/" + id));

		assertThat(invoiceRepository.count()).isEqualTo(countBefore);
		var html = page("/invoices/" + id);
		assertThat(html).contains("Casey Sample")
			.doesNotContain("Jordan Example")
			.doesNotContain("Body work")
			.contains("Front bumper cover")
			.contains("$100.00")
			.contains("$10.00")
			.contains("$90.00");
	}

	private int savedLineCount(long id) {
		return invoiceRepository.findWithDetailsById(id).orElseThrow().getLineItems().size();
	}

	@Test
	void editCanGrowAnInvoiceToThreeLinesAndShrinkItBackToOne() throws Exception {
		long id = createInvoice("Jordan Example");

		var grown = twoLineInvoice("Jordan Example");
		grown.put("lineItems[2].type", "PART");
		grown.put("lineItems[2].description", "Touch-up paint");
		grown.put("lineItems[2].quantity", "3");
		grown.put("lineItems[2].unitPrice", "10.00");
		mockMvc.perform(form("/invoices/" + id, grown)).andExpect(status().is3xxRedirection());

		assertThat(savedLineCount(id)).isEqualTo(3);
		assertThat(page("/invoices/" + id)).contains("Front bumper cover")
			.contains("Body work")
			.contains("Touch-up paint")
			.contains("$206.00")
			.contains("$186.00");

		var shrunk = twoLineInvoice("Jordan Example");
		shrunk.keySet().removeIf(name -> name.startsWith("lineItems[1]"));
		mockMvc.perform(form("/invoices/" + id, shrunk)).andExpect(status().is3xxRedirection());

		assertThat(savedLineCount(id)).isEqualTo(1);
		assertThat(page("/invoices/" + id)).contains("Front bumper cover")
			.doesNotContain("Body work")
			.doesNotContain("Touch-up paint")
			.contains("$91.00")
			.contains("$71.00");
		assertThat(invoiceRepository.count()).isEqualTo(1);
	}

	@Test
	void editCanRemoveTheVehicleAndThenAddItBack() throws Exception {
		long id = createInvoice("Jordan Example");
		assertThat(page("/invoices/" + id)).contains("Honda");

		var withoutVehicle = twoLineInvoice("Jordan Example");
		withoutVehicle.put("vehicleMake", "");
		withoutVehicle.put("vehicleModel", "");
		mockMvc.perform(form("/invoices/" + id, withoutVehicle)).andExpect(status().is3xxRedirection());

		assertThat(page("/invoices/" + id)).doesNotContain("Honda").doesNotContain("Accord");

		var withVehicle = twoLineInvoice("Jordan Example");
		withVehicle.put("vehicleMake", "Toyota");
		withVehicle.put("vehicleModel", "Camry");
		mockMvc.perform(form("/invoices/" + id, withVehicle)).andExpect(status().is3xxRedirection());

		assertThat(page("/invoices/" + id)).contains("Toyota").contains("Camry");
		assertThat(invoiceRepository.count()).isEqualTo(1);
	}

	@Test
	void invalidEditIsRedisplayedAndLeavesTheSavedInvoiceUntouched() throws Exception {
		long id = createInvoice("Jordan Example");

		var invalid = twoLineInvoice(" ");
		mockMvc.perform(form("/invoices/" + id, invalid))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("action=\"/invoices/" + id + "\"")));

		assertThat(page("/invoices/" + id)).contains("Jordan Example");
	}

	@Test
	void listShowsTheNewestInvoiceFirst() throws Exception {
		long older = createInvoice("Older Customer");
		long newer = createInvoice("Newer Customer");

		var html = page("/invoices");

		assertThat(html).contains("href=\"/invoices/" + older + "/edit\"")
			.contains("href=\"/invoices/" + newer + "/print\"");
		assertThat(html.indexOf("Newer Customer")).isPositive().isLessThan(html.indexOf("Older Customer"));
		assertThat(html).contains("Honda Accord").contains("$176.00").contains("$156.00");
	}

	@Test
	void unknownInvoiceShowsTheFriendlyPageWithoutAStackTrace() throws Exception {
		var html = mockMvc.perform(get("/invoices/999999").with(user("staff")))
			.andExpect(status().isNotFound())
			.andExpect(content().string(containsString("Page not found")))
			.andExpect(content().string(not(containsString("Exception"))))
			.andExpect(content().string(not(containsString("at com."))))
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(html).contains("href=\"/invoices\"");
	}

	@Test
	void editingAnUnknownInvoiceIsNotFound() throws Exception {
		mockMvc.perform(get("/invoices/999999/edit").with(user("staff"))).andExpect(status().isNotFound());
		mockMvc.perform(form("/invoices/999999", twoLineInvoice("Jordan Example"))).andExpect(status().isNotFound());
	}

}
