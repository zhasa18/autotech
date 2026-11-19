package com.autotech.invoice;

import java.util.List;

public record PrintPage(int pageNumber, int pageCount, List<PrintRow> rows, boolean first, boolean last) {

}
