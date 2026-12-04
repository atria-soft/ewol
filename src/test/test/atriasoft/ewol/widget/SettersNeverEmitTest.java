package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * A setter never emits, even when it moves the value (a new range, new decimals, new items): only what the user does
 * does. Each test gives every setter of a widget with a listener attached, then one real user action.
 */
class SettersNeverEmitTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aSliderTellsTheUserOnly() {
		final List<Double> seen = new ArrayList<>();
		final Slider slider = Slider.create().onChange(seen::add);
		slider.setValue(5);
		slider.setMin(1);
		slider.setMax(8);
		slider.setStep(2);
		slider.setRange(0, 100);
		slider.setValue(500);
		slider.setMax(50);
		assertEquals(50.0, slider.getValue(), 0.001, "the range moved the value");
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		slider.setStep(1);
		slider.setValue(5);
		UserInput.key(slider, KeyKeyboard.RIGHT);
		assertEquals(List.of(6.0), seen);
	}

	@Test
	void aNumberFieldTellsTheUserOnly() {
		final List<Double> seen = new ArrayList<>();
		final NumberField field = NumberField.create().onChange(seen::add);
		field.setValue(5);
		field.setMin(1);
		field.setMax(8);
		field.setRange(0, 3);
		assertEquals(3.0, field.getValue(), 0.001, "the range moved the value");
		field.setDecimals(2);
		field.setIncrement(2);
		field.setDecimals(0);
		field.setValue(2);
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		field.step(-1);
		assertEquals(List.of(0.0), seen);
	}

	@Test
	void aSelectTellsTheUserOnly() {
		final List<String> items = new ArrayList<>();
		final List<Integer> indexes = new ArrayList<>();
		final Select<String> select = Select.<String>create().onChange((final String item) -> items.add(item)).onIndexChange(indexes::add);
		select.setItems(List.of("a", "b", "c"));
		select.add("d");
		select.setSelectedIndex(1);
		select.setValue("c");
		select.removeAt(0);
		select.setSelectedIndex(5);
		select.setItems(List.of("x", "y"));
		select.setValue("y");
		select.clear();
		assertTrue(items.isEmpty() && indexes.isEmpty(), "no setter emits: " + items + indexes);
		select.setItems(List.of("a", "b", "c"));
		select.setSelectedIndex(0);
		UserInput.key(select, KeyKeyboard.DOWN);
		assertEquals(List.of("b"), items);
		assertEquals(List.of(1), indexes);
	}

	@Test
	void aRadioGroupTellsTheUserOnly() {
		final List<String> texts = new ArrayList<>();
		final List<Integer> indexes = new ArrayList<>();
		final RadioGroup<String> group = RadioGroup.<String>vertical().onChange(texts::add).onIndexChange(indexes::add);
		group.setSelectedIndex(1);
		group.add("a").add("b").add("c");
		group.setSelectedIndex(2);
		group.setSelectedIndex(-1);
		group.getRadioButtons().get(0).setChecked(true);
		assertTrue(texts.isEmpty() && indexes.isEmpty(), "no setter emits: " + texts + indexes);
		UserInput.click(group.getRadioButtons().get(2).getIndicator());
		assertEquals(List.of("c"), texts);
		assertEquals(List.of(2), indexes);
		assertEquals(2, group.getSelectedIndex());
	}

	@Test
	void aRadioButtonTellsTheUserOnly() {
		final List<Boolean> seen = new ArrayList<>();
		final RadioButton radio = RadioButton.create("r").onChange(seen::add);
		radio.setChecked(true);
		radio.setChecked(false);
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		UserInput.click(radio.getIndicator());
		assertEquals(List.of(true), seen);
	}

	@Test
	void aCheckBoxTellsTheUserOnly() {
		final List<Boolean> seen = new ArrayList<>();
		final CheckBox box = new CheckBox("c").onChange(seen::add);
		box.setChecked(true);
		box.toggle();
		box.setChecked(true);
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		UserInput.click(UserInput.find(box, CheckMark.class));
		assertEquals(List.of(false), seen);
	}

	@Test
	void aCheckMarkTellsTheUserOnly() {
		final List<Boolean> seen = new ArrayList<>();
		final CheckMark mark = CheckMark.create().onChange(seen::add);
		mark.setChecked(true);
		mark.toggle();
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		UserInput.click(mark);
		assertEquals(List.of(true), seen);
	}

	@Test
	void aSplitPaneTellsTheDragOnly() {
		final List<Float> seen = new ArrayList<>();
		final SplitPane split = SplitPane.horizontal().onChange(seen::add);
		split.setSplitPosition(0.3f);
		split.setSplitPosition(0.5f);
		WidgetInternals.measure(split);
		WidgetInternals.setSize(split, new Vector2f(400, 100));
		WidgetInternals.onLayout(split);
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		// the separator lies at the middle: 200 px
		UserInput.mouse(split, KeyStatus.down, 1, new Vector2f(201, 50));
		UserInput.mouse(split, KeyStatus.move, 1, new Vector2f(241, 50));
		UserInput.mouse(split, KeyStatus.up, 1, new Vector2f(241, 50));
		assertEquals(1, seen.size());
		assertEquals(0.6f, seen.get(0), 0.03f);
	}

	@Test
	void aSectionTellsTheUserOnly() {
		final List<Boolean> seen = new ArrayList<>();
		final Section section = Section.create("s").onCheckedChange(seen::add);
		section.setChecked(false);
		section.checkable(true);
		section.setChecked(true);
		section.checked(false);
		section.checkable(false);
		section.checkable(true);
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		section.setChecked(true);
		UserInput.click(UserInput.find(section, CheckMark.class));
		assertEquals(List.of(false), seen);
		assertTrue(!section.isChecked());
	}

	@Test
	void aTreeViewTellsTheUserOnly() {
		final List<String> selected = new ArrayList<>();
		final List<String> expanded = new ArrayList<>();
		final List<String> collapsed = new ArrayList<>();
		final TreeView<String> tree = TreeView.<String>create().onSelect(node -> selected.add(node.getData()))
				.onExpand(node -> expanded.add(node.getData())).onCollapse(node -> collapsed.add(node.getData()));
		final TreeNode<String> root = new TreeNode<>("root", "root");
		final TreeNode<String> child = new TreeNode<>("child", "child");
		root.addChild(child);
		tree.setSelectedNode(child);
		tree.setRootNode(root);
		tree.setSelectedNode(root);
		tree.expandAll();
		tree.collapseAll();
		root.setExpanded(true);
		tree.setSelectedNode(null);
		assertTrue(selected.isEmpty() && expanded.isEmpty() && collapsed.isEmpty(),
				"no setter emits: " + selected + expanded + collapsed);
		WidgetInternals.setSize(tree, new Vector2f(300, 200));
		tree.setSelectedNode(root);
		UserInput.key(tree, KeyKeyboard.DOWN);
		assertEquals(List.of("child"), selected);
	}

	/** A color picker that gives its popup (it has no window to push it in). */
	private static final class OpenPicker extends ColorPicker {
		ColorPickerDialog open() {
			return createPopup();
		}
	}

	@Test
	void aColorPickerTellsTheUserOnly() {
		final List<Color> seen = new ArrayList<>();
		final OpenPicker picker = new OpenPicker();
		picker.onChange(seen::add);
		picker.setValue(Color.RED);
		picker.setValue(Color.BLUE);
		assertTrue(seen.isEmpty(), "no setter emits: " + seen);
		final ColorPickerDialog popup = picker.open();
		assertNotNull(popup);
		popup.pick(Color.GREEN);
		assertEquals(List.of(Color.GREEN), seen);
	}

	@Test
	void aTextFieldTellsTheTypingOnly() {
		final List<String> seen = new ArrayList<>();
		final TextField field = TextField.create().onChange(seen::add);
		field.setText("abc");
		field.setText("");
		field.setText("abc");
		assertTrue(seen.isEmpty(), "setText never emits: " + seen);
		UserInput.type(field, 'z');
		assertEquals(List.of("abcz"), seen);
	}
}
