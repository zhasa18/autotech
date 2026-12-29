package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class PrintLayoutTests {

	private static List<LineItemView> items(int count) {
		return IntStream.rangeClosed(1, count)
			.mapToObj(i -> new LineItemView(LineItemType.PART, "Part", "Item " + i, "1", false, 100, 100, null))
			.toList();
	}

	@Test
	void noItemsProduceOnePageOfTwelveBlankRows() {
		var pages = PrintLayout.paginate(List.of());

		assertThat(pages).hasSize(1);
		assertThat(pages.get(0).rows()).hasSize(12).allMatch(PrintRow::blank);
		assertThat(pages.get(0).first()).isTrue();
		assertThat(pages.get(0).last()).isTrue();
		assertThat(pages.get(0).pageCount()).isEqualTo(1);
	}

	@Test
	void exactlyTwelveItemsFillOneFullPageWithoutBlanks() {
		var pages = PrintLayout.paginate(items(12));

		assertThat(pages).hasSize(1);
		assertThat(pages.get(0).rows()).hasSize(12).noneMatch(PrintRow::blank);
	}

	@Test
	void thirteenthItemStartsASecondPagePaddedWithElevenBlankRows() {
		var pages = PrintLayout.paginate(items(13));

		assertThat(pages).hasSize(2);
		var second = pages.get(1);
		assertThat(second.rows()).hasSize(12);
		assertThat(second.rows().get(0).item().description()).isEqualTo("Item 13");
		assertThat(second.rows().stream().filter(PrintRow::blank)).hasSize(11);
	}

	@Test
	void rowNumbersContinueAcrossPages() {
		var pages = PrintLayout.paginate(items(13));

		assertThat(pages.get(0).rows()).extracting(PrintRow::number).containsExactlyElementsOf(range(1, 12));
		assertThat(pages.get(1).rows()).extracting(PrintRow::number).containsExactlyElementsOf(range(13, 24));
	}

	@Test
	void blankPaddingRowsAreFlaggedAndKeepTheirNumber() {
		var rows = PrintLayout.paginate(items(2)).get(0).rows();

		assertThat(rows.get(1).blank()).isFalse();
		assertThat(rows.get(2).blank()).isTrue();
		assertThat(rows.get(2).number()).isEqualTo(3);
	}

	@Test
	void twentyFiveItemsProduceThreePagesWithCorrectFlagsAndNumbers() {
		var pages = PrintLayout.paginate(items(25));

		assertThat(pages).hasSize(3);
		assertThat(pages).extracting(PrintPage::pageNumber).containsExactly(1, 2, 3);
		assertThat(pages).extracting(PrintPage::pageCount).containsExactly(3, 3, 3);
		assertThat(pages).extracting(PrintPage::first).containsExactly(true, false, false);
		assertThat(pages).extracting(PrintPage::last).containsExactly(false, false, true);
		assertThat(pages.get(2).rows().get(0).number()).isEqualTo(25);
		assertThat(pages.get(2).rows().stream().filter(PrintRow::blank)).hasSize(11);
	}

	private static List<Integer> range(int from, int to) {
		return IntStream.rangeClosed(from, to).boxed().toList();
	}

}
