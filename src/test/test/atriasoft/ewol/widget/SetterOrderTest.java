package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** The setters work in any order: the same calls in another order give the same widget, in or out of a window. */
class SetterOrderTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aSliderValueAndRangeGiveTheSameInEitherOrder() {
		assertEquals(50.0, Slider.create().value(50).range(0, 100).getValue(), 0.001);
		assertEquals(50.0, Slider.create().range(0, 100).value(50).getValue(), 0.001);
	}

	@Test
	void aNumberFieldKeepsTheValueAskedFor() {
		assertEquals(25.0, NumberField.create().value(25).range(0, 100).getValue(), 0.001);
		final NumberField narrow = NumberField.create().range(0, 10).value(25);
		assertEquals(10.0, narrow.getValue(), 0.001, "kept in the range for now");
		narrow.range(0, 100);
		assertEquals(25.0, narrow.getValue(), 0.001, "the 25 asked for comes back with a wider range");
		assertEquals(1.23, NumberField.create().decimals(2).value(1.234).getValue(), 1e-9);
		assertEquals(1.23, NumberField.create().value(1.234).decimals(2).getValue(), 1e-9);
	}

	@Test
	void aSelectGivesTheSameSelectionInEitherOrder() {
		assertEquals("b", Select.create().selectedIndex(1).items("a", "b").getSelectedValue());
		assertEquals("b", Select.create().items("a", "b").selectedIndex(1).getSelectedValue());
		assertEquals("b", Select.create().selectedValue("b").items("a", "b").getSelectedValue());
		assertEquals("b", Select.create().items("a", "b").selectedValue("b").getSelectedValue());
	}

	@Test
	void anIndexPastTheItemsWaitsForItsItem() {
		final Select select = Select.create().items("a", "b").selectedIndex(5);
		assertEquals(-1, select.getSelectedIndex(), "no item 5 yet: nothing selected, no clamp");
		select.addItem("c");
		select.addItem("d");
		select.addItem("e");
		assertEquals(-1, select.getSelectedIndex());
		select.addItem("f");
		assertEquals(5, select.getSelectedIndex(), "selected when the item exists");
		assertEquals("f", select.getSelectedValue());
	}

	@Test
	void aRadioGroupGivesTheSameSelectionBeforeOrAfterItsRadios() {
		final RadioGroup before = RadioGroup.vertical();
		before.setSelectedIndex(1);
		before.addRadio("a").addRadio("b").addRadio("c");
		final RadioGroup after = RadioGroup.vertical().addRadio("a").addRadio("b").addRadio("c");
		after.setSelectedIndex(1);
		for (final RadioGroup group : List.of(before, after)) {
			assertEquals(1, group.getSelectedIndex());
			assertFalse(group.getRadioButtons().get(0).isChecked());
			assertTrue(group.getRadioButtons().get(1).isChecked());
			assertFalse(group.getRadioButtons().get(2).isChecked());
		}
	}

	/** Whether a widget and every widget above it, up to the root, are shown. */
	private static boolean shownIn(final Widget root, final Widget target) {
		if (root == target) {
			return root.isVisible();
		}
		for (final Widget child : root.getChildWidgets()) {
			if (child != null && (child == target || isUnder(child, target))) {
				return root.isVisible() && shownIn(child, target);
			}
		}
		return false;
	}

	private static boolean isUnder(final Widget root, final Widget target) {
		for (final Widget child : root.getChildWidgets()) {
			if (child != null && (child == target || isUnder(child, target))) {
				return true;
			}
		}
		return false;
	}

	/** Whether the content of a section shows: the label added to it, and what holds it, are shown. */
	private static boolean contentShown(final Section section, final Label content) {
		section.add(content);
		return shownIn(section, content);
	}

	@Test
	void aSectionGivesTheSameStateInEitherOrder() {
		final Section first = Section.create("s").checked(false).checkable(true);
		final Section second = Section.create("s").checkable(true).checked(false);
		for (final Section section : List.of(first, second)) {
			assertFalse(section.isChecked());
			assertFalse(contentShown(section, new Label("content")), "unchecked: the content is hidden");
		}
		final Section plain = Section.create("s").checkable(true).checked(false).checkable(false);
		assertFalse(plain.isCheckable());
		assertTrue(contentShown(plain, new Label("content")), "no box: the content shows");
	}

	@Test
	void aSelectedNodeSetBeforeTheTreeIsKeptWhenTheTreeComes() {
		final TreeNode<String> root = new TreeNode<>("root", "root");
		final TreeNode<String> child = new TreeNode<>("child", "child");
		root.addChild(child);
		final TreeView<String> tree = new TreeView<>();
		tree.setSelectedNode(child);
		tree.setRootNode(root);
		assertSame(child, tree.getSelectedNode());
		final TreeView<String> other = new TreeView<>();
		other.setSelectedNode(child);
		other.setRootNode(new TreeNode<>("elsewhere", "elsewhere"));
		assertNull(other.getSelectedNode(), "a node that is not in the tree shown is dropped");
	}

	@Test
	void aWidgetInAWindowGivesTheSameValueAsOneOutOfIt() {
		final Slider slider = Slider.create();
		final Window first = new Window();
		first.setSubWidget(slider);
		slider.value(50).range(0, 100);
		final Slider other = Slider.create().value(50).range(0, 100);
		new Window().setSubWidget(other);
		assertEquals(other.getValue(), slider.getValue(), 0.001);
		assertEquals(50.0, slider.getValue(), 0.001);

		final NumberField field = NumberField.create();
		new Window().setSubWidget(field);
		field.value(25).range(0, 100).decimals(1);
		final NumberField out = NumberField.create().value(25).range(0, 100).decimals(1);
		assertEquals(out.getValue(), field.getValue(), 1e-9);
		assertEquals(out.getText(), field.getText());

		final Select select = Select.create();
		new Window().setSubWidget(select);
		select.selectedIndex(1).items("a", "b");
		assertEquals("b", select.getSelectedValue());
	}
}
