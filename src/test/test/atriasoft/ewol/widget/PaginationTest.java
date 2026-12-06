/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The pagination: the list of pages with its ellipses, the keys, PAGE_CHANGE for the user only, the page sizes. */
class PaginationTest {
	private static final int E = Pagination.ELLIPSIS;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ETranslate.setLanguage(null);
		HeadlessUi.reset();
	}

	/** The buttons are built again at each change: take the last one (the next page) from the screen each time. */
	private static Button lastButton(final HeadlessUi ui) {
		final List<Button> buttons = ui.findAll(Button.class);
		return buttons.get(buttons.size() - 1);
	}

	private static HeadlessUi show(final Pagination pagination) {
		return HeadlessUi.show(() -> Window.create("Pagination").size(700, 200).content(pagination));
	}

	@Test
	void fewPagesAreAllListed() {
		assertEquals(List.of(1), Pagination.pageItems(1, 1, 1));
		assertEquals(List.of(1, 2), Pagination.pageItems(1, 2, 1));
		assertEquals(List.of(1, 2), Pagination.pageItems(2, 2, 1));
		assertEquals(List.of(1, 2, 3), Pagination.pageItems(2, 3, 1));
		assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), Pagination.pageItems(4, 7, 1));
		assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), Pagination.pageItems(1, 7, 1));
		assertEquals(List.of(), Pagination.pageItems(1, 0, 1));
	}

	@Test
	void manyPagesGetEllipses() {
		assertEquals(List.of(1, 2, 3, 4, 5, E, 20), Pagination.pageItems(1, 20, 1));
		assertEquals(List.of(1, 2, 3, 4, 5, E, 20), Pagination.pageItems(3, 20, 1));
		assertEquals(List.of(1, E, 4, 5, 6, E, 20), Pagination.pageItems(5, 20, 1));
		assertEquals(List.of(1, E, 9, 10, 11, E, 20), Pagination.pageItems(10, 20, 1));
		assertEquals(List.of(1, E, 16, 17, 18, 19, 20), Pagination.pageItems(18, 20, 1));
		assertEquals(List.of(1, E, 16, 17, 18, 19, 20), Pagination.pageItems(20, 20, 1));
		assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, E, 20), Pagination.pageItems(1, 20, 2));
		assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, E, 20), Pagination.pageItems(5, 20, 2));
		assertEquals(List.of(1, E, 4, 5, 6, 7, 8, E, 20), Pagination.pageItems(6, 20, 2));
		// never twice the same page, in order, 1 and the last always there
		for (int count = 1; count <= 30; count++) {
			for (int page = 1; page <= count; page++) {
				final List<Integer> items = Pagination.pageItems(page, count, 1);
				assertEquals(1, items.get(0));
				assertEquals(count, items.get(items.size() - 1));
				assertTrue(items.contains(page), "page " + page + " of " + count + " is shown: " + items);
				int last = 0;
				for (final int item : items) {
					if (item != E) {
						assertTrue(item > last, items.toString());
						last = item;
					}
				}
			}
		}
	}

	@Test
	void aClickEmitsTheNewPageOnly() {
		final List<Integer> events = new ArrayList<>();
		final Pagination pagination = Pagination.create().pageCount(20).page(5).onPageChange(events::add);
		final HeadlessUi ui = show(pagination);
		ui.click(ui.button("6"));
		assertEquals(6, pagination.getPage());
		assertEquals(List.of(6), events);
		assertTrue(ui.button("6").isChecked());
		ui.click(ui.button("6"));
		assertEquals(List.of(6), events, "the page it is on: no event");
		ui.checkLayout();
	}

	@Test
	void theSettersNeverEmitAndClamp() {
		final List<Integer> events = new ArrayList<>();
		final Pagination pagination = Pagination.create().onPageChange(events::add);
		final HeadlessUi ui = show(pagination);
		pagination.setPageCount(10);
		pagination.setPage(4);
		ui.frame();
		assertEquals(4, pagination.getPage());
		pagination.setPage(99);
		assertEquals(10, pagination.getPage());
		pagination.setPage(-3);
		assertEquals(1, pagination.getPage());
		pagination.setPage(8);
		pagination.setPageCount(5);
		assertEquals(5, pagination.getPage(), "the page follows the count");
		assertEquals(List.of(), events);
	}

	@Test
	void theKeysGoToThePreviousNextFirstAndLastPage() {
		final List<Integer> events = new ArrayList<>();
		final Pagination pagination = Pagination.create().pageCount(20).page(5).onPageChange(events::add);
		final HeadlessUi ui = show(pagination);
		ui.button("5").requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(6, pagination.getPage());
		assertSame(ui.button("6"), ui.getFocusedWidget(), "the focus follows the page");
		ui.press("left");
		ui.press("left");
		assertEquals(4, pagination.getPage());
		ui.press("end");
		assertEquals(20, pagination.getPage());
		ui.press("right");
		assertEquals(20, pagination.getPage());
		ui.press("home");
		assertEquals(1, pagination.getPage());
		ui.press("left");
		assertEquals(1, pagination.getPage());
		assertEquals(List.of(6, 5, 4, 20, 1), events);
	}

	@Test
	void thePreviousAndNextButtonsStopAtTheEdges() {
		final List<Integer> events = new ArrayList<>();
		final Pagination pagination = Pagination.create().pageCount(3).onPageChange(events::add);
		final HeadlessUi ui = show(pagination);
		assertTrue(ui.findAll(Button.class).get(0).isDisabled(), "nothing before the first page");
		assertFalse(lastButton(ui).isDisabled());
		ui.click(lastButton(ui));
		ui.click(lastButton(ui));
		assertEquals(3, pagination.getPage());
		assertEquals(List.of(2, 3), events);
		assertTrue(lastButton(ui).isDisabled());
		assertFalse(ui.findAll(Button.class).get(0).isDisabled());
	}

	@Test
	void theFirstAndLastButtonsAreOptional() {
		final Pagination plain = Pagination.create().pageCount(20).page(10);
		final int withoutFirstLast = ui(plain);
		final Pagination full = Pagination.create().pageCount(20).page(10).showFirstLast(true);
		final int withFirstLast = ui(full);
		assertEquals(withoutFirstLast + 2, withFirstLast);
	}

	private static int ui(final Pagination pagination) {
		final HeadlessUi ui = show(pagination);
		final int count = ui.findAll(Button.class).size();
		HeadlessUi.reset();
		return count;
	}

	@Test
	void theCompactModeShowsOnlyASummary() {
		final List<Integer> events = new ArrayList<>();
		final Pagination pagination = Pagination.create().pageCount(20).page(3).compact(true).onPageChange(events::add);
		final HeadlessUi ui = show(pagination);
		assertEquals(2, ui.findAll(Button.class).size());
		assertEquals(1, ui.findAll(Label.class, label -> "Page 3 of 20".equals(label.getText())).size());
		ui.click(ui.findAll(Button.class).get(1));
		assertEquals(4, pagination.getPage());
		assertEquals(1, ui.findAll(Label.class, label -> "Page 4 of 20".equals(label.getText())).size());
		assertEquals(List.of(4), events);
	}

	@Test
	void aLanguageChangeWritesTheTextsAgain() {
		final Pagination pagination = Pagination.create().pageCount(20).page(3).compact(true).pageSizes(List.of(10, 25));
		final HeadlessUi ui = show(pagination);
		assertEquals(1, ui.findAll(Label.class, label -> "Page 3 of 20".equals(label.getText())).size());
		ETranslate.setLanguage("FR");
		ui.frame();
		assertEquals(1, ui.findAll(Label.class, label -> "Page 3 sur 20".equals(label.getText())).size(), "the summary");
		assertEquals(0, ui.findAll(Label.class, label -> "Page 3 of 20".equals(label.getText())).size());
		final Select<String> select = ui.find(Select.class);
		assertEquals(List.of("10 par page", "25 par page"), select.getItems(), "the sizes");
		assertEquals(0, select.getSelectedIndex());
		ui.checkLayout();
	}

	@Test
	void noPageNoSummary() {
		final Pagination pagination = Pagination.create().pageCount(0).compact(true);
		final HeadlessUi ui = show(pagination);
		assertEquals(0, ui.findAll(Label.class, label -> label.getText().startsWith("Page")).size(), "no \"Page 1 of 0\"");
		pagination.setPageCount(4);
		ui.frame();
		assertEquals(1, ui.findAll(Label.class, label -> "Page 1 of 4".equals(label.getText())).size());
	}

	@Test
	void aThemeSwitchChangesTheGapOfTheButtons() {
		final Pagination pagination = Pagination.create().pageCount(5);
		final HeadlessUi ui = show(pagination);
		assertEquals(1, ui.findAll(Row.class, row -> row.getGap() == 4.0f).size());
		ThemeManager.set(Theme.parse("{ \"extends\": \"light\", \"styles\": { \"Pagination\": { \"gap\": 12 } } }"));
		ui.frame();
		assertEquals(0, ui.findAll(Row.class, row -> row.getGap() == 4.0f).size());
		assertEquals(1, ui.findAll(Row.class, row -> row.getGap() == 12.0f).size());
		ui.checkLayout();
	}

	@Test
	void noPageSizesMeansNoPageSize() {
		final Pagination pagination = Pagination.create().pageCount(5).pageSizes(List.of(10, 25));
		assertEquals(10, pagination.getPageSize());
		pagination.setPageSizes(List.of());
		assertEquals(0, pagination.getPageSize());
		pagination.setPageSizes(List.of(50, 100));
		assertEquals(50, pagination.getPageSize());
	}

	@Test
	void thePageSizeIsChosenInASelect() {
		final List<Integer> sizes = new ArrayList<>();
		final Pagination pagination = Pagination.create().pageCount(5).pageSizes(List.of(10, 25, 50)).onPageSize(sizes::add);
		final HeadlessUi ui = show(pagination);
		assertEquals(10, pagination.getPageSize());
		final Select<String> select = ui.find(Select.class);
		ui.select(select, "25 per page");
		assertEquals(25, pagination.getPageSize());
		assertEquals(List.of(25), sizes);
		pagination.setPageSize(50);
		assertEquals(50, pagination.getPageSize());
		assertEquals(List.of(25), sizes, "the setter is silent");
		assertThrows(IllegalArgumentException.class, () -> pagination.setPageSize(7));
	}
}
