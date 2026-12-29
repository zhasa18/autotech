package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

class InvoiceFormTests {

	private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);

	private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

	private static final Validator VALIDATOR = FACTORY.getValidator();

	@AfterAll
	static void closeFactory() {
		FACTORY.close();
	}

	private static LineItemForm line(String description) {
		return line(description, new BigDecimal("45.50"));
	}

	private static LineItemForm line(String description, BigDecimal unitPrice) {
		var line = new LineItemForm();
		line.setType(LineItemType.PART);
		line.setDescription(description);
		line.setQuantity(BigDecimal.ONE);
		line.setUnitPrice(unitPrice);
		return line;
	}

	private static InvoiceForm form(String customerName, String vin, List<LineItemForm> lines) {
		var form = new InvoiceForm();
		form.setCustomerName(customerName);
		form.setVehicleYear(2015);
		form.setVehicleMake("Honda");
		form.setVehicleModel("Accord");
		form.setVehiclePlate("ABC123");
		form.setVehicleVin(vin);
		form.setInvoiceDate(TODAY);
		form.setOdometer(1000);
		form.setPaymentMethod(PaymentMethod.CASH);
		form.setLineItems(lines);
		return form;
	}

	private static InvoiceForm validForm() {
		return form("Jordan Example", "1HGCM82633A004352", List.of(line("Front bumper cover")));
	}

	@Test
	void blankFormHasOneEmptyLaborLineAndTheGivenDate() {
		var form = InvoiceForm.blank(TODAY);

		assertThat(form.getInvoiceDate()).isEqualTo(TODAY);
		assertThat(form.getLineItems()).hasSize(1);
		assertThat(form.getLineItems().get(0).getDescription()).isEmpty();
		assertThat(form.getLineItems().get(0).getType()).isEqualTo(LineItemType.LABOR);
		assertThat(form.getLineItems().get(0).isFlat()).isFalse();
	}

	@Test
	void addLineAppendsAnEmptyLine() {
		var form = InvoiceForm.blank(TODAY);

		form.addLine(LineItemType.PART);

		assertThat(form.getLineItems()).extracting(LineItemForm::getType)
			.containsExactly(LineItemType.LABOR, LineItemType.PART);
	}

	@Test
	void nullLineListIsTreatedAsEmpty() {
		assertThat(form("Jordan Example", null, null).getLineItems()).isEmpty();
	}

	@Test
	void validFormHasNoViolations() {
		assertThat(VALIDATOR.validate(validForm())).isEmpty();
	}

	@Test
	void blankCustomerNameIsRejected() {
		var violations = VALIDATOR.validate(form("  ", null, List.of(line("Bolt"))));

		assertThat(violations).extracting(v -> v.getPropertyPath().toString()).containsExactly("customerName");
	}

	@Test
	void unitPriceWithThreeDecimalPlacesIsRejected() {
		var badLine = line("Bolt", new BigDecimal("12.345"));

		var violations = VALIDATOR.validate(form("Jordan Example", null, List.of(badLine)));

		assertThat(violations).extracting(v -> v.getPropertyPath().toString())
			.containsExactly("lineItems[0].unitPrice");
	}

	private static List<String> violatedPaths(InvoiceForm form) {
		return VALIDATOR.validate(form).stream().map(v -> v.getPropertyPath().toString()).toList();
	}

	private static InvoiceForm formWithLine(LineItemForm line) {
		return form("Jordan Example", null, List.of(line));
	}

	@Test
	void quantityOfTenThousandIsRejected() {
		var badLine = line("Bolt");
		badLine.setQuantity(new BigDecimal("10000"));

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].quantity");
	}

	@Test
	void quantityOfZeroIsRejected() {
		var badLine = line("Bolt");
		badLine.setQuantity(BigDecimal.ZERO);

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].quantity");
	}

	@Test
	void quantityWithThreeDecimalPlacesIsRejected() {
		var badLine = line("Bolt");
		badLine.setQuantity(new BigDecimal("1.234"));

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].quantity");
	}

	@Test
	void missingQuantityIsRejectedUnlessTheLineIsFlat() {
		var badLine = line("Bolt");
		badLine.setQuantity(null);

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].quantity");
	}

	@Test
	void flatLineNeedsNoQuantity() {
		var flatLine = line("Body repair");
		flatLine.setFlat(true);
		flatLine.setQuantity(null);

		assertThat(VALIDATOR.validate(formWithLine(flatLine))).isEmpty();
	}

	@Test
	void flatLineStillNeedsAUnitPrice() {
		var flatLine = line("Body repair", null);
		flatLine.setFlat(true);
		flatLine.setQuantity(null);

		assertThat(violatedPaths(formWithLine(flatLine))).containsExactly("lineItems[0].unitPrice");
	}

	@Test
	void unitPriceOfOneMillionIsRejected() {
		var badLine = line("Bolt", new BigDecimal("1000000"));

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].unitPrice");
	}

	@Test
	void largestAllowedQuantityAndUnitPriceAreAccepted() {
		var maxLine = line("Bolt", new BigDecimal("999999.99"));
		maxLine.setQuantity(new BigDecimal("9999.99"));

		assertThat(VALIDATOR.validate(formWithLine(maxLine))).isEmpty();
	}

	@Test
	void negativeAmountPaidIsRejected() {
		var form = validForm();
		form.setAmountPaid(new BigDecimal("-1.00"));

		assertThat(violatedPaths(form)).containsExactly("amountPaid");
	}

	@Test
	void amountPaidOfTenMillionIsRejected() {
		var form = validForm();
		form.setAmountPaid(new BigDecimal("10000000"));

		assertThat(violatedPaths(form)).containsExactly("amountPaid");
	}

	@Test
	void descriptionOfThreeHundredOneCharactersIsRejected() {
		var badLine = line("x".repeat(301));

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].description");
	}

	@Test
	void invalidEmailIsRejected() {
		var form = validForm();
		form.setCustomerEmail("not-an-email");

		assertThat(violatedPaths(form)).containsExactly("customerEmail");
	}

	@Test
	void vehicleYearBefore1900IsRejected() {
		var form = validForm();
		form.setVehicleYear(1899);

		assertThat(violatedPaths(form)).containsExactly("vehicleYear");
	}

	@Test
	void nullLineTypeIsRejected() {
		var badLine = line("Bolt");
		badLine.setType(null);

		assertThat(violatedPaths(formWithLine(badLine))).containsExactly("lineItems[0].type");
	}

	@Test
	void nullInvoiceDateIsRejected() {
		var form = validForm();
		form.setInvoiceDate(null);

		assertThat(violatedPaths(form)).containsExactly("invoiceDate");
	}

	@Test
	void vinWithSixteenCharactersIsRejected() {
		var violations = VALIDATOR.validate(form("Jordan Example", "1HGCM82633A00435", List.of(line("Bolt"))));

		assertThat(violations).extracting(v -> v.getPropertyPath().toString()).containsExactly("vehicleVin");
	}

	@Test
	void vinContainingTheLetterOIsRejected() {
		var violations = VALIDATOR.validate(form("Jordan Example", "1HGCM82633A00435O", List.of(line("Bolt"))));

		assertThat(violations).hasSize(1);
	}

	@Test
	void lowercaseVinIsAccepted() {
		assertThat(VALIDATOR.validate(form("Jordan Example", "1hgcm82633a004352", List.of(line("Bolt"))))).isEmpty();
	}

	@Test
	void emptyVinIsAccepted() {
		assertThat(VALIDATOR.validate(form("Jordan Example", "", List.of(line("Bolt"))))).isEmpty();
	}

	@Test
	void emptyLineListIsRejected() {
		var violations = VALIDATOR.validate(form("Jordan Example", null, List.of()));

		assertThat(violations).extracting(v -> v.getPropertyPath().toString()).containsExactly("lineItems");
	}

}
