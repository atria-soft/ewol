/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The presses anywhere in a window: heard before the dispatch, nothing eaten, the listener gone with its widget. */
class WindowPressWatchTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	@Test
	void aPressIsHeardBeforeTheWidgetUnderItAndIsNotEaten() {
		final List<String> heard = new ArrayList<>();
		final Label owner = Label.create("Owner");
		final Button button = Button.create("Go").onClick(() -> heard.add("click"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Presses").size(400, 300).content(Column.of(owner, button)));
		final Subscription watch = ui.getWindow().watchPresses(owner, (final Vector2f pos) -> heard.add("press"));
		ui.click(button);
		assertEquals(List.of("press", "click"), heard, "the window hears the press first, the button still gets it");
		watch.unsubscribe();
		heard.clear();
		ui.click(button);
		assertEquals(List.of("click"), heard, "an unsubscribed listener hears nothing");
	}

	@Test
	void theListenerGoesWhenItsWidgetLeavesTheWindow() {
		final List<Vector2f> heard = new ArrayList<>();
		final Label owner = Label.create("Owner");
		final Label other = Label.create("Other");
		final Column content = Column.of(owner, other);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Presses").size(400, 300).content(content));
		ui.getWindow().watchPresses(owner, heard::add);
		ui.click(other);
		assertEquals(1, heard.size(), "a press on another widget is heard");
		content.remove(owner);
		ui.frame();
		ui.click(other);
		assertEquals(1, heard.size(), "the widget left the window: its listener is gone");
		assertEquals(0, ui.getWindow().pressWatchCount(), "the listener was removed, not only silenced");
	}

	@Test
	void aGrabOfEscapeTakesTheKeyFromTheFocusedWidgetUntilItIsRemoved() {
		final List<String> heard = new ArrayList<>();
		final Label owner = Label.create("Owner");
		final Button button = Button.create("Go");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Escape").size(400, 300).content(Column.of(owner, button)));
		ui.getWindow().shortcut("escape", () -> heard.add("window"));
		button.requestFocus(FocusCause.POINTER);
		ui.frame();
		final Subscription grab = ui.getWindow().grabEscape(owner, () -> heard.add("grab"));
		ui.press("escape");
		assertEquals(List.of("grab"), heard, "the grab runs before the shortcuts of the window");
		grab.unsubscribe();
		heard.clear();
		ui.press("escape");
		assertEquals(List.of("window"), heard, "a removed grab takes nothing");
		assertEquals(0, ui.getWindow().escapeGrabCount());
	}
}
