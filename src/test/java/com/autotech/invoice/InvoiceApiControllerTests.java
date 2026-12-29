package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.autotech.common.SecurityConfig;
import com.autotech.common.StaleDataException;
import com.autotech.settings.ShopSettingsService;
import com.autotech.settings.ShopSettingsView;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(InvoiceApiController.class)
@Import(SecurityConfig.class)
class InvoiceApiControllerTests {

	@TestConfiguration
	static class FixedClockConfig {

		@Bean
		Clock clock() {
			// 22:30 on March 10 in Iowa but already March 11 in UTC.
			return Clock.fixed(Instant.parse("2026-03-11T03:30:00Z"), ZoneId.of("America/Chicago"));
		}

	}

	private static final String VALID_LINE = """
			{"type": "PART", "description": "Front bumper cover", "quantity": "1", "unitPrice": "45.50"}""";

	private final MockMvc mockMvc;

	@MockitoBean
	private InvoiceService invoiceService;

	@MockitoBean
	private ShopSettingsService shopSettingsService;

	@Autowired
	InvoiceApiControllerTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	/**
	 * A valid invoice body; each override is a JSON member such as "customerName": "".
	 */
	private static String invoiceJson(String... overrides) {
		var members = new LinkedHashMap<String, String>();
		members.put("customerName", "\"Jordan Example\"");
		members.put("invoiceDate", "\"2026-03-10\"");
		members.put("lineItems", "[" + VALID_LINE + "]");
		for (int i = 0; i < overrides.length; i += 2) {
			members.put(overrides[i], overrides[i + 1]);
		}
		return members.entrySet()
			.stream()
			.map(member -> "\"" + member.getKey() + "\": " + member.getValue())
			.collect(Collectors.joining(", ", "{", "}"));
	}

