package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.Test;

class Task02Acceptance extends AcceptanceBase {
	@SuppressWarnings("unchecked")
	private static ListView<Object> list(final HeadlessUi ui) {
		return byId(ui, ListView.class, "contacts");
	}

	private static List<String> rows(final HeadlessUi ui) {
		final ListView<Object> list = list(ui);
		final List<String> out = new ArrayList<>();
		for (final Object item : list.getItems()) {
			out.add(list.getItemText().apply(item));
		}
		return out;
	}

	private static Object rowWith(final HeadlessUi ui, final String name) {
		final ListView<Object> list = list(ui);
		for (final Object item : list.getItems()) {
			if (list.getItemText().apply(item).contains(name)) {
				return item;
			}
		}
		throw new AssertionError("no row of the list contains \"" + name + "\"; the rows: " + rows(ui));
	}

	private static String detail(final HeadlessUi ui, final String id) {
		return byId(ui, Label.class, id).getText();
	}

	@Test
	void startsWithEightContactsAndNothingSelected() {
		final HeadlessUi ui = show("bench.Task02");
		assertEquals(8, list(ui).getItemCount());
		assertTrue(rows(ui).get(0).contains("Alice Martin"), "the first row is Alice Martin: " + rows(ui));
		assertTrue(rows(ui).get(7).contains("Gina Lopez"), "the last row is Gina Lopez: " + rows(ui));
		assertEquals("Select a contact", detail(ui, "detail-name"));
		assertEquals("", detail(ui, "detail-email"));
		assertEquals("", detail(ui, "detail-city"));
	}

	@Test
	void selectingARowShowsTheContact() {
		final HeadlessUi ui = show("bench.Task02");
		ui.select(list(ui), rowWith(ui, "Franz Keller"));
		assertEquals("Franz Keller", detail(ui, "detail-name"));
		assertEquals("franz@example.com", detail(ui, "detail-email"));
		assertEquals("Hamburg", detail(ui, "detail-city"));
		ui.select(list(ui), rowWith(ui, "Alicia Keys"));
		assertEquals("Alicia Keys", detail(ui, "detail-name"));
		assertEquals("New York", detail(ui, "detail-city"));
	}

	@Test
	void theSearchFiltersWhateverTheCase() {
		final HeadlessUi ui = show("bench.Task02");
		final TextField search = byId(ui, TextField.class, "search");
		ui.click(search).type("ali");
		assertEquals(2, list(ui).getItemCount(), "ali keeps Alice Martin and Alicia Keys: " + rows(ui));
		enter(ui, search, "ALI");
		assertEquals(2, list(ui).getItemCount(), "ALI keeps the same two: " + rows(ui));
		enter(ui, search, "keller");
		assertEquals(1, list(ui).getItemCount(), "keller keeps Franz Keller: " + rows(ui));
		enter(ui, search, "");
		assertEquals(8, list(ui).getItemCount(), "an empty search shows the eight contacts");
	}

	@Test
	void noMatchShowsThePlaceholder() {
		final HeadlessUi ui = show("bench.Task02");
		ui.click(byId(ui, TextField.class, "search")).type("zzz");
		assertEquals(0, list(ui).getItemCount());
		assertEquals("No contact matches", list(ui).getPlaceholder());
	}

	@Test
	void theDetailFollowsTheFilter() {
		final HeadlessUi ui = show("bench.Task02");
		final TextField search = byId(ui, TextField.class, "search");
		ui.select(list(ui), rowWith(ui, "Alicia Keys"));
		ui.click(search).type("ali");
		assertEquals("Alicia Keys", detail(ui, "detail-name"), "Alicia Keys is still in the list, so it stays shown");
		enter(ui, search, "bob");
		assertEquals("Select a contact", detail(ui, "detail-name"), "the selected contact left the list");
		assertEquals("", detail(ui, "detail-email"));
		assertEquals("", detail(ui, "detail-city"));
		ui.checkLayout();
	}
}
