/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.StepState;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The stepper: the states of the steps, STEP_SELECT for the user only, the linear mode, the keys, both directions. */
class StepperTest {
	/** The medieval pack of the Showcase, from the root of ewol (where the tests run). */
	private static final Path MEDIEVAL = Path.of("samples/src/resources/test-ewol/data/theme/medieval");

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ETranslate.setLanguage(null);
		HeadlessUi.reset();
	}

	private static Stepper four(final List<Integer> events) {
		return Stepper.create()
				.step("Account", "Your name")
				.step("Address")
				.step("Payment")
				.step("Done")
				.onStepSelect(events::add);
	}

	private static HeadlessUi show(final Stepper stepper) {
		return HeadlessUi.show(() -> Window.create("Stepper").size(700, 400).content(stepper));
	}

	@Test
	void theStatesFollowTheCurrentStep() {
		final Stepper stepper = four(new ArrayList<>());
		final HeadlessUi ui = show(stepper);
		assertEquals(StepState.CURRENT, stepper.getStepState(0));
		assertEquals(StepState.UPCOMING, stepper.getStepState(1));
		stepper.setCurrent(2);
		ui.frame();
		assertEquals(StepState.DONE, stepper.getStepState(0));
		assertEquals(StepState.DONE, stepper.getStepState(1));
		assertEquals(StepState.CURRENT, stepper.getStepState(2));
		assertEquals(StepState.UPCOMING, stepper.getStepState(3));
		assertTrue(ui.button("Payment").isChecked());
		stepper.setStepState(1, StepState.ERROR);
		stepper.setStepState(3, StepState.DISABLED);
		ui.frame();
		assertEquals(StepState.ERROR, stepper.getStepState(1));
		assertTrue(ui.button("Done").isDisabled());
		stepper.setStepState(1, null);
		assertEquals(StepState.DONE, stepper.getStepState(1));
		ui.frame();
		ui.checkLayout();
	}

	private static List<Box> circles(final HeadlessUi ui) {
		return ui.findAll(Box.class, box -> box.getStyleName().startsWith(Stepper.CIRCLE_STYLE));
	}

	@Test
	void aThemeSwitchResizesTheCirclesAndKeepsThemRound() {
		final Stepper stepper = four(new ArrayList<>());
		final HeadlessUi ui = show(stepper);
		assertEquals(4, circles(ui).size());
		for (final Box circle : circles(ui)) {
			assertEquals(28.0f, circle.getSize().x(), "the default size");
			assertEquals(14.0f, circle.getCornerRadius().topLeft(), "a disc");
		}
		ThemeManager.set(Theme.parse("{ \"extends\": \"light\", \"styles\": { \"Stepper\": { \"circle-size\": 40 } } }"));
		ui.frame();
		assertEquals(4, circles(ui).size());
		for (final Box circle : circles(ui)) {
			assertEquals(40.0f, circle.getSize().x(), "the size of the new theme");
			assertEquals(20.0f, circle.getCornerRadius().topLeft(), "still a disc");
		}
		ui.checkLayout();
	}

	@Test
	void theSettersNeverEmit() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events);
		final HeadlessUi ui = show(stepper);
		stepper.next();
		stepper.next();
		stepper.previous();
		ui.frame();
		assertEquals(1, stepper.getCurrent());
		stepper.setCurrent(3);
		stepper.next();
		assertEquals(3, stepper.getCurrent(), "no step after the last");
		stepper.setCurrent(0);
		stepper.previous();
		assertEquals(0, stepper.getCurrent());
		assertEquals(List.of(), events);
		assertThrows(IndexOutOfBoundsException.class, () -> stepper.setCurrent(4));
	}

	@Test
	void aClickOnADoneStepGoesBackAndEmits() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events);
		stepper.setCurrent(2);
		final HeadlessUi ui = show(stepper);
		ui.click(ui.button("Account"));
		assertEquals(0, stepper.getCurrent());
		assertEquals(List.of(0), events);
		ui.click(ui.button("Account"));
		assertEquals(List.of(0), events, "the current step: no event");
	}

	@Test
	void anyStepCanBeChosenWhenNotLinear() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events);
		final HeadlessUi ui = show(stepper);
		ui.click(ui.button("Payment"));
		assertEquals(2, stepper.getCurrent());
		assertEquals(List.of(2), events);
	}

	@Test
	void theLinearModeOnlyAllowsTheNextStepOrBack() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events).linear(true);
		final HeadlessUi ui = show(stepper);
		ui.click(ui.button("Payment"));
		assertEquals(0, stepper.getCurrent(), "two steps ahead: refused");
		assertEquals(List.of(), events);
		ui.click(ui.button("Address"));
		assertEquals(1, stepper.getCurrent());
		ui.click(ui.button("Done"));
		assertEquals(1, stepper.getCurrent());
		ui.click(ui.button("Payment"));
		assertEquals(2, stepper.getCurrent());
		ui.click(ui.button("Account"));
		assertEquals(0, stepper.getCurrent(), "back is always allowed");
		assertEquals(List.of(1, 2, 0), events);
		// the code is not bound by it
		stepper.setCurrent(3);
		assertEquals(3, stepper.getCurrent());
	}

	@Test
	void aDisabledStepCannotBeChosen() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events);
		stepper.setStepState(1, StepState.DISABLED);
		final HeadlessUi ui = show(stepper);
		assertTrue(ui.button("Address").isDisabled(), "the user cannot click it");
		assertEquals(0, stepper.getCurrent());
		assertEquals(List.of(), events);
		// the keys pass over it
		ui.button("Account").requestFocus();
		ui.frame();
		ui.press("right");
		assertSame(ui.button("Payment"), ui.getFocusedWidget());
	}

	@Test
	void theKeysMoveTheFocusAlongTheSteps() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events);
		final HeadlessUi ui = show(stepper);
		ui.button("Account").requestFocus();
		ui.frame();
		ui.press("right");
		assertSame(ui.button("Address"), ui.getFocusedWidget());
		assertEquals(0, stepper.getCurrent(), "the focus alone chooses nothing");
		ui.press("end");
		assertSame(ui.button("Done"), ui.getFocusedWidget());
		ui.press("right");
		assertSame(ui.button("Done"), ui.getFocusedWidget());
		ui.press("home");
		assertSame(ui.button("Account"), ui.getFocusedWidget());
		ui.press("right");
		ui.press("enter");
		assertEquals(1, stepper.getCurrent());
		assertEquals(List.of(1), events);
		ui.press("right");
		ui.press("space");
		assertEquals(2, stepper.getCurrent());
		assertEquals(List.of(1, 2), events);
		assertSame(ui.button("Payment"), ui.getFocusedWidget(), "the focus stays on the step");
	}

	@Test
	void theVerticalFormUsesUpAndDown() {
		final List<Integer> events = new ArrayList<>();
		final Stepper stepper = four(events).vertical(true);
		final HeadlessUi ui = show(stepper);
		assertTrue(stepper.isVertical());
		ui.button("Account").requestFocus();
		ui.frame();
		ui.press("down");
		assertSame(ui.button("Address"), ui.getFocusedWidget());
		ui.press("right");
		assertSame(ui.button("Address"), ui.getFocusedWidget(), "Right means nothing here");
		ui.press("up");
		assertSame(ui.button("Account"), ui.getFocusedWidget());
		ui.checkLayout();
		// a step sits above the next one
		assertTrue(ui.button("Account").getOrigin().y() > ui.button("Address").getOrigin().y());
	}

	@Test
	void aStepWithAnIconAndADescriptionShowsThem() {
		final Stepper stepper = Stepper.create().step("Cart", "Three items", "check").step("Pay");
		final HeadlessUi ui = show(stepper);
		assertEquals(1, ui.findAll(Label.class, label -> "Three items".equals(label.getText())).size());
		assertFalse(ui.findAll(Label.class, label -> "1".equals(label.getText())).size() > 0, "the icon replaces the number");
		assertEquals(1, ui.findAll(Label.class, label -> "2".equals(label.getText())).size());
	}

	private static void assertLineReads(final String theme) {
		final Color line = ThemeManager.style("Stepper.line").color("background", StyleState.NORMAL, null);
		assertEquals(ThemeManager.color("borderStrong", null), line, theme + ": the line is borderStrong, as the line of a Timeline");
		final float ratio = Contrast.ratio(line, ThemeManager.color("surface", null));
		assertTrue(ratio >= 2.9f, theme + ": the line is at least 3:1 on the surface: " + ratio);
		assertEquals(line, ThemeManager.style("Timeline.line").color("background", StyleState.NORMAL, null), theme);
	}

	@Test
	void theLineBetweenTwoStepsReadsOnTheSurfaceInEachTheme() {
		try {
			assertLineReads("light");
			ThemeManager.set("dark");
			assertLineReads("dark");
			ThemeManager.load(MEDIEVAL);
			assertLineReads("medieval");
		} finally {
			ThemeManager.reset();
		}
	}
}
