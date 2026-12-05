/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The focus ring is for the keyboard (and the code): a click on a button, a box, a radio, a select or a slider gives
 * it the focus without the ring; a text field keeps its focus frame whatever gave it the focus, and so does a list
 * (its selection is drawn stronger).
 */
class FocusRingTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static boolean ring(final Widget widget) {
		return (widget.getStyleState() & StyleState.FOCUSED) != 0;
	}

	private static <W extends Widget> W inside(final Widget root, final Class<W> type) {
		if (type.isInstance(root)) {
			return type.cast(root);
		}
		for (final Widget child : TestAccess.treeChildren(root)) {
			final W found = inside(child, type);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	void aClickGivesAButtonTheFocusWithoutTheRing() {
		final Button save = Button.create("Save", () -> {});
		final Button other = Button.create("Other", () -> {});
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(400, 300)
				.content(Column.of(save, other)));
		ui.click(save);
		assertTrue(save.isFocused());
		assertTrue(!ring(save), "no ring after a click");
		ui.press("tab");
		assertTrue(other.isFocused());
		assertTrue(ring(other), "the ring after Tab");
		ui.press("shift+tab");
		assertTrue(save.isFocused());
		assertTrue(ring(save), "the ring after Shift+Tab, though a click gave it the focus before");
		ui.click(other);
		assertTrue(!ring(other));
		other.requestFocus(FocusCause.KEYBOARD);
		assertTrue(ring(other), "a focus asked for on behalf of the keyboard");
		save.requestFocus();
		assertTrue(ring(save), "a focus given by the code");
	}

	@Test
	void aFocusAskedByTheApplicationInAClickListenerShowsTheRing() {
		final Button target = Button.create("Target", () -> {});
		final Button other = Button.create("Other", () -> {});
		final Button open = Button.create("Focus the target");
		open.onClick(target::requestFocus);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(400, 300)
				.content(Column.of(open, target, other)));
		ui.click(open);
		assertTrue(target.isFocused(), "the listener gave the focus to the target");
		assertTrue(ring(target), "a focus asked for by the code shows the ring, though the call is made while a click is handled");
		assertTrue(!open.isFocused());
		// the clicked widget itself keeps the pointer's focus: no ring
		ui.click(other);
		assertTrue(other.isFocused());
		assertTrue(!ring(other), "the widget clicked takes the focus for the pointer");
		// the application asks for the pointer's focus: no ring either
		other.onClick(() -> target.requestFocus(FocusCause.POINTER));
		ui.click(other);
		assertTrue(target.isFocused() && !ring(target), "FocusCause.POINTER asked for in a click listener");
	}

	@Test
	void aTextFieldAndAListKeepTheirFocusFrameWhateverGaveTheFocus() {
		final TextField field = TextField.create();
		final ListView<String> list = ListView.create("Alice", "Bob");
		final NumberField number = NumberField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(400, 300)
				.content(Column.of(field, list, number)));
		ui.click(field);
		assertTrue(ring(field), "the frame of a text field after a click");
		ui.click(list);
		assertTrue(ring(list), "the selection of a list is drawn focused after a click");
		assertTrue(!ring(field));
		number.requestFocus();
		assertTrue(ring(inside(number, TextField.class)), "the entry of a number input");
	}

	@Test
	void theBoxTheRadioTheSelectAndTheSliderShowNoRingAfterAClick() {
		final CheckBox check = CheckBox.create("Admin");
		final RadioGroup<String> radios = RadioGroup.<String>vertical().add("a", "A").add("b", "B");
		final Select<String> select = Select.create("One", "Two");
		final Slider slider = Slider.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(400, 400)
				.content(Column.of(check, radios, select, slider)));
		final CheckMark mark = inside(check, CheckMark.class);
		ui.click(mark);
		assertTrue(mark.isFocused() && !ring(mark), "the box after a click");
		final RadioMark radio = inside(radios.getRadioButtons().get(1), RadioMark.class);
		ui.click(radio);
		assertTrue(radio.isFocused() && !ring(radio), "the radio after a click");
		ui.click(select);
		ui.press("escape");
		assertTrue(select.isFocused());
		assertTrue(!ring(select), "the select after a click, its list closed: it gets the focus back as it had it");
		ui.click(slider);
		assertTrue(slider.isFocused() && !ring(slider), "the slider after a click");
		ui.press("tab");
		ui.press("shift+tab");
		assertTrue(ring(slider), "the slider after Tab");
	}

	@Test
	void theButtonThatOpenedAMenuByAClickGetsItsFocusBackWithoutTheRing() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Menu").size(400, 300)
				.content(Column.of(MenuBar.create().menu("File", () -> Menu.create().item("Open", () -> {})))));
		final Button file = ui.button("File");
		ui.click(file);
		ui.press("escape");
		assertTrue(file.isFocused());
		assertEquals(0, file.getStyleState() & StyleState.FOCUSED, "after a click, a menu and Escape: no ring");
		ui.click(file);
		ui.selectMenuItem("Open");
		assertTrue(!ring(file), "after a click and an item chosen: no ring");
		// opened from the keyboard: the ring of the keyboard
		file.requestFocus(FocusCause.KEYBOARD);
		assertTrue(ring(file));
		ui.press("enter");
		ui.press("escape");
		assertTrue(ring(file), "a menu opened by the keyboard gives the focus back with the ring");
	}
}
