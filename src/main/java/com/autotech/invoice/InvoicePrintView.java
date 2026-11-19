package com.autotech.invoice;

import java.util.List;

/**
 * An invoice together with its line items already split into printed pages.
 */
public record InvoicePrintView(InvoiceView invoice, List<PrintPage> pages) {

}
