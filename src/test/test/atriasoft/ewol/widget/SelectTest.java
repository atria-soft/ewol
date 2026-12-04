package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.meta.MetaTestAccess;
import org.atriasoft.ewol.widget.meta.SelectList;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The keyboard of a select: closed (the value changes at once, the list opens), and in its popup
 * (arrows, Home/End, pages, Enter, Escape, type-ahead); the rows its list draws.
 */
class SelectTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);
	private static final List<String> FRUITS = List.of("Apple", "Apricot", "Banana", "Blueberry", "Cherry");

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** A select that counts the openings instead of needing a window. */
	private static final class CountingSelect extends Select<String> {
		int opened = 0;

		@Override
		protected void openSelectPopup() {
			this.opened++;
		}
	}

	private static boolean key(final org.atriasoft.ewol.widget.Widget widget, final KeyKeyboard type,
			final Character character, final boolean alt) {
		final KeySpecial special = new KeySpecial();
		if (alt) {
			special.setAltLeft(true);
		}
		return WidgetInternals.systemEventEntry(widget, new EntrySystem(type, KeyStatus.down, special, character));
	}

	private static boolean key(final org.atriasoft.ewol.widget.Widget widget, final KeyKeyboard type) {
		return key(widget, type, null, false);
	}

	private static boolean typed(final org.atriasoft.ewol.widget.Widget widget, final char character) {
		return key(widget, KeyKeyboard.CHARACTER, character, false);
	}

	private static Select<String> select(final int index, final List<Integer> signals) {
		return Select.create(FRUITS).selectedIndex(index).onIndexChange(signals::add);
	}

	// ========================================================================
	// The closed select
	// ========================================================================

	@Test
	void upAndDownChangeTheValueWithoutOpeningAndEmitTheEvent() {
		final List<Integer> signals = new ArrayList<>();
		final Select<String> select = select(1, signals);
		assertTrue(key(select, KeyKeyboard.DOWN));
		assertEquals(2, select.getSelectedIndex());
		assertEquals("Banana", select.getValue());
		assertTrue(key(select, KeyKeyboard.UP));
		assertTrue(key(select, KeyKeyboard.UP));
		assertEquals(0, select.getSelectedIndex());
		assertEquals(List.of(2, 1, 0), signals);
	}

	@Test
	void theIndexAndItemListenerIsCalledOncePerChangeAndNotBySetters() {
		final List<String> both = new ArrayList<>();
		final List<String> items = new ArrayList<>();
		final Select<String> select = Select.create(FRUITS).selectedIndex(1);
		// the lambdas with one and two parameters are told apart by their arity
		select.onChange((final Integer index, final String value) -> both.add(index + "=" + value));
		select.onChange(value -> items.add(value));
		select.onChange((index, value) -> both.add(index + "/" + value));
		select.setSelectedIndex(3);
		select.setValue("Cherry");
		assertTrue(both.isEmpty(), "a setter never emits");
		key(select, KeyKeyboard.START);
		key(select, KeyKeyboard.START);
		assertEquals(List.of("0=Apple", "0/Apple"), both);
		assertEquals(List.of("Apple"), items);
		key(select, KeyKeyboard.DOWN);
		assertEquals(List.of("0=Apple", "0/Apple", "1=Apricot", "1/Apricot"), both);
	}

	@Test
	void theValueStopsAtTheEndsAndSaysNothingWhenItDoesNotChange() {
		final List<Integer> signals = new ArrayList<>();
		final Select<String> select = select(0, signals);
		assertTrue(key(select, KeyKeyboard.UP));
		assertEquals(0, select.getSelectedIndex());
		assertTrue(signals.isEmpty());
		key(select, KeyKeyboard.END);
		assertEquals(4, select.getSelectedIndex());
		key(select, KeyKeyboard.DOWN);
		assertEquals(List.of(4), signals);
		key(select, KeyKeyboard.START);
		assertEquals(0, select.getSelectedIndex());
		assertEquals(List.of(4, 0), signals);
	}

	@Test
	void withNoValueDownTakesTheFirstItemAndUpTheLast() {
		final Select<String> down = select(-1, new ArrayList<>());
		key(down, KeyKeyboard.DOWN);
		assertEquals(0, down.getSelectedIndex());
		final Select<String> up = select(-1, new ArrayList<>());
		key(up, KeyKeyboard.UP);
		assertEquals(4, up.getSelectedIndex());
	}

	@Test
	void spaceAndAltDownOpenTheList() {
		final CountingSelect select = new CountingSelect();
		select.setItems(FRUITS);
		select.setSelectedIndex(1);
		assertTrue(typed(select, ' '));
		assertTrue(key(select, KeyKeyboard.DOWN, null, true));
		assertTrue(key(select, KeyKeyboard.UP, null, true));
		assertEquals(3, select.opened);
		assertEquals(1, select.getSelectedIndex(), "opening changes nothing");
	}

	@Test
	void enterDoesNotOpenTheListAndGoesOn() {
		final CountingSelect select = new CountingSelect();
		select.setItems(FRUITS);
		assertFalse(typed(select, '\n'));
		assertFalse(typed(select, '\r'));
		assertEquals(0, select.opened);
	}

	@Test
	void lettersOnTheClosedSelectJumpToTheNextItemThatStartsWithThem() {
		final List<Integer> signals = new ArrayList<>();
		final Select<String> select = select(0, signals);
		assertTrue(typed(select, 'b'));
		assertEquals("Banana", select.getValue());
		assertEquals(List.of(2), signals);
	}

	@Test
	void anEmptySelectTakesNoKey() {
		final Select<String> select = Select.<String>create();
		assertFalse(key(select, KeyKeyboard.DOWN));
		assertFalse(typed(select, ' '));
	}

	@Test
	void theKeysThatAreNotTheSelectsGoOn() {
		final Select<String> select = select(0, new ArrayList<>());
		assertFalse(key(select, KeyKeyboard.LEFT));
		assertFalse(typed(select, (char) 0x1B), "Escape means nothing on a closed select");
		assertFalse(key(select, KeyKeyboard.CHARACTER, 'a', true), "Alt+letter is a shortcut");
	}

	// ========================================================================
	// The popup and its list
	// ========================================================================

	private static SelectPopup popup(final List<String> items, final int current) {
		final SelectPopup popup = SelectPopup.create(items, current).anchorPosition(new Vector2f(100, 400), new Vector2f(160, 32));
		// shown over a window (closing a list that is not shown does nothing), then laid out as in a 800x600 one
		popup.show(EwolTestContext.window());
		WidgetInternals.measure(popup);
		WidgetInternals.setSize(popup, WINDOW);
		WidgetInternals.onLayout(popup);
		return popup;
	}

	private static List<String> numbered(final int count) {
		final List<String> items = new ArrayList<>();
		for (int iii = 0; iii < count; iii++) {
			items.add(String.format("Item %03d", iii));
		}
		return items;
	}

	@Test
	void theKeysOfThePopupMoveTheHighlightAndEnterChoosesIt() {
		final SelectPopup popup = popup(FRUITS, 1);
		final List<Integer> chosen = new ArrayList<>();
		popup.onChoose(chosen::add);
		final SelectList list = MetaTestAccess.selectList(popup);
		assertEquals(1, list.getModel().getHighlighted(), "the current value is highlighted on open");
		assertTrue(key(popup, KeyKeyboard.DOWN));
		assertTrue(key(popup, KeyKeyboard.DOWN));
		assertEquals(3, list.getModel().getHighlighted());
		assertEquals(1, list.getModel().getCurrent(), "moving does not change the value");
		assertTrue(key(popup, KeyKeyboard.END));
		assertEquals(4, list.getModel().getHighlighted());
		assertTrue(key(popup, KeyKeyboard.START));
		assertEquals(0, list.getModel().getHighlighted());
		assertTrue(chosen.isEmpty());
		key(popup, KeyKeyboard.DOWN);
		assertTrue(typed(popup, '\n'));
		assertEquals(List.of(1), chosen);
	}

	@Test
	void spaceChoosesTheHighlightedItemToo() {
		final SelectPopup popup = popup(FRUITS, 0);
		final List<Integer> chosen = new ArrayList<>();
		popup.onChoose(chosen::add);
		key(popup, KeyKeyboard.DOWN);
		typed(popup, ' ');
		assertEquals(List.of(1), chosen);
	}

	@Test
	void escapeClosesWithoutAChoice() {
		final SelectPopup popup = popup(FRUITS, 2);
		final List<Integer> chosen = new ArrayList<>();
		final int[] closed = { 0 };
		popup.onChoose(chosen::add);
		popup.onClose(result -> closed[0]++);
		key(popup, KeyKeyboard.DOWN);
		assertTrue(typed(popup, (char) 0x1B));
		assertTrue(chosen.isEmpty());
		assertEquals(1, closed[0]);
		// A closed popup answers nothing more.
		typed(popup, '\n');
		assertTrue(chosen.isEmpty());
		assertEquals(1, closed[0]);
	}

	@Test
	void aClickOutsideClosesWithoutAChoice() {
		final SelectPopup popup = popup(FRUITS, 2);
		final int[] closed = { 0 };
		popup.onClose(result -> closed[0]++);
		assertTrue(WidgetInternals.systemEventInput(popup, new InputSystem(KeyType.mouse, KeyStatus.pressSingle, 1, new Vector2f(700, 100), popup, 0,
				new KeySpecial())));
		assertEquals(1, closed[0]);
	}

	@Test
	void lettersInThePopupJumpToTheMatchingItem() {
		final SelectPopup popup = popup(FRUITS, 0);
		typed(popup, 'b');
		assertEquals(2, MetaTestAccess.selectList(popup).getModel().getHighlighted());
		typed(popup, 'l');
		assertEquals(3, MetaTestAccess.selectList(popup).getModel().getHighlighted(), "\"bl\" is Blueberry");
	}

	@Test
	void aLongListIsAtMostMaxRowsHighAndScrollsToTheCurrentValue() {
		final SelectPopup popup = popup(numbered(200), 120);
		final SelectList list = MetaTestAccess.selectList(popup);
		final float row = list.getRowHeight();
		assertEquals(row * list.getMaxRows(), list.getSize().y(), 0.01f);
		final int[] visible = list.getVisibleRows();
		assertTrue(visible[0] <= 120 && 120 <= visible[1], "the current row shows: " + visible[0] + ".." + visible[1]);
		assertTrue(visible[1] - visible[0] + 1 <= list.getMaxRows() + 1, "only the rows in view: " + visible[0] + ".." + visible[1]);
		assertEquals(120, list.getModel().getHighlighted());
	}

	@Test
	void aShortListIsAsHighAsItsItems() {
		final SelectPopup popup = popup(FRUITS, 0);
		final SelectList list = MetaTestAccess.selectList(popup);
		assertEquals(5 * list.getRowHeight(), list.getSize().y(), 0.01f);
		assertEquals(0.0f, list.getScroll(), 0.01f);
	}

	@Test
	void theKeyboardScrollsTheListToKeepTheHighlightInView() {
		final SelectPopup popup = popup(numbered(200), 0);
		final SelectList list = MetaTestAccess.selectList(popup);
		for (int iii = 0; iii < 30; iii++) {
			key(popup, KeyKeyboard.DOWN);
		}
		assertEquals(30, list.getModel().getHighlighted());
		int[] visible = list.getVisibleRows();
		assertTrue(visible[0] <= 30 && 30 <= visible[1]);
		assertTrue(list.getScroll() > 0.0f);
		key(popup, KeyKeyboard.END);
		assertEquals(199, list.getModel().getHighlighted());
		visible = list.getVisibleRows();
		assertEquals(199, visible[1]);
		key(popup, KeyKeyboard.PAGE_UP);
		assertEquals(199 - (list.getMaxRows() - 1), list.getModel().getHighlighted());
		key(popup, KeyKeyboard.START);
		assertEquals(0, list.getModel().getHighlighted());
		assertEquals(0.0f, list.getScroll(), 0.01f);
	}

	@Test
	void theListIsAtLeastAsWideAsTheSelect() {
		final SelectPopup popup = popup(List.of("A", "B"), 0);
		assertTrue(popup.getFrameSize().x() >= 160.0f, "frame width " + popup.getFrameSize().x());
	}

	@Test
	void theListAboveTheSelectWhenThereIsNoRoomBelow() {
		final SelectPopup popup = SelectPopup.create(numbered(50), 0).anchorPosition(new Vector2f(100, 40), new Vector2f(160, 32));
		WidgetInternals.measure(popup);
		WidgetInternals.setSize(popup, WINDOW);
		WidgetInternals.onLayout(popup);
		assertTrue(popup.getFrameOrigin().y() >= 72.0f, "frame bottom " + popup.getFrameOrigin().y());
		assertNotNull(MetaTestAccess.selectList(popup));
	}

	@Test
	void aClickOnARowChoosesIt() {
		final SelectPopup popup = popup(FRUITS, 0);
		final List<Integer> chosen = new ArrayList<>();
		popup.onChoose(chosen::add);
		final SelectList list = MetaTestAccess.selectList(popup);
		// the third row (index 2), 1.5 rows under the top of the list
		final Vector2f pos = list.getOrigin().add(10, list.getSize().y() - list.getRowHeight() * 2.5f);
		assertTrue(WidgetInternals.systemEventInput(popup, new InputSystem(KeyType.mouse, KeyStatus.pressSingle, 1, pos, popup, 0, new KeySpecial())));
		assertEquals(List.of(2), chosen);
	}

	@Test
	void anIndexSetBeforeTheItemsIsSelectedWhenTheyArrive() {
		// it was clamped to the empty list: -1, and the item asked for was never selected
		final Select<String> before = Select.<String>create().selectedIndex(1).items("x", "y", "z");
		assertEquals(1, before.getSelectedIndex());
		assertEquals("y", before.getValue());
		assertEquals(1, Select.<String>create().items("x", "y", "z").selectedIndex(1).getSelectedIndex());
		assertEquals(1, Select.<String>create().selectedIndex(1).items(List.of("x", "y")).getSelectedIndex());
		// added one by one: selected once its item exists
		final Select<String> added = Select.<String>create().selectedIndex(1).add("x");
		assertEquals(-1, added.getSelectedIndex());
		added.add("y");
		assertEquals(1, added.getSelectedIndex());
		// a selection made afterwards wins over the index waiting for its item
		final Select<String> overridden = Select.<String>create().selectedIndex(2);
		overridden.setSelectedIndex(-1);
		overridden.items("x", "y", "z");
		assertEquals(-1, overridden.getSelectedIndex());
	}

	@Test
	void theIndexWaitingForItsItemIsNotToldAndKeptByTheItemsThatAreTooShort() {
		final List<Integer> told = new ArrayList<>();
		final Select<String> select = Select.<String>create().selectedIndex(1);
		select.onIndexChange(told::add);
		select.items("x", "y");
		assertEquals(1, select.getSelectedIndex());
		assertTrue(told.isEmpty(), "a setter never emits: the selection made when the items arrive is not told");
		// a list too short for the index selects nothing, and keeps the index for a longer list
		final Select<String> tooShort = Select.<String>create().selectedIndex(3).items("x");
		assertEquals(-1, tooShort.getSelectedIndex());
		tooShort.items("a", "b", "c", "d");
		assertEquals(3, tooShort.getSelectedIndex());
	}

	@Test
	void removingAnItemLeavesAnIndexThatWaitsForItsItem() {
		final Select<String> select = Select.<String>create().items("a", "b", "c").selectedIndex(5);
		select.removeAt(0);
		select.add("d");
		select.add("e");
		select.add("f");
		select.add("g");
		// items b c d e f g: index 5 is "g", the sixth one, as asked
		assertEquals(5, select.getSelectedIndex());
		assertEquals("g", select.getValue());
	}

	@Test
	void newItemsKeepTheSelectedItemNotItsIndex() {
		final Select<String> select = Select.<String>create().items("Basel", "Bern", "Zurich").selectedIndex(1);
		assertEquals("Bern", select.getValue());
		select.items("Aarau", "Basel", "Bern", "Zurich");
		assertEquals("Bern", select.getValue(), "an item inserted before the value does not change the value");
		assertEquals(2, select.getSelectedIndex(), "the index followed its item");
		select.items("Zurich", "Bern");
		assertEquals("Bern", select.getValue());
		assertEquals(1, select.getSelectedIndex());
		select.items("Aarau", "Basel");
		assertNull(select.getValue(), "the item is not in the new list: nothing is selected");
		assertEquals(-1, select.getSelectedIndex());
		select.items("Aarau", "Bern");
		assertNull(select.getValue(), "and it does not come back by its old position");
	}

	@Test
	void newItemsTellNothingWhenTheValueMovesOrGoes() {
		final List<String> told = new ArrayList<>();
		final Select<String> select = Select.<String>create().items("b", "c").value("c");
		select.onChange(item -> told.add(item));
		select.items("a", "b", "c");
		select.items("a");
		assertTrue(told.isEmpty(), "a setter never emits");
	}

	@Test
	void anIndexOfTheCodeThatWaitsForItsItemsSurvivesNewItemsTooShort() {
		final Select<String> select = Select.<String>create().selectedIndex(2).items("x").items("y");
		assertEquals(-1, select.getSelectedIndex());
		select.items("a", "b", "c");
		assertEquals("c", select.getValue(), "the index asked for before its items still waits for them");
	}

	@Test
	void aValueThatWaitsForItsItemSurvivesNewItemsWithoutIt() {
		final Select<String> select = Select.<String>create().value("c").items("a", "b");
		assertNull(select.getValue());
		select.items("a", "b", "c");
		assertEquals("c", select.getValue());
	}
}
