package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * {@code ListView<T>}: the items (the API of {@code Select}), the selection set by the code (never told) and by the
 * user (told typed), the activation, the keys, and the scroll that shows the selection.
 */
class ListViewTest {
	/** The list is 300 x 200: a frame of 1 and a padding of 4, rows of 30 from y = 195 (y up) down. */
	private static final float TOP = 195.0f;
	private static final float ROW = 30.0f;

	private record User(String name, int age) {}

	/** A list that shows its scroll. */
	private static final class ProbeList<T> extends ListView<T> {
		float scroll() {
			return this.scrollOrigin.y();
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static <T> ProbeList<T> list(final List<T> items) {
		final ProbeList<T> list = new ProbeList<>();
		list.setItems(items);
		WidgetInternals.measure(list);
		WidgetInternals.setSize(list, new Vector2f(300, 200));
		WidgetInternals.onLayout(list);
		return list;
	}

	private static Vector2f rowCenter(final int row) {
		return new Vector2f(150, TOP - (row + 0.5f) * ROW);
	}

	private static void click(final ListView<?> list, final int row) {
		UserInput.mouse(list, KeyStatus.down, 1, rowCenter(row));
		UserInput.mouse(list, KeyStatus.up, 1, rowCenter(row));
		UserInput.mouse(list, KeyStatus.pressSingle, 1, rowCenter(row));
	}

	private static boolean key(final ListView<?> list, final KeyKeyboard type, final Character character) {
		return WidgetInternals.systemEventEntry(list, new EntrySystem(type, KeyStatus.down, new KeySpecial(), character));
	}

	@Test
	void setItemsKeepsTheIndexOfADuplicateThatIsStillThere() {
		final ProbeList<String> list = list(List.of("A", "B", "A"));
		list.setSelectedIndex(2);
		list.setItems(list.getItems());
		assertEquals(2, list.getSelectedIndex(), "the same list: the selection stays on index 2, not the first A");
		list.setItems(List.of("C", "B", "A"));
		assertEquals(2, list.getSelectedIndex(), "the item is still equal at its index");
		list.setItems(List.of("A", "B", "C", "A"));
		assertEquals(0, list.getSelectedIndex(), "its index holds another item: the first place of the item");
		list.setItems(List.of("X"));
		assertEquals(-1, list.getSelectedIndex(), "the item is gone");
	}

	@Test
	void theItemsAreTheOnesOfASelect() {
		final ListView<String> list = ListView.create("a", "b").add("c");
		assertEquals(List.of("a", "b", "c"), list.getItems());
		list.getItems().clear();
		assertEquals(3, list.getItemCount(), "getItems is a copy");
		assertTrue(list.remove("b"));
		assertFalse(list.remove("zzz"));
		assertFalse(list.remove(null), "nothing selected: remove(getSelectedItem()) removes nothing");
		list.removeAt(0);
		assertEquals(List.of("c"), list.getItems());
		list.clear();
		assertEquals(0, list.getItemCount());
		assertEquals(List.of(1, 2), ListView.create(List.of(1, 2)).getItems());
		assertEquals(0, ListView.<String>create().getItemCount());
	}

	@Test
	void aNullItemOrTextThrowsAndNamesTheFix() {
		final ListView<String> list = ListView.create("a");
		final IllegalArgumentException add = assertThrows(IllegalArgumentException.class, () -> list.add(null));
		assertTrue(add.getMessage().contains("setSelectedItem(null)"), add.getMessage());
		assertThrows(IllegalArgumentException.class, () -> list.setItems(null));
		assertThrows(IllegalArgumentException.class, () -> list.setItems(Arrays.asList("x", null)));
		assertThrows(IllegalArgumentException.class, () -> list.setItemText(null));
		assertThrows(IllegalArgumentException.class, () -> list.setSelectedIndex(-2));
		assertThrows(IndexOutOfBoundsException.class, () -> list.removeAt(1));
		assertEquals(List.of("a"), list.getItems(), "a refused change changes nothing");
		final ListView<String> nullText = list(List.of("a")).itemText(item -> null);
		final IllegalStateException text = assertThrows(IllegalStateException.class,
				() -> WidgetInternals.systemRegenerateDisplay(nullText));
		assertTrue(text.getMessage().contains("return \"\""), text.getMessage());
	}

	@Test
	void theCodeSelectsWithoutTellingInAnyOrder() {
		final List<String> told = new ArrayList<>();
		final ListView<String> list = ListView.<String>create().onSelect(told::add).selectedItem("b");
		assertNull(list.getSelectedItem(), "b is not in the list yet");
		list.add("a").add("b");
		assertEquals("b", list.getSelectedItem());
		assertEquals(1, list.getSelectedIndex());
		list.setSelectedIndex(0);
		assertEquals("a", list.getSelectedItem());
		list.setSelectedItem(null);
		assertEquals(-1, list.getSelectedIndex());
		assertEquals(1, ListView.<String>create().selectedIndex(1).items("x", "y").getSelectedIndex());
		assertTrue(told.isEmpty(), "a setter never emits");
	}

	@Test
	void theSelectionFollowsItsItem() {
		final ListView<String> list = ListView.create("a", "b", "c").selectedItem("c");
		list.remove("a");
		assertEquals("c", list.getSelectedItem());
		assertEquals(1, list.getSelectedIndex());
		list.remove(list.getSelectedItem());
		assertNull(list.getSelectedItem(), "the item selected is gone: none is selected");
		assertEquals(List.of("b"), list.getItems());
	}

	@Test
	void newItemsKeepTheSelectedItemNotItsIndex() {
		final List<String> told = new ArrayList<>();
		final ListView<String> list = ListView.create("Basel", "Bern", "Zurich").selectedItem("Bern");
		list.onSelect(told::add);
		list.items("Aarau", "Basel", "Bern", "Zurich");
		assertEquals("Bern", list.getSelectedItem(), "an item inserted before the selection does not change it");
		assertEquals(2, list.getSelectedIndex());
		list.items("Aarau", "Basel");
		assertNull(list.getSelectedItem(), "the item is not in the new list: nothing is selected");
		list.items("Aarau", "Bern");
		assertNull(list.getSelectedItem());
		assertTrue(told.isEmpty(), "a setter never emits");
		// an index asked for before the items still waits for them
		assertEquals("c", ListView.<String>create().selectedIndex(2).items("x").items("a", "b", "c").getSelectedItem());
	}

	@Test
	void aDoubleClickActivatesTheItemClickedEvenWhenTheSelectionListenerChangesTheList() {
		final List<String> activated = new ArrayList<>();
		final ProbeList<String> list = list(List.of("a", "b", "c"));
		list.onActivate(activated::add);
		list.onSelect(item -> list.removeAt(0));
		UserInput.mouse(list, KeyStatus.pressDouble, 1, rowCenter(2));
		assertEquals(List.of("c"), activated);
		assertEquals(List.of("b", "c"), list.getItems());
	}

	@Test
	void aClickSelectsAndTellsTheItemTypedOnce() {
		final List<User> told = new ArrayList<>();
		final ProbeList<User> list = list(List.of(new User("Alice", 31), new User("Bob", 42)));
		list.itemText(User::name).onSelect(user -> told.add(user));
		click(list, 1);
		assertEquals("Bob", list.getSelectedItem().name());
		click(list, 1);
		assertEquals(List.of(new User("Bob", 42)), told, "the same row again tells nothing");
		// under the last row: the selection stays
		UserInput.mouse(list, KeyStatus.down, 1, new Vector2f(150, 20));
		assertEquals("Bob", list.getSelectedItem().name());
	}

	@Test
	void aDoubleClickOrEnterActivates() {
		final List<String> activated = new ArrayList<>();
		final ProbeList<String> list = list(List.of("a", "b", "c"));
		// nobody listens: Enter is not taken (the default button of a dialog gets it)
		list.setSelectedIndex(0);
		assertFalse(key(list, KeyKeyboard.CHARACTER, '\r'));
		list.onActivate(activated::add);
		assertTrue(key(list, KeyKeyboard.CHARACTER, '\r'));
		UserInput.mouse(list, KeyStatus.pressDouble, 1, rowCenter(2));
		assertEquals(List.of("a", "c"), activated);
		assertEquals("c", list.getSelectedItem(), "a double click selects its row too");
		list.setSelectedIndex(-1);
		assertFalse(key(list, KeyKeyboard.CHARACTER, '\r'), "nothing selected: nothing to activate");
	}

	@Test
	void theKeysMoveTheSelectionAndTellIt() {
		final List<String> told = new ArrayList<>();
		final ProbeList<String> list = list(List.of("apple", "banana", "blueberry", "cherry"));
		list.onSelect(told::add);
		assertTrue(key(list, KeyKeyboard.DOWN, null));
		assertEquals("apple", list.getSelectedItem(), "nothing selected: Down goes to the first");
		key(list, KeyKeyboard.DOWN, null);
		key(list, KeyKeyboard.END, null);
		key(list, KeyKeyboard.DOWN, null);
		key(list, KeyKeyboard.START, null);
		key(list, KeyKeyboard.UP, null);
		assertEquals(List.of("apple", "banana", "cherry", "apple"), told, "a move that changes nothing tells nothing");
		// the letters typed jump to the next item that starts with them
		key(list, KeyKeyboard.CHARACTER, 'b');
		assertEquals("banana", list.getSelectedItem());
		key(list, KeyKeyboard.CHARACTER, 'b');
		assertEquals("blueberry", list.getSelectedItem());
		assertFalse(key(list, KeyKeyboard.CHARACTER, ' '), "Space is not taken");
		assertFalse(WidgetInternals.systemEventEntry(ListView.<String>create(), new EntrySystem(KeyKeyboard.DOWN, KeyStatus.down, new KeySpecial(), null)), "an empty list takes no key");
	}

	@Test
	void theSelectionIsScrolledIntoView() {
		final List<Integer> numbers = new ArrayList<>();
		for (int iii = 0; iii < 100; iii++) {
			numbers.add(iii);
		}
		final ProbeList<Integer> list = list(numbers);
		assertEquals(0.0f, list.scroll());
		key(list, KeyKeyboard.END, null);
		// 100 rows of 30 in a view of 190: the last one at the bottom
		assertEquals(100 * ROW - 190.0f, list.scroll(), 0.5f);
		key(list, KeyKeyboard.START, null);
		assertEquals(0.0f, list.scroll());
		// the code selects: scrolled once drawn
		list.setSelectedItem(50);
		WidgetInternals.systemRegenerateDisplay(list);
		assertTrue(list.scroll() <= 50 * ROW && list.scroll() + 190.0f >= 51 * ROW, "row 50 shows: " + list.scroll());
	}

	@Test
	void aDisabledListTakesNoInput() {
		final List<String> told = new ArrayList<>();
		final ProbeList<String> list = list(List.of("a", "b"));
		list.onSelect(told::add).disabled(true);
		click(list, 1);
		assertFalse(key(list, KeyKeyboard.DOWN, null));
		assertTrue(told.isEmpty());
		assertNull(list.getSelectedItem());
	}
}
