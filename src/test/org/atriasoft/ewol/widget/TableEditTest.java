/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Editing the cells of a table: the keys, the pointer, the validation, the events, the bool cell, many rows. */
class TableEditTest {
	static final class Item {
		final int id;
		String name;
		double qty;
		String kind;
		boolean done;

		Item(final int id, final String name, final double qty, final String kind, final boolean done) {
			this.id = id;
			this.name = name;
			this.qty = qty;
			this.kind = kind;
			this.done = done;
		}
	}

	private static final int ID = 0;
	private static final int NAME = 1;
	private static final int QTY = 2;
	private static final int KIND = 3;
	private static final int DONE = 4;

	private final List<Table.CellEdit<Item>> events = new ArrayList<>();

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
			list.add(new Item(i, String.format("item %05d", i), i % 10, i % 2 == 0 ? "a" : "b", false));
		}
		return list;
	}

	private Table<Item> table(final List<Item> rows) {
		final Table<Item> table = Table.<Item>create().editable(true)
				.column(TableColumn.<Item>of("Id", item -> Integer.toString(item.id)).width(50))
				.column(TableColumn.<Item>of("Name", item -> item.name).width(140)
						.comparator(Comparator.comparing((final Item item) -> item.name))
						.editor(CellEditor.<Item>text((item, text) -> item.name = text)
								.validate(text -> text.isBlank() ? "A name is needed" : null)))
				.column(TableColumn.<Item>of("Qty", item -> Integer.toString((int) item.qty)).width(70)
						.editor(CellEditor.<Item>number(item -> item.qty, (item, value) -> item.qty = value).range(0, 100)))
				.column(TableColumn.<Item>of("Kind", item -> item.kind).width(80)
						.editor(CellEditor.<Item, String>choice(List.of("a", "b", "c"), item -> item.kind, kind -> kind,
								(item, kind) -> item.kind = kind)))
				.column(TableColumn.<Item>of("Done", item -> item.done ? "yes" : "no").width(60)
						.editor(CellEditor.<Item>bool(item -> item.done, (item, value) -> item.done = value)))
				.rows(rows).grow().stretch();
		table.onCellEdit(this.events::add);
		return table;
	}

	private static HeadlessUi show(final Table<Item> table, final Widget... others) {
		final Column content = Column.of(table);
		for (final Widget other : others) {
			content.add(other);
		}
		return HeadlessUi.show(() -> Window.create("Edit").size(600, 400).content(content));
	}

	private static Vector2f cell(final Table<Item> table, final Item row, final int column) {
		final float[] bounds = table.cellBounds(row, column);
		assertNotNull(bounds, "the cell is shown");
		return new Vector2f(bounds[0] + bounds[2] / 2.0f, bounds[1] + bounds[3] / 2.0f);
	}

	private static Widget editor(final Table<Item> table) {
		assertTrue(table.isEditing(), "a cell is being edited");
		return table.getChildren().get(0);
	}

	@Test
	void f2OpensTheEditorOverTheCellOfTheSelectedRowAndEnterWritesIt() {
		final List<Item> rows = items(10);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.click(cell(table, rows.get(2), NAME));
		assertFalse(table.isEditing());
		ui.press("F2");
		final Widget editor = editor(table);
		final float[] bounds = table.cellBounds(rows.get(2), NAME);
		assertEquals(bounds[0], editor.getOrigin().x(), 1.5f, "the editor sits over the cell");
		assertEquals(bounds[1] + bounds[3] / 2.0f, editor.getOrigin().y() + editor.getSize().y() / 2.0f, 2.0f);
		assertTrue(editor.isFocused());
		ui.type("Zed");
		assertEquals("item 00002", rows.get(2).name, "nothing is written before the end");
		ui.press("enter");
		assertFalse(table.isEditing());
		assertEquals("Zed", rows.get(2).name);
		assertEquals(1, this.events.size());
		assertSame(rows.get(2), this.events.get(0).row());
		assertEquals(NAME, this.events.get(0).column());
		assertEquals("item 00002", this.events.get(0).oldText());
		assertEquals("Zed", this.events.get(0).newText());
		assertSame(rows.get(2), table.getSelectedRow());
	}

	@Test
	void f2WithoutAnyClickedCellStartsInTheFirstEditableCell() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		table.setSelectedRows(List.of(rows.get(1)));
		table.focusRows();
		ui.press("F2");
		editor(table);
		final float[] bounds = table.cellBounds(rows.get(1), NAME);
		assertEquals(bounds[0], table.getChildren().get(0).getOrigin().x(), 1.5f);
	}

	@Test
	void doubleClickOnAnEditableCellEditsAndOnOtherCellsActivates() {
		final List<Item> rows = items(10);
		final Table<Item> table = table(rows);
		final List<Item> activated = new ArrayList<>();
		table.onActivate(activated::add);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(3), QTY));
		assertTrue(table.isEditing());
		assertTrue(activated.isEmpty(), "a double click that edits does not activate");
		ui.press("escape");
		assertFalse(table.isEditing());
		ui.doubleClick(cell(table, rows.get(3), ID));
		assertFalse(table.isEditing());
		assertEquals(List.of(rows.get(3)), activated);
		ui.press("enter");
		assertEquals(2, activated.size(), "Enter stays an activation");
		assertFalse(table.isEditing());
	}

	@Test
	void escapeDropsTheEditAndTheRowKeepsItsValue() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("xx");
		ui.press("escape");
		assertFalse(table.isEditing());
		assertEquals("item 00000", rows.get(0).name);
		assertTrue(this.events.isEmpty());
		assertNotNull(ui.getFocusedWidget(), "the rows have the keyboard back");
		assertFalse(ui.getFocusedWidget() instanceof TextField);
	}

	@Test
	void tabAndShiftTabWriteAndMoveToTheNextAndThePreviousEditableCell() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("A");
		ui.press("tab");
		assertEquals("A", rows.get(0).name);
		assertTrue(table.isEditing());
		assertEquals(table.cellBounds(rows.get(0), QTY)[0], editor(table).getOrigin().x(), 1.5f);
		ui.press("shift+tab");
		assertEquals(table.cellBounds(rows.get(0), NAME)[0], editor(table).getOrigin().x(), 1.5f);
		ui.press("shift+tab");
		assertFalse(table.isEditing(), "before the first editable cell of the first row");
		ui.doubleClick(cell(table, rows.get(0), QTY));
		ui.press("tab");
		assertEquals(table.cellBounds(rows.get(0), KIND)[0], editor(table).getOrigin().x(), 1.5f);
		ui.press("escape");
		ui.doubleClick(cell(table, rows.get(1), NAME));
		ui.press("shift+tab");
		assertTrue(table.isEditing(), "the previous row, its last editable cell");
		assertEquals(table.cellBounds(rows.get(0), KIND)[0], editor(table).getOrigin().x(), 1.5f);
	}

	@Test
	void aFocusLossWritesTheEdit() {
		final List<Item> rows = items(5);
		final TextField other = TextField.create();
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table, other);
		ui.doubleClick(cell(table, rows.get(1), NAME));
		ui.type("Bob");
		other.requestFocus();
		ui.frame();
		assertFalse(table.isEditing());
		assertEquals("Bob", rows.get(1).name);
		assertEquals(1, this.events.size());
	}

	@Test
	void clickingAnotherRowWritesTheEdit() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), NAME));
		ui.type("Bob");
		ui.click(cell(table, rows.get(3), ID));
		assertFalse(table.isEditing());
		assertEquals("Bob", rows.get(1).name);
		assertSame(rows.get(3), table.getSelectedRow());
	}

	@Test
	void aSortWritesTheEditAndTheRowKeepsItsPlaceInTheNewOrder() {
		final List<Item> rows = items(20);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		table.setSort(NAME, SortDirection.ASCENDING);
		ui.frame();
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("zzz");
		table.setSort(NAME, SortDirection.ASCENDING);
		assertFalse(table.isEditing());
		assertEquals("zzz", rows.get(0).name);
		assertEquals(rows.get(0), table.getSortedRows().get(19), "sorted again with its new name");
	}

	@Test
	void anEditThatChangesTheSortKeyResortsKeepsTheRowSelectedAndShown() {
		final List<Item> rows = items(60);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		table.setSort(NAME, SortDirection.ASCENDING);
		ui.frame();
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("zzz");
		ui.press("enter");
		assertEquals(rows.get(0), table.getSortedRows().get(59));
		assertSame(rows.get(0), table.getSelectedRow());
		assertNotNull(table.cellBounds(rows.get(0), NAME), "scrolled into view");
	}

	@Test
	void scrollingTheRowOutOfViewWritesTheEdit() {
		final List<Item> rows = items(100);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("Far");
		table.scrollToRow(rows.get(99));
		ui.frame();
		assertFalse(table.isEditing());
		assertEquals("Far", rows.get(0).name);
	}

	@Test
	void aBadTextKeepsTheEditorOpenWithItsMessageAndAGoodOneWritesIt() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.press("ctrl+a");
		ui.press("backspace");
		ui.press("enter");
		assertTrue(table.isEditing(), "the validation failed: the editor stays");
		assertEquals("item 00000", rows.get(0).name);
		assertEquals("A name is needed", editor(table).getTooltip());
		ui.press("tab");
		assertTrue(table.isEditing(), "Tab does not leave a wrong text either");
		ui.type("ok");
		ui.press("enter");
		assertFalse(table.isEditing());
		assertEquals("ok", rows.get(0).name);
	}

	@Test
	void aWrongTextIsDroppedWhenAClickElsewhereEndsTheEdit() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.press("ctrl+a");
		ui.press("backspace");
		ui.click(cell(table, rows.get(2), ID));
		assertFalse(table.isEditing());
		assertEquals("item 00000", rows.get(0).name);
		assertTrue(this.events.isEmpty());
	}

	@Test
	void theNumberEditorWritesTheValueAndTheChoiceEditorTheItem() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), QTY));
		ui.type("42");
		ui.press("enter");
		assertEquals(42.0, rows.get(1).qty, 0.0001);
		assertEquals("42", this.events.get(0).newText());
		ui.doubleClick(cell(table, rows.get(1), KIND));
		assertTrue(table.isEditing());
		ui.press("escape");
		assertFalse(table.isEditing());
		assertEquals("b", rows.get(1).kind);
	}

	@Test
	void aBoolCellTogglesOnAClickOrSpaceWithoutAnEditorAndWithoutChoosingTheRow() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.click(cell(table, rows.get(2), DONE));
		assertTrue(rows.get(2).done, "the first click toggles");
		assertFalse(table.isEditing());
		assertNull(table.getSelectedRow(), "and chooses nothing else");
		assertEquals(1, this.events.size());
		assertEquals("no", this.events.get(0).oldText());
		assertEquals("yes", this.events.get(0).newText());
		ui.click(cell(table, rows.get(2), DONE));
		assertFalse(rows.get(2).done);
		ui.click(cell(table, rows.get(4), ID));
		ui.click(cell(table, rows.get(4), DONE));
		assertTrue(rows.get(4).done);
		ui.press("space");
		assertFalse(rows.get(4).done, "Space toggles the clicked check cell of the chosen row");
		assertEquals(4, this.events.size());
	}

	@Test
	void theSettersOfTheCodeEmitNothingAndANotEditableTableTakesNoEdit() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		rows.get(0).name = "code";
		table.setRows(rows);
		ui.frame();
		assertTrue(this.events.isEmpty());
		table.setEditable(false);
		assertFalse(table.isEditable());
		ui.doubleClick(cell(table, rows.get(1), NAME));
		assertFalse(table.isEditing());
		ui.click(cell(table, rows.get(1), DONE));
		assertFalse(rows.get(1).done);
		ui.press("F2");
		assertFalse(table.isEditing());
		table.setEditable(true);
		ui.doubleClick(cell(table, rows.get(1), NAME));
		assertTrue(table.isEditing());
		table.setEditable(false);
		assertFalse(table.isEditing(), "turning editing off drops the edit");
		assertTrue(this.events.isEmpty());
	}

	@Test
	void tenThousandRowsStillPaintOnlyTheVisibleOnesWhileAnEditorIsOpen() {
		final List<Item> rows = items(10000);
		final int[] asked = { 0 };
		final Table<Item> table = Table.<Item>create().editable(true)
				.column(TableColumn.<Item>of("Name", item -> {
					asked[0]++;
					return item.name;
				}).width(200).editor(CellEditor.<Item>text((item, text) -> item.name = text)))
				.rows(rows).grow().stretch();
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(2), 0));
		assertTrue(table.isEditing());
		ui.frame();
		ui.frame();
		assertTrue(asked[0] < 400, "texts asked: " + asked[0]);
		assertNull(table.cellBounds(rows.get(5000), 0), "a row far away has no cell");
		ui.press("escape");
		assertFalse(table.isEditing());
	}
}