	private static MockHttpServletRequestBuilder create(String json) {
		return post("/api/invoices").with(user("staff"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(json);
	}

	private static MockHttpServletRequestBuilder update(long id, String json) {
		return put("/api/invoices/" + id).with(user("staff"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(json);
	}

	@Test
	void blankFormHasTodaysDateFromTheShopClockAndOneLine() throws Exception {
		mockMvc.perform(get("/api/invoices/blank").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.invoiceDate").value("2026-03-10"))
			.andExpect(jsonPath("$.lineItems", hasSize(1)))
			.andExpect(jsonPath("$.lineItems[0].type").value("LABOR"));
	}

	@Test
	void unauthenticatedRequestIsUnauthorizedInsteadOfRedirected() throws Exception {
		mockMvc.perform(get("/api/invoices")).andExpect(status().isUnauthorized());
	}

	@Test
	void validInvoiceIsCreatedAndItsIdReturned() throws Exception {
		given(invoiceService.create(any(InvoiceForm.class))).willReturn(42L);

		mockMvc.perform(create(invoiceJson()))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", "/api/invoices/42"))
			.andExpect(jsonPath("$.id").value(42));

		var captor = ArgumentCaptor.forClass(InvoiceForm.class);
		verify(invoiceService).create(captor.capture());
		assertThat(captor.getValue().getCustomerName()).isEqualTo("Jordan Example");
		assertThat(captor.getValue().getInvoiceDate()).isEqualTo(LocalDate.of(2026, 3, 10));
		assertThat(captor.getValue().getLineItems().get(0).getUnitPrice())
			.isEqualByComparingTo(new BigDecimal("45.50"));
	}

	@Test
	void blankCustomerNameIsReportedAgainstThatFieldAndNothingIsSaved() throws Exception {
		mockMvc.perform(create(invoiceJson("customerName", "\"\"")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Please fix the highlighted fields."))
			.andExpect(jsonPath("$.errors.customerName").exists());
		verifyNoInteractions(invoiceService);
	}

	@Test
	void unitPriceWithThreeDecimalPlacesIsReportedOnThatLine() throws Exception {
		var line = VALID_LINE.replace("45.50", "45.505");
		mockMvc.perform(create(invoiceJson("lineItems", "[" + line + "]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors['lineItems[0].unitPrice']")
				.value("Enter a price up to 999999.99 with at most 2 decimal places"));
	}

	@Test
	void invalidVinIsRejected() throws Exception {
		mockMvc.perform(create(invoiceJson("vehicleVin", "\"1HGCM82633A00435I\"")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.vehicleVin").value("VIN must be 17 letters/digits (no I, O or Q)"));
		verifyNoInteractions(invoiceService);
	}

	@Test
	void negativeUnitPriceAndAmountPaidAreRejected() throws Exception {
		var line = VALID_LINE.replace("45.50", "-1");
		mockMvc.perform(create(invoiceJson("lineItems", "[" + line + "]", "amountPaid", "\"-5\"")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors['lineItems[0].unitPrice']").exists())
			.andExpect(jsonPath("$.errors.amountPaid").exists());
		verifyNoInteractions(invoiceService);
	}

	@Test
	void nonNumericUnitPriceGetsAFriendlyMessageOnThatLine() throws Exception {
		var line = VALID_LINE.replace("45.50", "abc");
		mockMvc.perform(create(invoiceJson("lineItems", "[" + VALID_LINE + ", " + line + "]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors['lineItems[1].unitPrice']").value("Enter a number like 45.50"));
		verifyNoInteractions(invoiceService);
	}

	@Test
	void nonNumericOdometerAsksForAWholeNumber() throws Exception {
		mockMvc.perform(create(invoiceJson("odometer", "\"lots\"")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.odometer").value("Enter a whole number"));
	}

	@Test
	void invoiceWithoutLinesIsRejected() throws Exception {
		mockMvc.perform(create(invoiceJson("lineItems", "[]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.lineItems").value("Add at least one line item"));
	}

	@Test
	void aNullLineItemIsRejectedNotACrash() throws Exception {
		mockMvc.perform(create(invoiceJson("lineItems", "[null]"))).andExpect(status().isBadRequest());
		then(invoiceService).shouldHaveNoInteractions();
	}

	@Test
	void flatLaborOnlyInvoiceIsCreated() throws Exception {
		given(invoiceService.create(any(InvoiceForm.class))).willReturn(42L);
		var line = """
				{"type": "LABOR", "description": "Body repair", "flat": true, "unitPrice": "427.00"}""";

		mockMvc.perform(create(invoiceJson("lineItems", "[" + line + "]"))).andExpect(status().isCreated());

		var captor = ArgumentCaptor.forClass(InvoiceForm.class);
		verify(invoiceService).create(captor.capture());
		assertThat(captor.getValue().getLineItems()).singleElement().satisfies(item -> {
			assertThat(item.isFlat()).isTrue();
			assertThat(item.getQuantity()).isNull();
		});
	}

	@Test
	void missingQuantityOnALineThatIsNotFlatIsReportedOnThatLine() throws Exception {
		var line = VALID_LINE.replace("\"quantity\": \"1\", ", "");
		mockMvc.perform(create(invoiceJson("lineItems", "[" + line + "]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors['lineItems[0].quantity']").value("Enter a quantity"));
		verifyNoInteractions(invoiceService);
	}

	@Test
	void invoiceWithMoreThanOneHundredLinesIsRejected() throws Exception {
		var lines = IntStream.range(0, 101).mapToObj(i -> VALID_LINE).collect(Collectors.joining(",", "[", "]"));
		mockMvc.perform(create(invoiceJson("lineItems", lines)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.lineItems").value("An invoice can have at most 100 line items"));
		verifyNoInteractions(invoiceService);
	}

	@Test
	void malformedJsonIsABadRequest() throws Exception {
		mockMvc.perform(create("{not json")).andExpect(status().isBadRequest());
		verifyNoInteractions(invoiceService);
	}

	@Test
	void postWithoutCsrfTokenIsForbidden() throws Exception {
		mockMvc
			.perform(post("/api/invoices").with(user("staff"))
				.contentType(MediaType.APPLICATION_JSON)
				.content(invoiceJson()))
			.andExpect(status().isForbidden());
		verifyNoInteractions(invoiceService);
	}

	private static InvoiceView invoiceView(List<LineItemView> lines) {
		return new InvoiceView(7, 1001L, LocalDate.of(2026, 3, 10), "Jordan Example", "(555) 010-1111", null,
				"2 Sample Lane", 2015, "Honda", "Accord", "EX", "ABC123", "1HGCM82633A004352", 42000, "Card",
				"Call when ready", lines, new InvoiceTotals(9100, 0, 9100, 2000, 7100));
	}

	private static final LineItemView LINE = new LineItemView(LineItemType.PART, "Part", "Front bumper cover", "2",
			false, 4550, 9100, null);

	@Test
	void showReturnsTheInvoiceWithItsNumberAndTotalsInCents() throws Exception {
		given(invoiceService.findView(7L)).willReturn(Optional.of(invoiceView(List.of(LINE))));

		mockMvc.perform(get("/api/invoices/7").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.formattedNumber").value("INV-1001"))
			.andExpect(jsonPath("$.invoiceDate").value("2026-03-10"))
			.andExpect(jsonPath("$.lineItems[0].unitPriceCents").value(4550))
			.andExpect(jsonPath("$.totals.balanceCents").value(7100));
	}

	@Test
	void unknownInvoiceIsNotFound() throws Exception {
		given(invoiceService.findView(99L)).willReturn(Optional.empty());

		mockMvc.perform(get("/api/invoices/99").with(user("staff")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Invoice 99 not found"));
	}

	@Test
	void printReturnsPagesAndShopDetails() throws Exception {
		var lines = IntStream.range(0, 13).mapToObj(i -> LINE).toList();
		var view = invoiceView(lines);
		given(invoiceService.findPrintView(7L))
			.willReturn(Optional.of(new InvoicePrintView(view, PrintLayout.paginate(lines))));
		given(shopSettingsService.current())
			.willReturn(new ShopSettingsView("Example Garage", "Fixing things", "1 Test Road", "(555) 555-0100"));

		mockMvc.perform(get("/api/invoices/7/print").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.invoice.formattedNumber").value("INV-1001"))
			.andExpect(jsonPath("$.pages", hasSize(2)))
			.andExpect(jsonPath("$.pages[0].first").value(true))
			.andExpect(jsonPath("$.pages[1].last").value(true))
			.andExpect(jsonPath("$.shop.name").value("Example Garage"))
			.andExpect(jsonPath("$.shop.configured").value(true));
	}

	@Test
	void printWithUnconfiguredShopSaysSo() throws Exception {
		given(invoiceService.findPrintView(7L)).willReturn(
				Optional.of(new InvoicePrintView(invoiceView(List.of(LINE)), PrintLayout.paginate(List.of(LINE)))));
		given(shopSettingsService.current()).willReturn(ShopSettingsView.empty());

		mockMvc.perform(get("/api/invoices/7/print").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.shop.configured").value(false));
	}

	@Test
	void unknownInvoicePrintIsNotFound() throws Exception {
		given(invoiceService.findPrintView(99L)).willReturn(Optional.empty());

		mockMvc.perform(get("/api/invoices/99/print").with(user("staff"))).andExpect(status().isNotFound());
	}

	private static InvoiceSummary summary(long id, long number, String customer) {
		return new InvoiceSummary(id, InvoiceNumbers.format(number), LocalDate.of(2026, 3, 10), customer, null, 9100,
				7100);
	}

	@Test
	void listReturnsRowsInServiceOrderWithPageInfo() throws Exception {
		var rows = List.of(summary(8, 1002, "Casey Sample"), summary(7, 1001, "Jordan Example"));
		given(invoiceService.list(any(Pageable.class))).willReturn(new PageImpl<>(rows, PageRequest.of(1, 25), 60));

		mockMvc.perform(get("/api/invoices").param("page", "1").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].formattedNumber").value("INV-1002"))
			.andExpect(jsonPath("$.content[1].id").value(7))
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.totalPages").value(3))
			.andExpect(jsonPath("$.totalElements").value(60));
	}

	@Test
	void listAsksTheServiceForTwentyFiveNewestFirst() throws Exception {
		given(invoiceService.list(any(Pageable.class)))
			.willReturn(new PageImpl<>(List.of(), PageRequest.of(2, 25), 60));

		mockMvc.perform(get("/api/invoices").param("page", "2").with(user("staff"))).andExpect(status().isOk());

		var captor = ArgumentCaptor.forClass(Pageable.class);
		verify(invoiceService).list(captor.capture());
		assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
		assertThat(captor.getValue().getPageSize()).isEqualTo(25);
		assertThat(captor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "invoiceNumber"));
	}

	@Test
	void listPastTheEndReturnsTheLastPage() throws Exception {
		given(invoiceService.list(PageRequest.of(500, 25, Sort.by(Sort.Direction.DESC, "invoiceNumber"))))
			.willReturn(new PageImpl<>(List.of(), PageRequest.of(500, 25), 30));
		given(invoiceService.list(PageRequest.of(1, 25, Sort.by(Sort.Direction.DESC, "invoiceNumber"))))
			.willReturn(new PageImpl<>(List.of(summary(7, 1001, "Jordan Example")), PageRequest.of(1, 25), 30));

		mockMvc.perform(get("/api/invoices").param("page", "500").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.content", hasSize(1)));
	}

	@Test
	void listClampsANegativePageToTheFirstPage() throws Exception {
		given(invoiceService.list(any(Pageable.class))).willReturn(new PageImpl<>(List.of()));

		mockMvc.perform(get("/api/invoices").param("page", "-4").with(user("staff"))).andExpect(status().isOk());

		var captor = ArgumentCaptor.forClass(Pageable.class);
		verify(invoiceService).list(captor.capture());
		assertThat(captor.getValue().getPageNumber()).isZero();
	}

	@Test
	void editFormReturnsTheSavedValuesAndInvoiceNumber() throws Exception {
		var form = InvoiceForm.blank(LocalDate.of(2026, 3, 10));
		form.setCustomerName("Jordan Example");
		given(invoiceService.findForm(7L)).willReturn(Optional.of(form));
		given(invoiceService.findFormattedNumber(7L)).willReturn(Optional.of("INV-1001"));

		mockMvc.perform(get("/api/invoices/7/form").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.formattedNumber").value("INV-1001"))
			.andExpect(jsonPath("$.form.customerName").value("Jordan Example"))
			.andExpect(jsonPath("$.form.invoiceDate").value("2026-03-10"));
	}

	@Test
	void editFormForUnknownInvoiceIsNotFound() throws Exception {
		given(invoiceService.findForm(99L)).willReturn(Optional.empty());

		mockMvc.perform(get("/api/invoices/99/form").with(user("staff"))).andExpect(status().isNotFound());
	}

	@Test
	void validUpdateIsSavedAndAnswersNoContent() throws Exception {
		mockMvc.perform(update(7, invoiceJson("customerName", "\"Casey Sample\""))).andExpect(status().isNoContent());

		var captor = ArgumentCaptor.forClass(InvoiceForm.class);
		verify(invoiceService).update(eq(7L), captor.capture());
		assertThat(captor.getValue().getCustomerName()).isEqualTo("Casey Sample");
	}

	@Test
	void invalidUpdateChangesNothing() throws Exception {
		mockMvc.perform(update(7, invoiceJson("customerName", "\"\""))).andExpect(status().isBadRequest());
		verifyNoInteractions(invoiceService);
	}

	@Test
	void staleUpdateIsAConflictProblemDetail() throws Exception {
		doThrow(StaleDataException.customer()).when(invoiceService).update(anyLong(), any(InvoiceForm.class));

		mockMvc.perform(update(7, invoiceJson()))
			.andExpect(status().isConflict())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(409))
			.andExpect(jsonPath("$.title").value("This customer was changed by someone else"))
			.andExpect(jsonPath("$.detail").value("Their details changed after you loaded them. "
					+ "Reload to see the latest version, then make your change again."));
	}

	@Test
	void aSaveThatLosesARaceAtCommitIsAConflict() throws Exception {
		doThrow(new OptimisticLockingFailureException("row changed")).when(invoiceService)
			.update(anyLong(), any(InvoiceForm.class));

		mockMvc.perform(update(7, invoiceJson()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("Someone else saved a change at the same time"));
	}

	@Test
	void updateOfUnknownInvoiceIsNotFound() throws Exception {
		doThrow(new InvoiceNotFoundException(99L)).when(invoiceService).update(anyLong(), any(InvoiceForm.class));

		mockMvc.perform(update(99, invoiceJson())).andExpect(status().isNotFound());
	}

}
