package com.autotech.invoice;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import com.autotech.settings.ShopSettingsService;
import jakarta.validation.Valid;
import org.springframework.beans.InvalidPropertyException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/invoices")
public class InvoiceController {

	private static final String FORM_VIEW = "invoice/form";

	private static final int MAX_LINE_ITEMS = 100;

	private final InvoiceService invoiceService;

	private final Clock clock;

	private final ShopSettingsService shopSettingsService;

	public InvoiceController(InvoiceService invoiceService, Clock clock, ShopSettingsService shopSettingsService) {
		this.invoiceService = invoiceService;
		this.clock = clock;
		this.shopSettingsService = shopSettingsService;
	}

	@ModelAttribute("lineItemTypes")
	List<LineItemType> lineItemTypes() {
		return List.of(LineItemType.values());
	}

	@ModelAttribute("paymentMethods")
	List<PaymentMethod> paymentMethods() {
		return List.of(PaymentMethod.values());
	}

	// Caps how many blank rows a crafted lineItems[n] parameter can make Spring allocate.
	@InitBinder("invoiceForm")
	void limitCollectionGrowth(WebDataBinder binder) {
		binder.setAutoGrowCollectionLimit(MAX_LINE_ITEMS);
	}

	// Thrown when a crafted parameter such as lineItems[500] is beyond the grow limit.
	@ExceptionHandler(InvalidPropertyException.class)
	ResponseEntity<Void> invalidFormProperty() {
		return ResponseEntity.badRequest().build();
	}

	@GetMapping("/new")
	String newInvoice(Model model) {
		model.addAttribute("invoiceForm", InvoiceForm.blank(LocalDate.now(clock)));
		return FORM_VIEW;
	}

	// The BindingResult parameters on the two row handlers are required even though they
	// are unused: without one, a type mismatch (e.g. "abc" as a price) would throw
	// instead of letting the user keep editing. The stale BindingResult is removed so
	// Spring registers a fresh one and no validation errors are shown.
	@PostMapping(params = "addLine")
	String addLine(@ModelAttribute("invoiceForm") InvoiceForm form, BindingResult result, Model model) {
		form.addLine();
		model.asMap().remove(BindingResult.MODEL_KEY_PREFIX + "invoiceForm");
		return FORM_VIEW;
	}

	@PostMapping(params = { "removeLine", "!addLine" })
	String removeLine(@ModelAttribute("invoiceForm") InvoiceForm form, BindingResult result,
			@RequestParam("removeLine") int index, Model model) {
		form.removeLine(index);
		model.asMap().remove(BindingResult.MODEL_KEY_PREFIX + "invoiceForm");
		return FORM_VIEW;
	}

	@PostMapping
	String save(@Valid @ModelAttribute("invoiceForm") InvoiceForm form, BindingResult result) {
		if (result.hasErrors()) {
			return FORM_VIEW;
		}
		long id = invoiceService.create(form);
		return "redirect:/invoices/" + id;
	}

	@GetMapping("/{id}")
	String show(@PathVariable long id, Model model) {
		var view = invoiceService.findView(id).orElseThrow(() -> new InvoiceNotFoundException(id));
		model.addAttribute("invoice", view);
		return "invoice/show";
	}

	@GetMapping("/{id}/print")
	String print(@PathVariable long id, Model model) {
		var view = invoiceService.findPrintView(id).orElseThrow(() -> new InvoiceNotFoundException(id));
		model.addAttribute("invoice", view.invoice());
		model.addAttribute("pages", view.pages());
		model.addAttribute("shop", shopSettingsService.current());
		return "invoice/print";
	}

}
