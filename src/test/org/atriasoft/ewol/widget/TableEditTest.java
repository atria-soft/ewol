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
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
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
		assertTrue(table.isEditing(), "the end is posted: nothing is written from the drawing");
		assertEquals("item 00000", rows.get(0).name);
		ui.frame();
		assertFalse(table.isEditing());
		assertEquals("Far", rows.get(0).name);
	}

	@Test
	void aRowHalfCutByTheScrollKeepsItsEditorAndAWhollyHiddenOneEndsIt() {
		final List<Item> rows = items(100);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("Half");
		final float[] full = table.cellBounds(rows.get(0), NAME);
		table.scrollRowsBy(0.0f, full[3] / 2.0f);
		ui.frame();
		ui.frame();
		assertTrue(table.isEditing(), "a row still partly shown keeps its editor");
		final float[] shown = table.cellBounds(rows.get(0), NAME);
		assertNotNull(shown);
		assertTrue(shown[3] < full[3] - 1.0f, "the cell is the shown part of the row");
		assertEquals("item 00000", rows.get(0).name, "nothing written yet");
		table.scrollRowsBy(0.0f, full[3] * 3.0f);
		ui.frame();
		ui.frame();
		assertFalse(table.isEditing(), "a row wholly out of view ends the edit");
		assertEquals("Half", rows.get(0).name);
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
		assertEquals(1, this.events.size());
		ui.doubleClick(cell(table, rows.get(1), KIND));
		assertTrue(table.isEditing());
		ui.press("escape");
		assertFalse(table.isEditing());
		assertEquals("b", rows.get(1).kind);
		assertEquals(1, this.events.size(), "Escape in the list chooses nothing");
	}

	@Test
	void theChoiceEditorWritesTheItemOfTheListAndTellsIt() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), KIND));
		assertTrue(table.isEditing());
		ui.press("down");
		ui.press("enter");
		assertFalse(table.isEditing(), "choosing an item ends the edit");
		assertEquals("c", rows.get(1).kind, "the row object holds the chosen item");
		assertEquals(1, this.events.size());
		assertSame(rows.get(1), this.events.get(0).row());
		assertEquals(KIND, this.events.get(0).column());
		assertEquals("b", this.events.get(0).oldText());
		assertEquals("c", this.events.get(0).newText());
		assertNotNull(ui.getFocusedWidget(), "the rows have the keyboard back");
	}

	@Test
	void aNumberOutOfTheRangeIsMovedIntoItAndExcessDecimalsAreRounded() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), QTY));
		ui.type("150");
		ui.press("enter");
		assertFalse(table.isEditing(), "a number out of the range is not refused");
		assertEquals(100.0, rows.get(1).qty, 0.0001, "it is written moved into the range");
		assertEquals(1, this.events.size());
		assertEquals("100", this.events.get(0).newText());
		final Table<Item> whole = Table.<Item>create().editable(true)
				.column(TableColumn.<Item>of("Qty", item -> Integer.toString((int) item.qty)).width(70)
						.editor(CellEditor.<Item>number(item -> item.qty, (item, value) -> item.qty = value).range(0, 100).decimals(0)))
				.rows(rows).grow().stretch();
		final HeadlessUi other = show(whole);
		other.doubleClick(cell(whole, rows.get(2), 0));
		other.type("7.6");
		other.press("enter");
		assertFalse(whole.isEditing());
		assertEquals(8.0, rows.get(2).qty, 0.0001, "rounded to the decimals of the editor");
		other.doubleClick(cell(whole, rows.get(2), 0));
		other.type("abc");
		other.press("enter");
		assertTrue(whole.isEditing(), "a text that is no number stays refused");
		assertEquals(8.0, rows.get(2).qty, 0.0001);
	}

	@Test
	void theEditorsWearTheTableEditorLook() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), NAME));
		assertEquals("Table.editor", editor(table).getStyleName());
		ui.press("escape");
		ui.doubleClick(cell(table, rows.get(1), QTY));
		final NumberField field = (NumberField) editor(table);
		assertEquals("Table.editor.number", field.getStyleName());
		assertEquals("Table.editor", field.widgetEntry.getStyleName(), "the entry of the number has the frame of the table editor");
		ui.press("escape");
		ui.doubleClick(cell(table, rows.get(1), KIND));
		assertEquals("Table.editor.select", editor(table).getStyleName());
	}

	@Test
	void tabToAnotherRowChoosesItThroughTheUserPathOfTheSelection() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final List<List<Item>> selections = new ArrayList<>();
		table.onSelectionChange(selections::add);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), NAME));
		assertSame(rows.get(1), table.getSelectedRow());
		selections.clear();
		ui.press("shift+tab");
		assertTrue(table.isEditing(), "the last editable cell of the row before");
		assertSame(rows.get(0), table.getSelectedRow());
		assertEquals(1, selections.size(), "the selection says it changed");
		assertEquals(List.of(rows.get(0)), selections.get(0));
		ui.press("escape");
		ui.press("escape");
		ui.doubleClick(cell(table, rows.get(0), KIND));
		selections.clear();
		ui.press("tab");
		assertSame(rows.get(1), table.getSelectedRow(), "forward too, from the list of a choice");
		assertEquals(1, selections.size());
	}

	@Test
	void tabInTheListOfAChoiceChoosesTheHighlightedItemAndGoesOnToTheNextCell() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(1), KIND));
		ui.press("down");
		ui.press("tab");
		assertEquals("c", rows.get(1).kind, "Tab chooses the highlighted item as Enter does");
		assertEquals(1, this.events.size());
		assertTrue(table.isEditing(), "and goes on to the first editable cell of the next row");
		assertSame(rows.get(2), table.getSelectedRow());
		assertEquals(table.cellBounds(rows.get(2), NAME)[0], editor(table).getOrigin().x(), 1.5f);
	}

	@Test
	void aDoubleClickOnACheckCellTogglesTwiceAndNeverActivates() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final List<Item> activated = new ArrayList<>();
		table.onActivate(activated::add);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(2), DONE));
		assertFalse(rows.get(2).done, "two clicks, two toggles");
		assertEquals(2, this.events.size());
		assertTrue(activated.isEmpty());
		assertFalse(table.isEditing());
	}

	@Test
	void ctrlTabIsLeftToTheTabViewWhileACellIsEdited() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		final float[] before = table.cellBounds(rows.get(0), NAME);
		ui.press("ctrl+tab");
		assertTrue(table.isEditing(), "Ctrl+Tab does not write nor move the edit");
		assertEquals(before[0], editor(table).getOrigin().x(), 1.5f);
		assertTrue(this.events.isEmpty());
	}

	@Test
	void aTableThatIsHiddenEndsItsEdit() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("Hidden");
		table.setVisible(false);
		assertFalse(table.isEditing());
		assertEquals("Hidden", rows.get(0).name, "what was typed is written");
		table.setVisible(true);
		ui.frame();
		ui.press("enter");
		assertEquals(1, this.events.size(), "Enter is no more taken by an edit that is over");
	}

	@Test
	void aTabViewPageSwitchEndsTheEditOfTheTableOfThePage() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final TabView tabs = TabView.create();
		tabs.tab("Rows", table);
		tabs.tab("Other", Label.create("Other"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Edit").size(600, 400).content(tabs));
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("Away");
		ui.click(ui.find(Button.class, (final Button button) -> "Other".equals(button.getText())));
		assertEquals(1, tabs.getSelectedIndex());
		assertFalse(table.isEditing(), "the page is no more shown: the edit is over");
		assertEquals("Away", rows.get(0).name);
		tabs.setSelectedIndex(0);
		ui.frame();
		ui.doubleClick(cell(table, rows.get(1), NAME));
		ui.type("Code");
		tabs.setSelectedIndex(1);
		ui.frame();
		assertFalse(table.isEditing(), "a page switch of the code ends it too");
		assertEquals("Code", rows.get(1).name);
	}

	@Test
	void tabTowardAColumnOutsideTheHorizontalViewScrollsToItAndKeepsTheEdit() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Edit").size(230, 300).content(Column.of(table)));
		ui.frame();
		ui.click(cell(table, rows.get(0), NAME));
		ui.press("F2");
		for (int step = 0; step < 6; step++) {
			assertTrue(table.isEditing(), "Tab number " + step + " keeps the edit, whatever the column");
			final Widget editor = editor(table);
			assertTrue(editor.getOrigin().x() >= table.getOrigin().x() - 0.5f, "the editor is not left of the table");
			assertTrue(editor.getOrigin().x() < table.getOrigin().x() + table.getSize().x(), "the editor starts inside the table");
			assertTrue(editor.getOrigin().x() + editor.getSize().x() <= table.getOrigin().x() + table.getSize().x() + 0.5f
					|| editor.getSize().x() > table.getSize().x(), "the editor is over the visible part of its cell");
			ui.press("tab");
			ui.frame();
		}
		assertTrue(table.isEditing());
	}

	@Test
	void aParentHiddenUnderAnEditEndsItAndTheNextKeyIsNotEaten() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final Column inner = Column.of(table);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Edit").size(600, 400).content(Column.of(inner)));
		ui.doubleClick(cell(table, rows.get(0), NAME));
		ui.type("Gone");
		inner.setVisible(false);
		ui.frame();
		ui.frame();
		assertFalse(table.isEditing(), "the table is no more shown: the edit is over");
		assertEquals("Gone", rows.get(0).name, "what was typed is written");
		assertEquals(1, this.events.size());
		inner.setVisible(true);
		ui.frame();
		ui.click(cell(table, rows.get(1), NAME));
		ui.press("F2");
		assertTrue(table.isEditing(), "the key is not eaten by a dead edit");
	}

	@Test
	void aPageSwitchedByCodeWhileTheChoiceListIsOpenClosesTheListAndEndsTheEdit() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final TabView tabs = TabView.create();
		tabs.tab("Rows", Column.of(table));
		tabs.tab("Other", Label.create("Other"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Edit").size(600, 400).content(tabs));
		ui.doubleClick(cell(table, rows.get(1), KIND));
		final Select<?> select = (Select<?>) editor(table);
		assertTrue(select.isPopupOpen(), "the list is open");
		tabs.setSelectedIndex(1);
		ui.frame();
		ui.frame();
		assertFalse(select.isPopupOpen(), "the list does not stay over another page");
		assertFalse(table.isEditing());
		assertEquals("b", rows.get(1).kind, "nothing was chosen");
	}

	@Test
	void aPressOnAWidgetOutsideThatTakesNoFocusWritesTheEdit() {
		final List<Item> rows = items(5);
		final Label outside = Label.create("Outside").minHeight(40);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table, outside);
		ui.doubleClick(cell(table, rows.get(1), NAME));
		ui.type("Bob");
		ui.click(outside);
		assertFalse(table.isEditing(), "a press outside the table ends the edit, even on a widget that takes no focus");
		assertEquals("Bob", rows.get(1).name);
		assertEquals(1, this.events.size());
	}

	@Test
	void theEditorOfTheLastRowIsScrolledAboveTheHorizontalScrollbar() {
		final List<Item> rows = items(30);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Edit").size(260, 200).content(Column.of(table)));
		@SuppressWarnings("unchecked")
		final TreeView<Item> tree = ui.find(TreeView.class);
		assertTrue(tree.isOnScrollbar(new Vector2f(table.getOrigin().x() + 5.0f, table.getOrigin().y() + 1.0f)),
				"the columns are wider than the table: the horizontal scrollbar is shown");
		table.focusRows();
		ui.press("end");
		ui.press("F2");
		final Widget editor = editor(table);
		ui.frame();
		final Vector2f low = new Vector2f(editor.getOrigin().x() + 5.0f, editor.getOrigin().y() + 1.0f);
		assertFalse(tree.isOnScrollbar(low), "the scrollbar does not cover the editor of the last row");
		assertTrue(tree.isNodeShown(tree.getSelectedNode()), "the row of the edit is wholly shown, above the scrollbar");
	}

	@Test
	void theWheelAndTheKeysShareOneScrollRangeThatEndsAboveTheHorizontalScrollbar() {
		final List<Item> rows = items(30);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Edit").size(260, 200).content(Column.of(table)));
		@SuppressWarnings("unchecked")
		final TreeView<Item> tree = ui.find(TreeView.class);
		final Vector2f point = new Vector2f(tree.getOrigin().x() + 20.0f, tree.getOrigin().y() + tree.getSize().y() / 2.0f);
		// the wheel, as far as it goes
		for (int step = 0; step < 200; step++) {
			Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 4, point, KeyStatus.down);
			Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 4, point, KeyStatus.up);
			ui.frame();
		}
		final float byWheel = tree.scrollOrigin.y();
		assertTrue(byWheel > 0.0f);
		// the last row, put in view by the keys: the same end of the range
		table.focusRows();
		ui.press("end");
		ui.frame();
		assertTrue(tree.isNodeShown(tree.getSelectedNode()), "the last row is wholly shown, above the scrollbar");
		assertEquals(tree.scrollOrigin.y(), byWheel, 0.5f, "the wheel ends where the keys end: the last row is not under the bar");
		// and a wheel step after that does not jump back
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 4, point, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 4, point, KeyStatus.up);
		ui.frame();
		assertEquals(byWheel, tree.scrollOrigin.y(), 0.5f);
	}

	@Test
	void aPressOnTheScrollbarLeavesTheEditOpen() {
		final List<Item> rows = items(100);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		ui.doubleClick(cell(table, rows.get(0), NAME));
		final float[] rowsArea = table.rowsArea();
		final Vector2f onBar = new Vector2f(rowsArea[0] + rowsArea[2] + 3.0f, rowsArea[1] + rowsArea[3] / 2.0f);
		ui.click(onBar);
		assertTrue(table.isEditing(), "a press on the scrollbar scrolls and does not end the edit");
	}

	@Test
	void theSelectionOfAnEditStartedByKeysSeesTheColumnAlreadyChosen() {
		final List<Item> rows = items(5);
		final Table<Item> table = table(rows);
		final HeadlessUi ui = show(table);
		final List<Boolean> editingAtSelect = new ArrayList<>();
		final List<Integer> columnAtSelect = new ArrayList<>();
		ui.click(cell(table, rows.get(0), NAME));
		ui.press("F2");
		table.onSelectionChange((final List<Item> chosen) -> {
			editingAtSelect.add(table.isEditing());
			columnAtSelect.add(table.focusedColumn());
		});
		ui.press("tab");
		ui.press("tab");
		ui.press("tab");
		assertFalse(editingAtSelect.isEmpty(), "the Tab to the next row selects it");
		assertTrue(editingAtSelect.get(0), "the edit is known when the selection is told");
		assertEquals(NAME, columnAtSelect.get(0), "the column too");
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
