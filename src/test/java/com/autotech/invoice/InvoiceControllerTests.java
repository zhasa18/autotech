package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import com.autotech.common.MoneyFormatter;
import com.autotech.common.SecurityConfig;
import com.autotech.settings.ShopSettingsService;
import com.autotech.settings.ShopSettingsView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(InvoiceController.class)
@Import({ SecurityConfig.class, MoneyFormatter.class })
class InvoiceControllerTests {

	@TestConfiguration
	static class FixedClockConfig {

		@Bean
		Clock clock() {
			// 22:30 on March 10 in Iowa but already March 11 in UTC.
			return Clock.fixed(Instant.parse("2026-03-11T03:30:00Z"), ZoneId.of("America/Chicago"));
		}

	}

	private final MockMvc mockMvc;

	@MockitoBean
	private InvoiceService invoiceService;

	@MockitoBean
	private ShopSettingsService shopSettingsService;

	@Autowired
	InvoiceControllerTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@BeforeEach
	void configuredShop() {
		given(shopSettingsService.current()).willReturn(
				new ShopSettingsView("Example Garage", "Fixing things", "1 Test Road, Sampletown", "(555) 555-0100"));
	}

	// Overrides replace defaults because MockMvc's param() appends a second value, which
	// Spring joins into "Jordan Example, " and so never fails validation.
	private static MockHttpServletRequestBuilder validSave(String... overrides) {
		var params = new LinkedHashMap<String, String>();
		params.put("customerName", "Jordan Example");
		params.put("invoiceDate", "2026-03-10");
		params.put("lineItems[0].type", "PART");
		params.put("lineItems[0].description", "Front bumper cover");
		params.put("lineItems[0].quantity", "1");
		params.put("lineItems[0].unitPrice", "45.50");
		for (int i = 0; i < overrides.length; i += 2) {
			params.put(overrides[i], overrides[i + 1]);
		}
		var request = post("/invoices").with(user("staff")).with(csrf());
		params.forEach((name, value) -> request.param(name, value));
		return request;
	}

	private static InvoiceForm modelForm(MvcResult result) {
		return (InvoiceForm) result.getModelAndView().getModel().get("invoiceForm");
	}

