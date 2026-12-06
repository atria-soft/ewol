/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.SortDirection;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The table: sort cycle, column resize and fit, selection, keys, empty state, 10,000 rows. */
class TableTest {
	record Item(String name, int size) {}

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static List<Item> items(final int count) {
		final List<Item> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			list.add(new Item(String.format("item %05d", (i * 7919) % count), (i * 31) % 997));
		}
		return list;
	}

	private static Table<Item> table(final int count) {
		return Table.<Item>create()
				.column(TableColumn.<Item>of("Name", Item::name).width(120).comparator(Comparator.comparing(Item::name)))
				.column(TableColumn.<Item>of("Size", item -> Integer.toString(item.size())).width(80)
						.comparator(Comparator.comparingInt(Item::size)))
				.rows(items(count)).grow();
	}

	private static HeadlessUi show(final Table<Item> table) {
		return HeadlessUi.show(() -> Window.create("Table").size(500, 400).content(Column.of(table)));
	}

	private static Vector2f header(final Table<Item> table, final float x) {
		return new Vector2f(table.getOrigin().x() + x, table.getOrigin().y() + table.getSize().y() - 6.0f);
	}

	private static void click(final HeadlessUi ui, final Vector2f point) {
		ui.click(point);
	}

	@Test
	void headerClicksCycleAscendingDescendingNoneAndEmitForTheUserOnly() {
		final Table<Item> table = table(20);
		final List<Table.SortChange> events = new ArrayList<>();
		table.onSortChange(events::add);
		final HeadlessUi ui = show(table);
		table.setSort(1, SortDirection.DESCENDING);
		assertTrue(events.isEmpty(), "setSort is silent");
		assertEquals(1, table.getSortColumn());
		table.setSort(-1, SortDirection.NONE);
		final Vector2f name = header(table, 40.0f);
		click(ui, name);
		assertEquals(SortDirection.ASCENDING, table.getSortDirection());
		assertEquals(0, table.getSortColumn());
		final List<Item> sorted = table.getSortedRows();
		for (int i = 1; i < sorted.size(); i++) {
			assertTrue(sorted.get(i - 1).name().compareTo(sorted.get(i).name()) <= 0);
		}
		click(ui, name);
		assertEquals(SortDirection.DESCENDING, table.getSortDirection());
		assertTrue(table.getSortedRows().get(0).name().compareTo(table.getSortedRows().get(19).name()) > 0);
		click(ui, name);
		assertEquals(SortDirection.NONE, table.getSortDirection());
		assertEquals(table.getRows(), table.getSortedRows());
		assertEquals(3, events.size());
	}

	@Test
	void draggingAHeaderBorderResizesAndTheCursorShowsIt() {
		final Table<Item> table = table(20);
		final HeadlessUi ui = show(table);
		final float before = table.getColumnWidth(0);
		final Vector2f border = header(table, before);
		ui.pointerMove(border);
		assertEquals(Cursor.resizeColumn, ui.cursor());
		ui.drag(border, new Vector2f(border.x() + 40.0f, border.y()));
		assertEquals(before + 40.0f, table.getColumnWidth(0), 1.5f);
	}

	@Test
	void doubleClickOnABorderFitsTheColumnToItsContent() {
		final Table<Item> table = Table.<Item>create()
				.column(TableColumn.<Item>of("N", Item::name).width(150))
				.rows(List.of(new Item("ab", 1), new Item("abcd", 2))).grow();
		final HeadlessUi ui = show(table);
		final Vector2f border = header(table, table.getColumnWidth(0));
		ui.doubleClick(border);
		assertTrue(table.getColumnWidth(0) < 100.0f, "fitted: " + table.getColumnWidth(0));
		table.setSort(-1, SortDirection.NONE);
		final float fitted = table.getColumnWidth(0);
		table.fitColumn(0);
		assertEquals(fitted, table.getColumnWidth(0), 1.5f);
	}

	@Test
	void keysMoveTheSelectionAndEmitForTheUserOnly() {
		final Table<Item> table = table(100).multiSelect(true);
		final List<List<Item>> events = new ArrayList<>();
		final List<Item> activated = new ArrayList<>();
		table.onSelectionChange(events::add).onActivate(activated::add);
		final HeadlessUi ui = show(table);
		table.setSelectedRows(List.of(table.getRows().get(3)));
		assertTrue(events.isEmpty(), "setSelectedRows is silent");
		table.focusRows();
		ui.press("down");
		assertEquals(table.getSortedRows().get(4), table.getSelectedRow());
		ui.press("up");
		ui.press("up");
		assertEquals(table.getSortedRows().get(2), table.getSelectedRow());
		ui.press("end");
		assertEquals(table.getSortedRows().get(99), table.getSelectedRow());
		ui.press("home");
		assertEquals(table.getSortedRows().get(0), table.getSelectedRow());
		ui.press("pagedown");
		assertTrue(table.getSortedRows().indexOf(table.getSelectedRow()) > 3);
		ui.press("pageup");
		assertEquals(table.getSortedRows().get(0), table.getSelectedRow());
		ui.press("ctrl+a");
		assertEquals(100, table.getSelectedRows().size());
		assertFalse(events.isEmpty());
		final int count = events.size();
		table.clearSelection();
		assertEquals(count, events.size(), "clearSelection is silent");
		table.setSelectedRows(List.of(table.getRows().get(5)));
		ui.press("enter");
		assertEquals(1, activated.size());
	}

	@Test
	void mouseSelectsWithControlAndShift() {
		final Table<Item> table = table(30).multiSelect(true);
		final List<List<Item>> events = new ArrayList<>();
		table.onSelectionChange(events::add);
		final HeadlessUi ui = show(table);
		final float x = table.getOrigin().x() + 40.0f;
		final float top = table.getOrigin().y() + table.getSize().y();
		click(ui, new Vector2f(x, top - 50.0f));
		assertEquals(1, table.getSelectedRows().size());
		click(ui, new Vector2f(x, top - 110.0f));
		assertEquals(1, table.getSelectedRows().size(), "a plain click replaces the choice");
		assertFalse(events.isEmpty());
		final Item second = table.getSelectedRow();
		final Vector2f secondPoint = new Vector2f(x, top - 110.0f);
		click(ui, new Vector2f(x, top - 50.0f));
		final Item first = table.getSelectedRow();
		final int firstIndex = table.getSortedRows().indexOf(first);
		final int secondIndex = table.getSortedRows().indexOf(second);
		assertTrue(secondIndex > firstIndex + 1, "two different rows");
		ui.click(secondPoint, "ctrl");
		assertEquals(2, table.getSelectedRows().size(), "ctrl adds a row");
		ui.click(secondPoint, "ctrl");
		assertEquals(List.of(first), table.getSelectedRows(), "ctrl on a chosen row removes it");
		click(ui, new Vector2f(x, top - 50.0f));
		ui.click(secondPoint, "shift");
		assertEquals(secondIndex - firstIndex + 1, table.getSelectedRows().size(), "shift chooses the range");
	}

	@Test
	void anActivationComesFromEnterOrADoubleClickOnly() {
		final Table<Item> table = table(30);
		final List<Item> activated = new ArrayList<>();
		table.onActivate(activated::add);
		final HeadlessUi ui = show(table);
		table.setSelectedRows(List.of(table.getRows().get(2)));
		assertTrue(activated.isEmpty(), "setSelectedRows does not activate");
		final float top = table.getOrigin().y() + table.getSize().y();
		final Vector2f point = new Vector2f(table.getOrigin().x() + 40.0f, top - 50.0f);
		click(ui, point);
		assertTrue(activated.isEmpty(), "a click does not activate");
		ui.doubleClick(point);
		assertEquals(1, activated.size());
		assertEquals(table.getSelectedRow(), activated.get(0));
	}

	@Test
	void theEmptyTextFollowsTheLanguageWhenNoneIsGiven() {
		ETranslate.setLanguage("fr");
		final Table<Item> table = table(0);
		show(table);
		assertEquals("_T{ewol.table.empty}", table.getEmptyText());
		assertEquals("Aucun élément", ETranslate.get(table.getEmptyText()));
		ETranslate.setLanguage("en");
		assertEquals("No items", ETranslate.get(table.getEmptyText()));
	}

	@Test
	void tenThousandRowsBuildOnlyTheVisibleOnes() {
		final int[] painted = {0};
		final Table<Item> table = Table.<Item>create()
				.column(TableColumn.<Item>of("Name", item -> {
					painted[0]++;
					return item.name();
				}).width(200))
				.rows(items(10000)).grow();
		final HeadlessUi ui = show(table);
		ui.frame();
		ui.frame();
		assertEquals(10000, table.getRowCount());
		assertTrue(painted[0] > 0);
		assertTrue(painted[0] < 400, "texts asked: " + painted[0]);
	}

	@Test
	void aRowGivenTwiceIsRefusedAndTheTableIsLeftAsItWas() {
		final Item first = new Item("a", 1);
		final Item second = new Item("b", 2);
		final Table<Item> table = Table.<Item>create()
				.column(TableColumn.<Item>of("Name", Item::name).width(100))
				.rows(List.of(first, second));
		assertThrows(IllegalArgumentException.class, () -> table.setRows(List.of(second, first, second)));
		assertEquals(List.of(first, second), table.getRows(), "a refused list changed the rows");
		assertThrows(IllegalArgumentException.class, () -> table.addRow(first));
		assertEquals(2, table.getRowCount());
		final Item third = new Item("c", 3);
		table.addRow(third);
		assertEquals(3, table.getRowCount());
	}

	@Test
	void aNullRowIsRefusedWithoutChangingTheRows() {
		final Item first = new Item("a", 1);
		final Table<Item> table = Table.<Item>create()
				.column(TableColumn.<Item>of("Name", Item::name).width(100))
				.rows(List.of(first));
		final List<Item> bad = new ArrayList<>();
		bad.add(new Item("z", 9));
		bad.add(null);
		assertThrows(IllegalArgumentException.class, () -> table.setRows(bad));
		assertEquals(List.of(first), table.getRows());
	}

	@Test
	void aColumnChangedAfterItWasAddedChangesNothingInTheTable() {
		final TableColumn<Item> described = TableColumn.<Item>of("Name", Item::name).width(120)
				.comparator(Comparator.comparing(Item::name));
		final Table<Item> table = Table.<Item>create().rows(items(20)).grow();
		table.addColumn(described);
		described.unsortable().width(10).align(Alignment.RIGHT);
		final HeadlessUi ui = show(table);
		assertEquals(120.0f, table.getColumnWidth(0), 1.5f);
		click(ui, header(table, 40.0f));
		assertEquals(SortDirection.ASCENDING, table.getSortDirection());
		assertEquals(0, table.getSortColumn());
	}

	@Test
	void anEmptyTableShowsItsText() {
		final Table<Item> table = table(0).emptyText("Nothing here");
		show(table);
		assertEquals("Nothing here", table.getEmptyText());
		assertEquals(0, table.getRowCount());
		assertNull(table.getSelectedRow());
	}
}
