package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A misuse throws, and its message names the fix: the call that was wrong, and what to give instead. */
class FailLoudTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** The exception of a call, its type checked, whose message has to hold every part given. */
	private static void fails(final Class<? extends RuntimeException> type, final Runnable call, final String... parts) {
		final RuntimeException error = assertThrows(type, call::run);
		for (final String part : parts) {
			assertTrue(error.getMessage() != null && error.getMessage().contains(part),
					"the message has to say \"" + part + "\": " + error.getMessage());
		}
	}

	@Test
	void aNullListenerNamesTheEvent() {
		fails(IllegalArgumentException.class, () -> new Button().onClick(null), "the listener of Button.CLICK is null");
		fails(IllegalArgumentException.class, () -> Slider.create().onChange(null),
				"the listener of Slider.CHANGE is null");
		fails(IllegalArgumentException.class, () -> new Button().subscribe(Button.CLICK, (Runnable) null),
				"the listener of Button.CLICK is null");
	}

	@Test
	void aDestroyedWidgetRefusesAListenerAndSaysToBuildANewOne() {
		final Button button = new Button();
		button.dispose();
		fails(IllegalStateException.class, () -> button.onClick(() -> {}), "Button is destroyed", "build a new widget");
	}

	@Test
	void anEventOfAnotherWidgetIsRefusedAndNamesTheRightOnes() {
		final WidgetEvent<Void> foreign = Label.CLICK;
		fails(IllegalArgumentException.class, () -> new Button().subscribe(foreign, () -> {}),
				"Label.CLICK is an event of Label, not of Button", "give one of the event constants of Button");
	}

	@Test
	void aThemeListenerNeedsItsOwner() {
		fails(IllegalArgumentException.class, () -> ThemeManager.onChange(null, (final Object self, final org.atriasoft.ewol.theme.Theme theme) -> {}),
				"the owner is null");
	}

	@Test
	void aSliderRefusesWhatItCannotHold() {
		fails(IllegalArgumentException.class, () -> Slider.create().setValue(Double.NaN), "Slider.setValue(NaN)",
				"give a finite number");
		fails(IllegalArgumentException.class, () -> Slider.create().setStep(-1), "Slider.setStep(-1.0)",
				"give a step of 0");
		fails(IllegalArgumentException.class, () -> Slider.create().range(5, 1), "Slider.setRange(5.0, 1.0)",
				"the minimum is above the maximum");
	}

	@Test
	void aNumberFieldRefusesWhatItCannotHold() {
		fails(IllegalArgumentException.class, () -> NumberField.create().setValue(Double.NaN),
				"NumberField.setValue(NaN)", "give a number");
		fails(IllegalArgumentException.class, () -> NumberField.create().decimals(-1), "NumberField.setDecimals(-1)",
				"give 0 to 18 decimals");
		fails(IllegalArgumentException.class, () -> NumberField.create().decimals(19), "NumberField.setDecimals(19)",
				"give 0 to 18 decimals");
		fails(IllegalArgumentException.class, () -> NumberField.create().increment(0), "NumberField.setIncrement(0.0)",
				"give a step above 0");
		fails(IllegalArgumentException.class, () -> NumberField.create().setValue(Double.POSITIVE_INFINITY),
				"NumberField.setValue(Infinity)", "give a finite number");
		// in units of the last decimal, 100 with 18 decimals is beyond a long: refused, not saturated in silence
		fails(IllegalArgumentException.class, () -> NumberField.create().range(0, 100).decimals(18),
				"NumberField.setDecimals(18)", "the maximum 100.0 does not fit with 18 decimals", "give fewer decimals");
		fails(IllegalArgumentException.class, () -> NumberField.create().decimals(18).setValue(1e10),
				"NumberField.setValue(1.0E10)", "give fewer decimals");
	}

	@Test
	void aSelectRefusesAnIndexThatIsNotOne() {
		fails(IllegalArgumentException.class, () -> Select.<String>create().setSelectedIndex(-2), "Select.setSelectedIndex(-2)",
				"or -1 to select none");
		fails(IndexOutOfBoundsException.class, () -> Select.<String>create().items("a", "b").removeAt(9),
				"Select.removeAt(9)", "there are 2 items");
	}

	@Test
	void aRadioGroupRefusesAnIndexAndANullRadio() {
		fails(IllegalArgumentException.class, () -> RadioGroup.<String>vertical().setSelectedIndex(-2),
				"RadioGroup.setSelectedIndex(-2)", "or -1 to uncheck them all");
		fails(IllegalArgumentException.class, () -> RadioGroup.<String>vertical().add((String) null),
				"RadioGroup.add(null", "a radio has a value");
	}

	@Test
	void aTreeViewRefusesAForeignNodeAndAMissingTree() {
		final TreeView<String> tree = new TreeView<>();
		tree.setRootNode(new TreeNode<>("root", "root"));
		final TreeNode<String> stranger = new TreeNode<>("stranger", "stranger");
		fails(IllegalArgumentException.class, () -> tree.setSelectedNode(stranger), "\"stranger\"",
				"the node is not in the tree shown", "addChild");
		fails(IllegalStateException.class, () -> new TreeView<String>().expandAll(), "TreeView.expandAll()",
				"call setRootNode(root) first");
		fails(IllegalStateException.class, () -> new TreeView<String>().collapseAll(), "TreeView.collapseAll()",
				"call setRootNode(root) first");
	}

	@Test
	void aLabelRefusesANullTextAndANegativeSize() {
		fails(IllegalArgumentException.class, () -> new Label("x").setText(null), "Label.setText(null)",
				"give a text");
		fails(IllegalArgumentException.class, () -> new Label("x").setFontSize(-1), "Label.setFontSize(-1.0)",
				"give a size above 0");
	}

	@Test
	void aColorOrATintThatIsNullIsRefused() {
		fails(IllegalArgumentException.class, () -> ColorPicker.create().setValue(null), "ColorPicker.setValue(null)",
				"Color.NONE for none");
		fails(IllegalArgumentException.class, () -> Icon.create("add").setSecondaryTint(null),
				"Icon.setSecondaryTint(null)", "Color.NONE for none");
		// Color.NONE is the way to say none
		Icon.create("add").setSecondaryTint(Color.NONE);
		ColorPicker.create().setValue(Color.NONE);
	}

	@Test
	void aShortcutNeedsRealKeysAndAnAction() {
		final Widget widget = new Button();
		fails(IllegalArgumentException.class, () -> widget.shortcut("ctrl+", () -> {}), "Button.shortcut(\"ctrl+\")",
				"not a shortcut", "ctrl+s");
		fails(IllegalArgumentException.class, () -> widget.shortcut("ctrl+s", null), "Button.shortcut(\"ctrl+s\")",
				"the action is null");
		fails(IllegalArgumentException.class, () -> widget.shortcut(null, () -> {}), "not a shortcut");
	}

	@Test
	void aMenuShortcutThatNamesNoKeyIsRefusedAndSaysTheKeysThereAre() {
		fails(IllegalArgumentException.class, () -> MenuItem.create("Save").shortcut("ctrl+ss"),
				"MenuItem.shortcut(\"ctrl+ss\")", "not a shortcut", "ctrl, shift, alt, meta", "F1 to F12", "pagedown",
				"escape");
		fails(IllegalArgumentException.class, () -> Menu.create().shortcutItem("Save", "ctrl+ss", () -> {}),
				"\"ctrl+ss\"", "not a shortcut");
		fails(IllegalArgumentException.class, () -> Menu.create().item("Save", "save", "ctrl+", () -> {}),
				"\"ctrl+\"", "not a shortcut");
		fails(IllegalArgumentException.class, () -> Menu.create().item(MenuItem.create("Save").shortcut("")),
				"not a shortcut");
		// none is fine: no shortcut
		Menu.create().item("Save", "save", null, () -> {});
		MenuItem.create("Save").shortcut(null);
	}
}
