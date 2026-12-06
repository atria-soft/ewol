/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The status bar: sections on both sides, texts, widgets, errors. */
class StatusBarTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final StatusBar bar) {
		return HeadlessUi.show(() -> Window.create("Status").size(600, 200).content(Column.of(bar.stretch())));
	}

	@Test
	void sectionsHoldTheirTextAndSetTextChangesIt() {
		final StatusBar bar = StatusBar.create().section("sel", "0 selected").flexSection("msg", "Ready")
				.rightSection("zoom", "100%");
		final HeadlessUi ui = show(bar);
		assertEquals(3, bar.getSectionCount());
		assertEquals("Ready", bar.getText("msg"));
		bar.setText("sel", "5 selected");
		ui.frame();
		assertEquals("5 selected", bar.getText("sel"));
		ui.checkLayout();
	}

	@Test
	void aWidgetReplacesTheTextAndTheTextComesBack() {
		final StatusBar bar = StatusBar.create().section("a", "text").spinner("busy", "Working");
		show(bar);
		final Label label = Label.create("custom");
		bar.setWidget("a", label);
		assertSame(label, bar.getWidget("a"));
		// the text is kept while the widget hides it
		assertEquals("text", bar.getText("a"));
		bar.setText("a", "back");
		assertEquals("back", bar.getText("a"));
		assertNotSame(label, bar.getWidget("a"));
		// a spinner section has no text until one is set
		assertNull(bar.getText("busy"));
		bar.setText("busy", "Done");
		assertEquals("Done", bar.getText("busy"));
	}

	@Test
	void setTextTellsNothingAndFollowsTheLanguage() {
		final StatusBar bar = StatusBar.create().section("a", "_T{ewol.chip.remove}");
		final HeadlessUi ui = show(bar);
		ETranslate.setLanguage("EN");
		ui.frame();
		final Label label = (Label) bar.getWidget("a");
		assertEquals("Remove", label.getDisplayedText());
		ETranslate.setLanguage("FR");
		ui.frame();
		assertEquals("Retirer", label.getDisplayedText());
		// the text is silent: it moves nothing the application listens to, and the same label is reused
		bar.setText("a", "plain");
		ui.frame();
		assertSame(label, bar.getWidget("a"));
		assertEquals("plain", label.getDisplayedText());
	}

	@Test
	void sectionsLayOutFromLeftToRightWithTheRightOnesAtTheEnd() {
		final StatusBar bar = StatusBar.create().section("l", "left").rightSection("r", "right");
		final HeadlessUi ui = show(bar);
		ui.frame();
		assertTrue(bar.getSize().x() > 500.0f, "the bar fills the window: " + bar.getSize().x());
		// the grip is added after the first layout: it is laid out at the next frame, inside the bar, at its right end
		bar.grip(true);
		assertTrue(bar.isGrip());
		ui.frame();
		ui.checkLayout();
		final Widget right = bar.getWidget("r");
		assertTrue(right.getOrigin().x() > bar.getOrigin().x() + bar.getSize().x() * 0.5f, "the right section is at the end");
		assertTrue(right.getOrigin().x() + right.getSize().x() <= bar.getOrigin().x() + bar.getSize().x() - 10.0f,
				"the grip keeps its place after the right sections");
	}

	private static Widget gripOf(final HeadlessUi ui) {
		return ui.find(Widget.class, (final Widget widget) -> widget.getClass().getSimpleName().equals("Grip"));
	}

	@Test
	void theGripTakesItsSizeFromTheTheme() {
		final StatusBar bar = StatusBar.create().section("l", "left").grip(true);
		final HeadlessUi ui = show(bar);
		ui.frame();
		final Widget grip = gripOf(ui);
		assertEquals(14.0f, grip.getSize().x(), 0.5f);
		assertEquals(14.0f, grip.getSize().y(), 0.5f);
	}

	@Test
	void draggingTheGripResizesTheWindow() {
		final StatusBar bar = StatusBar.create().section("l", "left").grip(true);
		final HeadlessUi ui = show(bar);
		ui.frame();
		final Widget grip = gripOf(ui);
		final Vector2f before = EwolContext.getContext().getSize();
		final Vector2f from = new Vector2f(grip.getOrigin().x() + grip.getSize().x() - 3.0f, grip.getOrigin().y() + 3.0f);
		// the Y axis goes up: a pointer that goes down makes the window higher
		ui.drag(from, new Vector2f(from.x() + 40.0f, from.y() - 30.0f));
		ui.waitUntil(() -> EwolContext.getContext().getSize().x() > before.x() + 1.0f, Duration.ofSeconds(3));
		ui.frame();
		final Vector2f after = EwolContext.getContext().getSize();
		assertEquals(before.x() + 40.0f, after.x(), 2.0f);
		assertEquals(before.y() + 30.0f, after.y(), 2.0f);
	}

	@Test
	void aPressOutsideTheGripDoesNotResizeTheWindow() {
		final StatusBar bar = StatusBar.create().section("l", "left").grip(true);
		final HeadlessUi ui = show(bar);
		ui.frame();
		final Vector2f before = EwolContext.getContext().getSize();
		final Vector2f from = new Vector2f(bar.getOrigin().x() + 20.0f, bar.getOrigin().y() + 3.0f);
		ui.drag(from, new Vector2f(from.x() + 40.0f, from.y() - 30.0f));
		ui.waitFor(Duration.ofMillis(200));
		assertEquals(before, EwolContext.getContext().getSize());
	}

	@Test
	void anUnknownOrRepeatedIdIsRefused() {
		final StatusBar bar = StatusBar.create().section("a", "A");
		assertThrows(IllegalArgumentException.class, () -> bar.section("a", "B"));
		assertThrows(IllegalArgumentException.class, () -> bar.setText("zzz", "x"));
		assertThrows(IllegalArgumentException.class, () -> bar.section("", "x"));
	}
}
