package com.autotech.invoice;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import com.autotech.common.StaleDataException;
import com.autotech.settings.ShopSettingsService;
import com.autotech.settings.ShopSettingsView;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * JSON API behind the React invoice pages. Validation failures answer 400 with an
 * {@code errors} map (see ApiExceptionHandler); an unknown id answers 404, and a save
 * from a stale form answers 409.
 */
@RestController
@RequestMapping("/api/invoices")
public class InvoiceApiController {

	private static final Logger log = LoggerFactory.getLogger(InvoiceApiController.class);

	static final int PAGE_SIZE = 25;

	private final InvoiceService invoiceService;

	private final Clock clock;

	private final ShopSettingsService shopSettingsService;

	public InvoiceApiController(InvoiceService invoiceService, Clock clock, ShopSettingsService shopSettingsService) {
		this.invoiceService = invoiceService;
		this.clock = clock;
		this.shopSettingsService = shopSettingsService;
	}

	@ExceptionHandler(InvoiceNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ProblemDetail invoiceNotFound(InvoiceNotFoundException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	// Another save committed between the version checks and this one's commit. It may
	// have changed the invoice, its customer or its vehicle.
	@ExceptionHandler({ OptimisticLockingFailureException.class, OptimisticLockException.class })
	@ResponseStatus(HttpStatus.CONFLICT)
	ProblemDetail concurrentSave(RuntimeException ex) {
		log.debug("Save rejected by a concurrent change", ex);
		return StaleDataException.concurrentSave().toProblemDetail();
	}

	// A page past the end returns the last page, so deleting or a stale link never shows
	// an empty table. The response says which page was actually returned.
	@GetMapping
	PageResponse<InvoiceSummary> list(@RequestParam(name = "page", defaultValue = "0") int page) {
		var invoices = invoiceService.list(pageRequest(page));
		if (invoices.getTotalPages() > 0 && invoices.getNumber() >= invoices.getTotalPages()) {
			invoices = invoiceService.list(pageRequest(invoices.getTotalPages() - 1));
		}
		return PageResponse.of(invoices);
	}

	private static PageRequest pageRequest(int page) {
		return PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, Invoice::getInvoiceNumber));
	}

	// Starting values for the new-invoice form. Today's date comes from the shop's clock
	// rather than the browser's, so it matches the shop's time zone.
	@GetMapping("/blank")
	InvoiceForm blank() {
		return InvoiceForm.blank(LocalDate.now(clock));
	}

	@PostMapping
	ResponseEntity<CreatedResponse> create(@Valid @RequestBody InvoiceForm form) {
		long id = invoiceService.create(form);
		return ResponseEntity.created(URI.create("/api/invoices/" + id)).body(new CreatedResponse(id));
	}

	@GetMapping("/{id}")
	InvoiceView show(@PathVariable long id) {
		return invoiceService.findView(id).orElseThrow(() -> new InvoiceNotFoundException(id));
	}

	@GetMapping("/{id}/form")
	EditFormResponse editForm(@PathVariable long id) {
		var form = invoiceService.findForm(id).orElseThrow(() -> new InvoiceNotFoundException(id));
		return new EditFormResponse(invoiceService.findFormattedNumber(id).orElse(null), form);
	}

	@PutMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void update(@PathVariable long id, @Valid @RequestBody InvoiceForm form) {
		invoiceService.update(id, form);
	}

	@GetMapping("/{id}/print")
	PrintResponse print(@PathVariable long id) {
		var view = invoiceService.findPrintView(id).orElseThrow(() -> new InvoiceNotFoundException(id));
		return new PrintResponse(view.invoice(), view.pages(), shopSettingsService.current());
	}

	record CreatedResponse(long id) {
	}

	record EditFormResponse(String formattedNumber, InvoiceForm form) {
	}

	record PrintResponse(InvoiceView invoice, List<PrintPage> pages, ShopSettingsView shop) {
	}

}
