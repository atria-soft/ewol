package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** {@code Select<T>}: items of any type, their text, the value, and the item API (add, remove, removeAt, clear). */
class SelectItemsTest {
	private enum Quality {
		LOW("Low"), MEDIUM("Medium"), HIGH("High");

		private final String label;

		Quality(final String label) {
			this.label = label;
		}

		String label() {
			return this.label;
		}
	}

	/** A select that shows what it displays: its label, first in the row it holds. */
	private static final class ShownSelect<T> extends Select<T> {
		String shown() {
			final MultiContainer row = (MultiContainer) TestAccess.treeChildren(this).get(0);
			return ((Label) row.getChildren().get(0)).getText();
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static boolean key(final Select<?> select, final KeyKeyboard type, final Character character) {
		return WidgetInternals.systemEventEntry(select, new EntrySystem(type, KeyStatus.down, new KeySpecial(), character));
	}

	@Test
	void anItemShowsItsTextAndTheValueIsTheItem() {
		final ShownSelect<Quality> select = new ShownSelect<>();
		select.items(Quality.values()).itemText(Quality::label).value(Quality.MEDIUM);
		assertEquals(Quality.MEDIUM, select.getValue());
		assertEquals(1, select.getSelectedIndex());
		assertEquals("Medium", select.shown());
		// without a text function: String.valueOf
		final ShownSelect<Integer> numbers = new ShownSelect<>();
		numbers.items(1, 2, 3).value(2);
		assertEquals("2", numbers.shown());
	}

	@Test
	void theUserChoiceComesTypedWithItsIndex() {
		final List<Quality> chosen = new ArrayList<>();
		final List<String> both = new ArrayList<>();
		final Select<Quality> select = Select.create(Quality.values()).itemText(Quality::label).value(Quality.LOW)
				.onChange(quality -> chosen.add(quality))
				.onChange((index, quality) -> both.add(index + "=" + quality.label()));
		assertTrue(key(select, KeyKeyboard.DOWN, null));
		assertEquals(List.of(Quality.MEDIUM), chosen);
		assertEquals(List.of("1=Medium"), both);
	}

	@Test
	void theLettersTypedFollowTheTextOfTheItems() {
		final Select<Quality> select = Select.create(Quality.values()).itemText(quality -> "Q " + quality.label());
		assertTrue(key(select, KeyKeyboard.CHARACTER, 'q'));
		assertEquals(Quality.LOW, select.getValue());
		final Select<Quality> labelled = Select.create(Quality.values()).itemText(Quality::label);
		assertTrue(key(labelled, KeyKeyboard.CHARACTER, 'h'));
		assertEquals(Quality.HIGH, labelled.getValue());
	}

	@Test
	void aValueGivenBeforeItsItemIsChosenWhenItArrives() {
		final Select<Quality> select = Select.<Quality>create().value(Quality.HIGH);
		assertNull(select.getValue());
		select.add(Quality.LOW).add(Quality.HIGH);
		assertEquals(Quality.HIGH, select.getValue());
	}

	@Test
	void removeTakesTheItemAndTheSelectionFollows() {
		final Select<String> select = Select.create("a", "b", "c").value("c");
		assertTrue(select.remove("a"));
		assertEquals("c", select.getValue());
		assertEquals(1, select.getSelectedIndex());
		assertFalse(select.remove("zzz"));
		assertFalse(select.remove(null), "nothing chosen: remove(getValue()) removes nothing");
		select.removeAt(1);
		assertNull(select.getValue());
		assertEquals(List.of("b"), select.getItems());
		select.clear();
		assertEquals(0, select.getItemCount());
	}

	@Test
	void setItemsKeepsTheIndexOfADuplicateThatIsStillThere() {
		final Select<String> select = Select.create("A", "B", "A").selectedIndex(2);
		select.setItems(select.getItems());
		assertEquals(2, select.getSelectedIndex(), "the same list: the selection stays on index 2, not the first A");
		select.setItems(List.of("C", "B", "A"));
		assertEquals(2, select.getSelectedIndex(), "the item is still equal at its index");
		select.setItems(List.of("A", "B", "C", "A"));
		assertEquals(0, select.getSelectedIndex(), "its index holds another item: the first place of the item");
		select.setItems(List.of("X"));
		assertEquals(-1, select.getSelectedIndex(), "the item is gone");
	}

	@Test
	void aNullItemOrTextThrowsAndNamesTheFix() {
		final Select<String> select = Select.create("a");
		final IllegalArgumentException add = assertThrows(IllegalArgumentException.class, () -> select.add(null));
		assertTrue(add.getMessage().contains("setValue(null)"), add.getMessage());
		assertThrows(IllegalArgumentException.class, () -> select.setItems(null));
		assertThrows(IllegalArgumentException.class, () -> select.setItems(java.util.Arrays.asList("x", null)));
		assertThrows(IllegalArgumentException.class, () -> select.setItemText(null));
		final IllegalStateException text = assertThrows(IllegalStateException.class,
				() -> Select.create("a").value("a").itemText(item -> null));
		assertTrue(text.getMessage().contains("return \"\""), text.getMessage());
		assertEquals(List.of("a"), select.getItems(), "a refused list changes nothing");
	}
}
