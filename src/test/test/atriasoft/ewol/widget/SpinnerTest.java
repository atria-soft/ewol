/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The spinner: it turns only while shown and animated; with the animations off it is a still sign. */
class SpinnerTest {
	private static final long MILLI = 1_000_000L;
	private static final String HUGE = "test-spinner-huge";
	private static final String EMPTY = "test-spinner-empty";

	private final AtomicLong clock = new AtomicLong(0);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private HeadlessUi showAnimated(final Spinner spinner) {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Spinner").size(300, 200)
				.content(Column.of(spinner, Button.create("Other"))));
		// a test of an animation turns them on after show: the spinner starts its timer by itself
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(this.clock::get);
		ui.frame();
		ui.frame();
		return ui;
	}

	private void advance(final HeadlessUi ui, final long millis) {
		this.clock.addAndGet(millis * MILLI);
		ui.frame();
		ui.frame();
	}

	@Test
	void theArcTurnsWhileTheSpinnerIsShown() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = showAnimated(spinner);
		ui.frame();
		assertTrue(spinner.isTurning());
		final float first = spinner.getAngle();
		advance(ui, 100);
		assertNotEquals(first, spinner.getAngle(), "the arc moved with the clock");
		advance(ui, 900);
		final float afterTurn = spinner.getAngle();
		advance(ui, 900);
		assertEquals(afterTurn, spinner.getAngle(), 0.01f, "a whole period brings the arc back");
	}

	@Test
	void aHiddenSpinnerDoesNotTurn() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = showAnimated(spinner);
		advance(ui, 100);
		spinner.setVisible(false);
		ui.frame();
		final float frozen = spinner.getAngle();
		advance(ui, 300);
		advance(ui, 300);
		assertEquals(frozen, spinner.getAngle(), "no frame of the timer ran while it was hidden");
		spinner.setVisible(true);
		advance(ui, 50);
		assertNotEquals(frozen, spinner.getAngle(), "it turns again once shown");
	}

	@Test
	void aDisposedSpinnerHasNoTimerLeft() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = showAnimated(spinner);
		advance(ui, 100);
		assertTrue(spinner.isTurning());
		final float frozen = spinner.getAngle();
		spinner.dispose();
		advance(ui, 300);
		assertEquals(frozen, spinner.getAngle());
	}

	@Test
	void withTheAnimationsOffThereIsNoTimerAndAStillArc() {
		final Spinner spinner = Spinner.create("Loading");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Spinner").size(300, 200).content(spinner));
		ui.frame();
		assertFalse(spinner.isTurning(), "no timer without animations");
		final float still = spinner.getAngle();
		this.clock.addAndGet(500 * MILLI);
		ui.frame();
		assertEquals(still, spinner.getAngle(), "a still arc: the ring stays readable as a busy sign");
		assertEquals(90.0f - 100.0f, still, 0.01f);
	}

	@Test
	void theTimerStopsWhenTheAnimationsAreTurnedOff() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = showAnimated(spinner);
		advance(ui, 100);
		assertTrue(spinner.isTurning());
		ThemeManager.setAnimations(false);
		ui.frame();
		assertFalse(spinner.isTurning());
		final float still = spinner.getAngle();
		advance(ui, 200);
		assertEquals(still, spinner.getAngle());
	}

	@Test
	void aSpinnerShownWithoutAnimationsTurnsWhenTheyComeBackOn() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Spinner").size(300, 200).content(spinner));
		ui.frame();
		assertFalse(spinner.isTurning());
		ThemeManager.setAnimationClock(this.clock::get);
		ThemeManager.setAnimations(true);
		ui.frame();
		ui.frame();
		assertTrue(spinner.isTurning(), "no relayout asked by the application: the switch is enough");
		final float first = spinner.getAngle();
		advance(ui, 100);
		assertNotEquals(first, spinner.getAngle());
	}

	@Test
	void isTurningIsFalseAfterDispose() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = showAnimated(spinner);
		assertTrue(spinner.isTurning());
		spinner.dispose();
		assertFalse(spinner.isTurning());
		ui.frame();
	}

	@Test
	void aTimerThatThrewIsStartedAgain() {
		final Spinner spinner = Spinner.create();
		final HeadlessUi ui = showAnimated(spinner);
		assertTrue(spinner.isTurning());
		ThemeManager.setAnimationClock(() -> {
			throw new IllegalStateException("a broken clock");
		});
		try {
			ui.frame();
		} catch (final Throwable ex) {
			// the loop may let the error of the action out: the spinner forgot its dead timer all the same
		}
		// the loop stopped the timer of the action that threw: the spinner asked a layout and started a new one
		ThemeManager.setAnimationClock(this.clock::get);
		ui.frame();
		ui.frame();
		assertTrue(spinner.isTurning(), "a timer runs again");
		final float first = spinner.getAngle();
		advance(ui, 100);
		assertNotEquals(first, spinner.getAngle());
	}

	@Test
	void theStillArcUsesTheClampedArcLength() {
		ThemeManager.defineStyle(HUGE, StyleDefinition.create().extend("Spinner").set("arc-length", 500));
		ThemeManager.defineStyle(EMPTY, StyleDefinition.create().extend("Spinner").set("arc-length", 0));
		try {
			final Spinner huge = Spinner.create().style(HUGE);
			final Spinner empty = Spinner.create().style(EMPTY);
			final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Spinner").size(300, 200)
					.content(Column.of(huge, empty)));
			ui.frame();
			assertEquals(90.0f - 359.0f, huge.getAngle(), 0.01f, "an arc of 500 degrees is kept to 359");
			assertEquals(90.0f - 1.0f, empty.getAngle(), 0.01f, "an arc of 0 degrees is kept to 1");
		} finally {
			ThemeManager.removeStyle(HUGE);
			ThemeManager.removeStyle(EMPTY);
		}
	}

	@Test
	void theTextIsPlainOrTranslated() {
		final Spinner plain = Spinner.create("Working");
		assertEquals("Working", plain.getText());
		final Spinner translated = Spinner.create("_T{ewol.common.cancel}");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Spinner").size(300, 200).content(translated));
		final Label label = ui.find(Label.class);
		assertNotNull(label);
		assertEquals("Cancel", label.getDisplayedText());
		translated.setText("");
		ui.frame();
		assertFalse(label.isVisible(), "an empty text leaves the ring alone");
		assertEquals("", translated.text("x").text("").getText());
	}

	@Test
	void theSpinnerNeverTakesTheFocus() {
		final Spinner spinner = Spinner.create("Wait");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Spinner").size(300, 200)
				.content(Column.of(spinner, Button.create("Other"))));
		assertFalse(spinner.isFocusable());
		assertFalse(spinner.isTabStop());
		ui.press("tab");
		final Widget first = ui.getFocusedWidget();
		assertFalse(first instanceof Spinner || first instanceof Label, "Tab does not stop on the spinner");
		ui.press("tab");
		final Widget focused = ui.getFocusedWidget();
		assertFalse(focused instanceof Spinner || focused instanceof Label, "no part of the spinner is focused");
		ui.checkLayout();
	}
}