	@Test
	void newFormShowsTodaysDateFromTheClock() throws Exception {
		mockMvc.perform(get("/invoices/new").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(content().string(containsString("value=\"2026-03-10\"")));
	}

	@Test
	void unauthenticatedRequestRedirectsToLogin() throws Exception {
		mockMvc.perform(get("/invoices/new").accept(MediaType.TEXT_HTML))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login"));
	}

	@Test
	void validSubmissionCreatesTheInvoiceAndRedirectsToIt() throws Exception {
		given(invoiceService.create(any(InvoiceForm.class))).willReturn(42L);

		mockMvc.perform(validSave()).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/invoices/42"));

		var captor = ArgumentCaptor.forClass(InvoiceForm.class);
		verify(invoiceService).create(captor.capture());
		assertThat(captor.getValue().getCustomerName()).isEqualTo("Jordan Example");
		assertThat(captor.getValue().getInvoiceDate()).isEqualTo(LocalDate.of(2026, 3, 10));
		assertThat(captor.getValue().getLineItems()).hasSize(1);
		assertThat(captor.getValue().getLineItems().get(0).getUnitPrice())
			.isEqualByComparingTo(new BigDecimal("45.50"));
	}

	@Test
	void blankCustomerNameShowsFieldErrorAndSavesNothing() throws Exception {
		mockMvc.perform(validSave("customerName", " "))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(model().attributeHasFieldErrors("invoiceForm", "customerName"));

		verifyNoInteractions(invoiceService);
	}

	@Test
	void unitPriceWithThreeDecimalPlacesShowsFieldErrorOnThatLine() throws Exception {
		mockMvc.perform(validSave("lineItems[0].unitPrice", "12.345"))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(model().attributeHasFieldErrors("invoiceForm", "lineItems[0].unitPrice"));

		verifyNoInteractions(invoiceService);
	}

	@Test
	void nonNumericUnitPriceShowsFriendlyMessageInsteadOfFailing() throws Exception {
		mockMvc.perform(validSave("lineItems[0].unitPrice", "abc"))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(content().string(containsString("Enter a number like 45.50")));

		verifyNoInteractions(invoiceService);
	}

	@Test
	void nonNumericOdometerShowsMessageAndKeepsOtherEnteredValues() throws Exception {
		mockMvc.perform(validSave("odometer", "abc"))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(model().attributeHasFieldErrors("invoiceForm", "odometer"))
			.andExpect(content().string(containsString("Enter a whole number")))
			.andExpect(content().string(containsString("value=\"Jordan Example\"")));

		verifyNoInteractions(invoiceService);
	}

	@Test
	void addLineReturnsFormWithAnExtraLineAndNoErrors() throws Exception {
		var result = mockMvc.perform(validSave("customerName", "").param("addLine", "true"))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(model().hasNoErrors())
			.andReturn();

		assertThat(modelForm(result).getLineItems()).hasSize(2);
		verifyNoInteractions(invoiceService);
	}

	@Test
	void removeLineDropsTheChosenLineAndShowsNoErrors() throws Exception {
		var result = mockMvc
			.perform(validSave("customerName", "").param("lineItems[1].type", "LABOR")
				.param("lineItems[1].description", "Body work")
				.param("lineItems[1].quantity", "2")
				.param("lineItems[1].unitPrice", "85")
				.param("removeLine", "0"))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andExpect(model().hasNoErrors())
			.andReturn();

		assertThat(modelForm(result).getLineItems()).extracting(LineItemForm::getDescription)
			.containsExactly("Body work");
		verifyNoInteractions(invoiceService);
	}

	@Test
	void addLineKeepsTheValuesAlreadyEntered() throws Exception {
		mockMvc.perform(validSave().param("addLine", "true"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("value=\"Jordan Example\"")))
			.andExpect(content().string(containsString("value=\"Front bumper cover\"")));

		verifyNoInteractions(invoiceService);
	}

	@Test
	void removeLineWithOutOfRangeIndexLeavesTheLinesUnchanged() throws Exception {
		var result = mockMvc.perform(validSave().param("removeLine", "7"))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/form"))
			.andReturn();

		assertThat(modelForm(result).getLineItems()).extracting(LineItemForm::getDescription)
			.containsExactly("Front bumper cover");
		verifyNoInteractions(invoiceService);
	}

	@Test
	void requestWithBothAddLineAndRemoveLineIsTreatedAsAddLine() throws Exception {
		var result = mockMvc.perform(validSave().param("addLine", "true").param("removeLine", "0"))
			.andExpect(status().isOk())
			.andReturn();

		assertThat(modelForm(result).getLineItems()).hasSize(2);
		verifyNoInteractions(invoiceService);
	}

	@Test
	void lineIndexBeyondTheGrowLimitIsRejectedAsBadRequest() throws Exception {
		mockMvc.perform(validSave().param("lineItems[500].description", "x")).andExpect(status().isBadRequest());

		verifyNoInteractions(invoiceService);
	}

	@Test
	void failedSaveMarksInvalidFieldsAndShowsAnAlert() throws Exception {
		mockMvc.perform(validSave("customerName", " "))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("aria-invalid=\"true\"")))
			.andExpect(content().string(containsString("aria-describedby=\"customerName-error\"")))
			.andExpect(content().string(containsString("role=\"alert\"")));
	}

	@Test
	void unknownInvoiceReturnsNotFound() throws Exception {
		given(invoiceService.findView(99L)).willReturn(Optional.empty());

		mockMvc.perform(get("/invoices/99").with(user("staff"))).andExpect(status().isNotFound());
	}

	@Test
	void existingInvoiceIsRenderedWithFormattedMoney() throws Exception {
		var line = new LineItemView("Part", "Front bumper cover", "2", 4550, 9100, null);
		var invoiceView = new InvoiceView(7, 1001L, LocalDate.of(2026, 3, 10), "Jordan Example", null, null, null, 2015,
				"Honda", "Accord", null, null, null, "Card", null, List.of(line),
				new InvoiceTotals(9100, 0, 9100, 2000, 7100));
		given(invoiceService.findView(7L)).willReturn(Optional.of(invoiceView));

		mockMvc.perform(get("/invoices/7").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/show"))
			.andExpect(content().string(containsString("$45.50")))
			.andExpect(content().string(containsString("$91.00")))
			.andExpect(content().string(containsString("$71.00")));
	}

	private static InvoicePrintView printView(int lineCount) {
		var lines = java.util.stream.IntStream.rangeClosed(1, lineCount)
			.mapToObj(i -> new LineItemView("Part", "Front bumper cover", "2", 4550, 9100, null))
			.toList();
		var invoiceView = new InvoiceView(7, 1001L, LocalDate.of(2026, 3, 10), "Jordan Example", "(555) 010-1111", null,
				"2 Sample Lane", 2015, "Honda", "Accord", "ABC123", "1HGCM82633A004352", 42000, "Card",
				"Call when ready", lines, new InvoiceTotals(9100, 0, 9100, 2000, 7100));
		return new InvoicePrintView(invoiceView, PrintLayout.paginate(lines));
	}

	@Test
	void printPageRendersWhenOptionalFieldsAreMissing() throws Exception {
		var line = new LineItemView("Labor", "Paint touch-up", "1", 8500, 8500, null);
		var invoiceView = new InvoiceView(7, 1001L, LocalDate.of(2026, 3, 10), "Jordan Example", null, null, null, null,
				null, null, null, null, null, null, null, List.of(line), new InvoiceTotals(0, 8500, 8500, 0, 8500));
		given(invoiceService.findPrintView(7L))
			.willReturn(Optional.of(new InvoicePrintView(invoiceView, PrintLayout.paginate(List.of(line)))));
		given(shopSettingsService.current())
			.willReturn(new ShopSettingsView("Example Garage", null, "1 Test Street", "(555) 555-0100"));

		mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("INV-1001")))
			.andExpect(content().string(containsString("Paint touch-up")))
			.andExpect(content().string(not(containsString("Example Garage |"))));
	}

	@Test
	void printPageShowsInvoiceNumberShopAndTotalDue() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(1)));

		mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(view().name("invoice/print"))
			.andExpect(content().string(containsString("INV-1001")))
			.andExpect(content().string(containsString("Example Garage | Fixing things")))
			.andExpect(content().string(containsString("TOTAL DUE:")))
			.andExpect(content().string(containsString("42,000")))
			.andExpect(content().string(containsString("Mar 10, 2026")))
			.andExpect(content().string(containsString("$71.00")));
	}

	@Test
	void printPageWithUnconfiguredShopShowsSetupNoticeAndStillRendersInvoice() throws Exception {
		given(shopSettingsService.current()).willReturn(ShopSettingsView.empty());
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(1)));

		mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Shop details aren't set up yet.")))
			.andExpect(content().string(containsString("INV-1001")))
			.andExpect(content().string(containsString("TOTAL DUE:")));
	}

	@Test
	void printPageWithConfiguredShopHasNoSetupNotice() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(1)));

		mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andExpect(content().string(not(containsString("aren't set up yet"))));
	}

	@Test
	void printPageShowsVinAfterThePlateAndNoDiscountRow() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(1)));

		var html = mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(html.indexOf("ABC123")).isPositive().isLessThan(html.indexOf("1HGCM82633A004352"));
		assertThat(html).doesNotContain("Discount");
	}

	@Test
	void printPageTaxRowsHaveNoAmounts() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(1)));

		var html = mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andReturn()
			.getResponse()
			.getContentAsString();

		int taxRate = html.indexOf("Tax rate:");
		int totalDue = html.indexOf("TOTAL DUE:");
		assertThat(taxRate).isPositive().isLessThan(totalDue);
		assertThat(html.substring(taxRate, totalDue)).contains("Sales tax ($):").doesNotContainPattern("\\$\\d");
	}

	@Test
	void printPageBlankRowsDoNotShowZeroDollars() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(1)));

		mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(content().string(not(containsString("$0.00"))));
	}

	@Test
	void printPageWithThirteenItemsShowsPageNumbersAndTotalsOnlyOnce() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(Optional.of(printView(13)));

		var html = mockMvc.perform(get("/invoices/7/print").with(user("staff")))
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(html).contains("Page 2 of 2").contains("(continued)");
		assertThat(html.split("TOTAL DUE:", -1)).hasSize(2);
		assertThat(html.split("break-after-page", -1)).hasSize(2);
	}

	@Test
	void unknownInvoicePrintReturnsNotFound() throws Exception {
		given(invoiceService.findPrintView(99L)).willReturn(Optional.empty());

		mockMvc.perform(get("/invoices/99/print").with(user("staff"))).andExpect(status().isNotFound());
	}

	@Test
	void unauthenticatedPrintRequestRedirectsToLogin() throws Exception {
		mockMvc.perform(get("/invoices/7/print").accept(MediaType.TEXT_HTML))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login"));
	}

	@Test
	void postWithoutCsrfTokenIsForbidden() throws Exception {
		mockMvc.perform(post("/invoices").with(user("staff")).param("customerName", "Jordan Example"))
			.andExpect(status().isForbidden());

		verifyNoInteractions(invoiceService);
	}

}
