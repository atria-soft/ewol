/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * {@code select} and {@code activate} act as the user on a list, a select, a group of radios and a tree: the row is
 * scrolled to and clicked, the listeners run; an item that is not there is named.
 */
class HeadlessUiSelectTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static List<String> names(final int count) {
		final List<String> out = new ArrayList<>();
		for (int iii = 0; iii < count; iii++) {
			out.add("Name " + iii);
		}
		return out;
	}

	@Test
	void selectChoosesARowOfAListAndTellsItsListener() {
		final List<String> picked = new ArrayList<>();
		final ListView<String> list = ListView.create("Alice", "Bob", "Carol").onSelect(picked::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("List").size(300, 300).content(Column.of(list)));
		ui.select(list, "Bob");
		assertEquals("Bob", list.getSelectedItem());
		ui.select(list, "Carol");
		ui.select(list, "Alice");
		assertEquals(List.of("Bob", "Carol", "Alice"), picked);
	}

	@Test
	void selectScrollsToARowOutOfView() {
		final List<String> picked = new ArrayList<>();
		final List<String> names = names(60);
		final ListView<String> list = ListView.create(names).onSelect(picked::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Long").size(300, 200).content(Column.of(list)));
		ui.select(list, "Name 55");
		ui.select(list, "Name 3");
		ui.select(list, "Name 30");
		assertEquals(List.of("Name 55", "Name 3", "Name 30"), picked);
	}

	@Test
	void activateIsADoubleClickOnTheRow() {
		final List<String> activated = new ArrayList<>();
		final ListView<String> list = ListView.create("Alice", "Bob").onActivate(activated::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Activate").size(300, 300).content(Column.of(list)));
		ui.activate(list, "Bob");
		assertEquals(List.of("Bob"), activated);
		assertEquals("Bob", list.getSelectedItem());
	}

	@Test
	void anItemOutOfTheListIsNamed() {
		final ListView<String> list = ListView.create("Alice", "Bob");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Missing").size(300, 300).content(Column.of(list)));
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.select(list, "Zoe"));
		assertTrue(error.getMessage().contains("has no item Zoe"), error.getMessage());
		assertTrue(error.getMessage().contains("[Alice, Bob]"), error.getMessage());
		assertNull(list.getSelectedItem());
	}

	@Test
	void selectChoosesAValueOfASelect() {
		final List<String> changed = new ArrayList<>();
		final Select<String> select = Select.create("France", "Germany", "Italy").value("France").onChange(
				(final String value) -> changed.add(value));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Select").size(300, 300).content(Column.of(select)));
		ui.select(select, "Italy");
		assertEquals("Italy", select.getValue());
		assertEquals(List.of("Italy"), changed);
		assertTrue(!select.isPopupOpen());
		assertThrows(AssertionError.class, () -> ui.select(select, "Spain"));
	}

	@Test
	void selectChecksARadioOfAGroup() {
		final List<String> changed = new ArrayList<>();
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a", "Apple").add("b", "Berry").add("c", "Cherry")
				.value("a").onChange((final String value) -> changed.add(value));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Radios").size(300, 300).content(Column.of(group)));
		ui.select(group, "c");
		assertEquals("c", group.getValue());
		assertEquals(List.of("c"), changed);
		assertThrows(AssertionError.class, () -> ui.select(group, "z"));
	}

	@Test
	void selectChoosesANodeOfATreeAndNamesAHiddenOne() {
		final TreeNode<String> root = new TreeNode<>("root", "Cities", false);
		final TreeNode<String> france = new TreeNode<>("fr", "France", false);
		final TreeNode<String> paris = new TreeNode<>("paris", "Paris", true);
		final TreeNode<String> berlin = new TreeNode<>("berlin", "Berlin", true);
		france.addChild(paris);
		root.addChild(france);
		root.addChild(berlin);
		root.setExpanded(true);
		final List<String> picked = new ArrayList<>();
		final TreeView<String> tree = TreeView.create(root).showRoot(false).onSelect(node -> picked.add(node.getLabel()));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tree").size(300, 300).content(Column.of(tree)));
		ui.select(tree, berlin);
		assertEquals(List.of("Berlin"), picked);
		final AssertionError error = assertThrows(AssertionError.class, () -> ui.select(tree, paris));
		assertTrue(error.getMessage().contains("expanded"), error.getMessage());
		france.setExpanded(true);
		ui.select(tree, paris);
		assertEquals(List.of("Berlin", "Paris"), picked);
	}
}
