/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.ButtonGroupMode;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The button group: plain actions, one choice among several, several choices; keys; events for the user only. */
class ButtonGroupTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final ButtonGroup group) {
		return HeadlessUi.show(() -> Window.create("Group").size(500, 200)
				.content(Column.of(group, Button.create("Other"))));
	}

	@Test
	void plainActionsRunTheirOwnClickAndTheGroupReportsTheIndex() {
		final List<String> clicks = new ArrayList<>();
		final List<Integer> events = new ArrayList<>();
		final ButtonGroup group = ButtonGroup.of(Button.create("Cut", () -> clicks.add("cut")),
				Button.create("Copy", () -> clicks.add("copy")), Button.create("Paste", () -> clicks.add("paste")))
				.onChange(events::add);
		final HeadlessUi ui = show(group);
		assertEquals(ButtonGroupMode.ACTION, group.getMode());
		ui.click(group.getButton(1));
		ui.click(group.getButton(2));
		assertEquals(List.of("copy", "paste"), clicks);
		assertEquals(List.of(1, 2), events);
		assertFalse(group.getButton(1).isChecked(), "an action keeps no state");
		ui.checkLayout();
	}

	@Test
	void singleChoiceKeepsOneButtonCheckedAndEmitsForTheUserOnly() {
		final List<Integer> events = new ArrayList<>();
		final ButtonGroup group = ButtonGroup.single("Day", "Week", "Month").onChange(events::add);
		final HeadlessUi ui = show(group);
		assertEquals(-1, group.getSelectedIndex());
		ui.click(group.getButton(1));
		assertEquals(1, group.getSelectedIndex());
		ui.click(group.getButton(2));
		assertEquals(2, group.getSelectedIndex());
		assertFalse(group.getButton(1).isChecked());
		assertTrue(group.getButton(2).isChecked());
		ui.click(group.getButton(2));
		assertEquals(2, group.getSelectedIndex(), "a second click on the choice keeps it");
		assertEquals(List.of(1, 2), events);
		group.setSelectedIndex(0);
		group.select(0);
		assertEquals(0, group.getSelectedIndex());
		assertEquals(List.of(1, 2), events, "the code never emits");
		ui.checkLayout();
	}

	@Test
	void multipleChoiceTogglesEachButton() {
		final List<Integer> events = new ArrayList<>();
		final ButtonGroup group = ButtonGroup.multiple("Bold", "Italic", "Underline").onChange(events::add);
		final HeadlessUi ui = show(group);
		ui.click(group.getButton(0));
		ui.click(group.getButton(2));
		assertEquals(List.of(0, 2), group.getSelectedIndices());
		ui.click(group.getButton(0));
		assertEquals(List.of(2), group.getSelectedIndices());
		assertEquals(List.of(0, 2, 0), events);
		group.setSelected(1, true);
		assertEquals(List.of(1, 2), group.getSelectedIndices());
		assertEquals(3, events.size(), "the code never emits");
	}

	@Test
	void singleChoiceIsOneTabStopWithArrows() {
		final List<Integer> events = new ArrayList<>();
		final ButtonGroup group = ButtonGroup.single("A", "B", "C").onChange(events::add);
		final Button before = Button.create("Before");
		final Button after = Button.create("After");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(500, 200)
				.content(Column.of(before, group, after)));
		group.setSelectedIndex(1);
		before.requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(group.getButton(1), ui.getFocusedWidget(), "the checked button is the one tab stop");
		ui.press("tab");
		assertSame(after, ui.getFocusedWidget(), "the other buttons are passed over");
		ui.press("shift+tab");
		assertSame(group.getButton(1), ui.getFocusedWidget());
		ui.press("right");
		assertSame(group.getButton(2), ui.getFocusedWidget());
		assertEquals(2, group.getSelectedIndex(), "an arrow selects, as a radio group does");
		ui.press("left");
		ui.press("left");
		assertEquals(0, group.getSelectedIndex());
		assertEquals(List.of(2, 1, 0), events);
	}

	@Test
	void separateButtonsOutsideSingleChoiceKeepTheirTabStops() {
		final ButtonGroup group = ButtonGroup.multiple("A", "B", "C");
		final Button before = Button.create("Before");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(500, 200)
				.content(Column.of(before, group)));
		before.requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(group.getButton(0), ui.getFocusedWidget());
		ui.press("tab");
		assertSame(group.getButton(1), ui.getFocusedWidget());
		ui.press("space");
		assertEquals(List.of(1), group.getSelectedIndices());
	}

	@Test
	void theButtonsAreJoinedWithSquareInnerCorners() {
		final ButtonGroup group = ButtonGroup.single("A", "B", "C");
		final HeadlessUi ui = show(group);
		final Button first = group.getButton(0);
		final Button last = group.getButton(2);
		assertTrue(first.getOrigin().x() < last.getOrigin().x());
		final float gap = group.getButton(1).getOrigin().x() - (first.getOrigin().x() + first.getSize().x());
		assertTrue(gap <= 1.0f, "no gap between the buttons: " + gap);
		ui.checkLayout();
	}

	@Test
	void theTextsCanBeTranslated() {
		final ButtonGroup group = ButtonGroup.single("_T{ewol.common.cancel}", "Plain");
		final HeadlessUi ui = show(group);
		assertNotNull(ui.find(Label.class, label -> "Cancel".equals(label.getDisplayedText())));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertNotNull(ui.find(Label.class, label -> "Annuler".equals(label.getDisplayedText())));
	}

	@Test
	void anIndexBelowMinusOneIsRefused() {
		final ButtonGroup single = ButtonGroup.single("A", "B");
		final ButtonGroup multiple = ButtonGroup.multiple("A", "B");
		assertThrows(IllegalArgumentException.class, () -> single.setSelectedIndex(-2));
		assertThrows(IllegalArgumentException.class, () -> multiple.setSelectedIndex(-5));
		assertThrows(IllegalArgumentException.class, () -> multiple.setSelected(-1, true));
		single.setSelectedIndex(-1);
		assertEquals(-1, single.getSelectedIndex(), "-1 still means none");
	}
}
