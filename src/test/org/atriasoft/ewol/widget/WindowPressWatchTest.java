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
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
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
	void aWheelStepIsNotAPress() {
		final List<Vector2f> heard = new ArrayList<>();
		final Label owner = Label.create("Owner");
		final Label other = Label.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Presses").size(400, 300).content(Column.of(owner, other)));
		ui.getWindow().watchPresses(owner, heard::add);
		final Vector2f point = new Vector2f(other.getOrigin().x() + 2, other.getOrigin().y() + 2);
		for (final int input : new int[] {4, 5}) {
			Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, input, point, KeyStatus.down);
			Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, input, point, KeyStatus.up);
		}
		assertEquals(0, heard.size(), "a step of the wheel (inputs 4 and 5) is no press of a button");
		ui.click(other);
		assertEquals(1, heard.size(), "a click is");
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
	void aWatchAndAGrabGoAtOnceWhenTheirWidgetLeavesTheWindow() {
		final Label watcher = Label.create("Watcher");
		final Label grabber = Label.create("Grabber");
		final Label other = Label.create("Other");
		final Column content = Column.of(watcher, grabber, other);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Leaves").size(400, 300).content(content));
		ui.getWindow().watchPresses(watcher, (final Vector2f pos) -> { });
		ui.getWindow().grabEscape(grabber, () -> { });
		assertEquals(1, ui.getWindow().pressWatchCount());
		assertEquals(1, ui.getWindow().escapeGrabCount());
		content.remove(watcher);
		content.remove(grabber);
		ui.frame();
		assertEquals(0, ui.getWindow().pressWatchCount(), "no press was needed to drop the watch of a removed widget");
		assertEquals(0, ui.getWindow().escapeGrabCount(), "nor the grab of a widget removed mid-gesture");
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

	@Test
	void aHeldEscapeTakenByAGrabIsTakenUntilItsRelease() {
		final List<String> heard = new ArrayList<>();
		final Label owner = Label.create("Owner");
		final Button button = Button.create("Go");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Escape").size(400, 300).content(Column.of(owner, button)));
		ui.getWindow().shortcut("escape", () -> heard.add("window"));
		button.requestFocus(FocusCause.POINTER);
		ui.frame();
		// the grab ends the gesture on the press, as the scrub of a property row does
		final Subscription[] grab = new Subscription[1];
		grab[0] = ui.getWindow().grabEscape(owner, () -> {
			heard.add("grab");
			grab[0].unsubscribe();
		});
		final Character escape = Character.valueOf((char) 0x1B);
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, escape, KeyStatus.down);
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, escape, KeyStatus.downRepeat);
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, escape, KeyStatus.downRepeat);
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, escape, KeyStatus.up);
		assertEquals(List.of("grab"), heard, "the repeats of the key the grab took do not reach the shortcuts");
		heard.clear();
		ui.press("escape");
		assertEquals(List.of("window"), heard, "a new press is free again");
	}
}
