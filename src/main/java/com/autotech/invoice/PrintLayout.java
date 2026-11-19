package com.autotech.invoice;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits line items into fixed-size printed pages, padding the last page with blank rows
 * so every page looks like the paper invoice.
 */
public final class PrintLayout {

	public static final int ROWS_PER_PAGE = 12;

	private PrintLayout() {
	}

	public static List<PrintPage> paginate(List<LineItemView> items) {
		// An invoice with no items still prints one empty page.
		int pageCount = Math.max(1, (items.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
		var pages = new ArrayList<PrintPage>(pageCount);
		for (int page = 0; page < pageCount; page++) {
			var rows = new ArrayList<PrintRow>(ROWS_PER_PAGE);
			for (int slot = 0; slot < ROWS_PER_PAGE; slot++) {
				int index = page * ROWS_PER_PAGE + slot;
				rows.add(new PrintRow(index + 1, index < items.size() ? items.get(index) : null));
			}
			pages.add(new PrintPage(page + 1, pageCount, List.copyOf(rows), page == 0, page == pageCount - 1));
		}
		return List.copyOf(pages);
	}

}
