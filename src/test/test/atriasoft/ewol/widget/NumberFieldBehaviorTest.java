package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TestEvents;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.FocusCause;

/**
 * The behavior of the number input: decimals, commit-time clamping, saturation, keys, wheel, press-and-hold.
 */
class NumberFieldBehaviorTest {

	// the parts of the input and the hold timing, through TestAccess (a NumberField is final)
	private static TextField entry(final NumberField field) {
		return TestAccess.numberEntry(field);
	}

	private static Button down(final NumberField field) {
		return TestAccess.numberStepDown(field);
	}

	private static Button up(final NumberField field) {
		return TestAccess.numberStepUp(field);
	}

	/** The text of the entry changed, as its input handling reports it when the user types (whole texts at once). */
	private static void type(final NumberField field, final String text) {
		entry(field).setText(text);
		TestEvents.emit(entry(field), TextField.CHANGE, text);
	}

	/** The user presses Enter in the entry. */
	private static void enter(final NumberField field) {
		UserInput.type(entry(field), '\r');
	}

	private static void hold(final NumberField field, final int direction) {
		TestAccess.startHold(field, direction);
	}

	private static void tick(final NumberField field, final float seconds) {
		TestAccess.holdTick(field, seconds);
	}

	private static void release(final NumberField field) {
		TestAccess.stopHold(field);
	}

	private static boolean holding(final NumberField field) {
		return TestAccess.isHolding(field);
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static boolean key(final NumberField input, final KeyKeyboard type) {
		return WidgetInternals.systemEventEntry(input, new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
	}

	private static boolean wheel(final NumberField input, final int id, final KeyStatus status) {
		return WidgetInternals.systemEventInput(input, new InputSystem(KeyType.mouse, status, id, new Vector2f(1, 1), input, 0, new KeySpecial()));
	}

	@Test
	void theValueIsShownWithItsDecimals() {
		final NumberField input = new NumberField();
		input.setDecimals(2);
		input.setValue(1);
		assertEquals("1.00", input.getText());
		input.setValue(-0.05);
		assertEquals("-0.05", input.getText());
		input.setDecimals(0);
		assertEquals("0", input.getText(), "rounded to the decimals");
		input.setDecimals(2);
		assertEquals("-0.05", input.getText(), "the value asked for is kept");
		input.setDecimals(0);
		input.setValue(-5);
		assertEquals("-5", input.getText());
		assertEquals("1.50", NumberField.format(150, 2));
		assertEquals("150", NumberField.format(150, 0));
	}

	@Test
	void aDecimalTextIsParsedToTheScaledValue() {
		assertEquals(150L, NumberField.parse("1.5", 2));
		assertEquals(150L, NumberField.parse(" 1,50 ", 2));
		assertEquals(-25L, NumberField.parse("-.25", 2));
		assertEquals(2L, NumberField.parse("1.5", 0));
		assertEquals(7L, NumberField.parse("+7", 0));
		assertNull(NumberField.parse("", 2));
		assertNull(NumberField.parse("-", 2));
		assertNull(NumberField.parse("1e3", 2));
		assertNull(NumberField.parse("abc", 2));
		assertNull(NumberField.parse("1.2.3", 2));
		assertNull(NumberField.parse("99999999999999999999", 0));
		assertEquals(Long.MAX_VALUE, NumberField.parse(Long.toString(Long.MAX_VALUE), 0));
	}

	@Test
	void aTypedDecimalGivesTheNumberCallersRead() {
		final NumberField input = new NumberField();
		input.range(0.25, 4).value(1).decimals(2);
		type(input, "2.5");
		assertEquals(2.5, input.getValue(), 1e-9);
		enter(input);
		assertEquals("2.50", input.getText());
	}

	@Test
	void theRangeIsEnforcedOnCommitNotOnEachKey() {
		final NumberField input = new NumberField();
		input.range(25, 400).value(100);
		final List<Double> seen = new ArrayList<>();
		input.onChange(seen::add);
		// "50" typed: first "5", out of the range, then "50"
		type(input, "5");
		assertEquals("5", input.getText(), "the text is not rewritten while typing");
		assertTrue(input.isInvalid());
		assertEquals(100, input.getValue(), "an out of range text is not applied");
		type(input, "50");
		assertFalse(input.isInvalid());
		assertEquals(50, input.getValue());
		assertEquals(List.of(50.0), seen);
		// out of the range at the end: clamped by Enter
		type(input, "5");
		assertTrue(input.isInvalid());
		enter(input);
		assertFalse(input.isInvalid());
		assertEquals(25, input.getValue());
		assertEquals("25", input.getText());
		type(input, "9999");
		assertTrue(input.isInvalid());
		input.commit();
		assertEquals(400, input.getValue());
		assertEquals("400", input.getText());
	}

	@Test
	void aTextThatIsNotANumberIsInvalidAndDroppedOnCommit() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(40);
		type(input, "4x");
		assertTrue(input.isInvalid());
		assertEquals(40, input.getValue());
		input.commit();
		assertFalse(input.isInvalid());
		assertEquals("40", input.getText());
		type(input, "");
		assertTrue(input.isInvalid());
		input.commit();
		assertEquals("40", input.getText());
	}

	@Test
	void theInvalidStateIsInTheStyleOfTheEntry() {
		final NumberField input = new NumberField();
		final Style entry = ThemeManager.style("NumberField.entry");
		final int state = StyleState.INVALID | StyleState.FOCUSED;
		assertEquals(ThemeManager.get().color("danger"), entry.color("border-color", state));
		assertEquals(ThemeManager.get().color("focus"), entry.color("border-color", StyleState.FOCUSED));
		assertEquals(0.0f, entry.number("outline-width", state, -1.0f));
		assertEquals(StyleState.NORMAL, entry(input).getStyleState());
		type(input, "abc");
		assertEquals(StyleState.INVALID, entry(input).getStyleState());
	}

	@Test
	void aStepNeverOverflowsAndSaturates() {
		final NumberField input = new NumberField();
		input.value(9.0e18).increment(1.0e18);
		assertTrue(input.step(1));
		assertEquals((double) Long.MAX_VALUE, input.getValue());
		assertFalse(input.step(1));
		input.value(-9.0e18);
		assertTrue(input.step(-1));
		assertEquals((double) Long.MIN_VALUE, input.getValue());
		input.value(0).increment(9.0e18);
		input.step(10);
		assertEquals((double) Long.MAX_VALUE, input.getValue());
		assertEquals(Long.MAX_VALUE, NumberField.saturatedAdd(Long.MAX_VALUE, 1));
		assertEquals(Long.MIN_VALUE, NumberField.saturatedAdd(Long.MIN_VALUE, -1));
	}

	@Test
	void theStepButtonsAreDisabledAtTheLimits() {
		final NumberField input = new NumberField();
		input.range(0, 10).value(5);
		assertFalse(down(input).isSelfDisabled());
		assertFalse(up(input).isSelfDisabled());
		input.step(100);
		assertEquals(10, input.getValue());
		assertTrue(up(input).isSelfDisabled());
		assertFalse(down(input).isSelfDisabled());
		input.step(-100);
		assertTrue(down(input).isSelfDisabled());
		assertFalse(up(input).isSelfDisabled());
	}

	@Test
	void aClickOnAStepButtonMovesByTheIncrement() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(50).increment(5);
		UserInput.click(up(input));
		assertEquals(55, input.getValue());
		UserInput.click(down(input));
		UserInput.click(down(input));
		assertEquals(45, input.getValue());
		assertEquals("45", input.getText());
	}

	@Test
	void aStepStartsFromTheTypedText() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(50);
		type(input, "5");
		key(input, KeyKeyboard.UP);
		assertEquals(6, input.getValue());
		assertEquals("6", input.getText());
	}

	@Test
	void theKeysStepTheValue() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(50).increment(2);
		assertTrue(key(input, KeyKeyboard.UP));
		assertEquals(52, input.getValue());
		assertTrue(key(input, KeyKeyboard.DOWN));
		assertTrue(key(input, KeyKeyboard.DOWN));
		assertEquals(48, input.getValue());
		assertTrue(key(input, KeyKeyboard.PAGE_UP));
		assertEquals(68, input.getValue());
		assertTrue(key(input, KeyKeyboard.PAGE_DOWN));
		assertTrue(key(input, KeyKeyboard.PAGE_DOWN));
		assertEquals(28, input.getValue());
		assertTrue(key(input, KeyKeyboard.START));
		assertEquals(0, input.getValue());
		assertTrue(key(input, KeyKeyboard.END));
		assertEquals(100, input.getValue());
		assertTrue(key(input, KeyKeyboard.PAGE_UP));
		assertEquals(100, input.getValue());
	}

	@Test
	void homeAndEndKeepTheTextCursorWithoutARange() {
		final NumberField input = new NumberField();
		input.value(5);
		assertFalse(key(input, KeyKeyboard.START));
		assertFalse(key(input, KeyKeyboard.END));
		assertEquals(5, input.getValue());
		input.min(0);
		assertTrue(key(input, KeyKeyboard.START));
		assertFalse(key(input, KeyKeyboard.END));
	}

	@Test
	void otherKeysAndReleasesAreNotTaken() {
		final NumberField input = new NumberField();
		assertFalse(key(input, KeyKeyboard.LEFT));
		assertFalse(WidgetInternals.systemEventEntry(input, new EntrySystem(KeyKeyboard.UP, KeyStatus.up, new KeySpecial(), null)));
		assertEquals(0, input.getValue());
	}

	@Test
	void theWheelStepsOnlyAFocusedInput() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(50);
		// not focused: a ScrollView around keeps the wheel
		assertFalse(wheel(input, 5, KeyStatus.down));
		assertEquals(50, input.getValue());
		entry(input).requestFocus();
		assertTrue(input.isEntryFocused(), "the entry takes the focus");
		assertTrue(wheel(input, 5, KeyStatus.down));
		assertTrue(wheel(input, 5, KeyStatus.up));
		assertEquals(51, input.getValue());
		assertTrue(wheel(input, 4, KeyStatus.down));
		assertTrue(wheel(input, 4, KeyStatus.up));
		assertEquals(50, input.getValue());
		entry(input).releaseFocus();
	}

	/** A notch of the wheel: a press and a release of its button (5 up, 4 down), as gale sends it. */
	private static boolean notch(final NumberField input, final int id) {
		final boolean taken = wheel(input, id, KeyStatus.down);
		return wheel(input, id, KeyStatus.up) && taken;
	}

	@Test
	void theWheelOfAFocusedInputStepsWithinTheLimitsAndTellsTheChange() {
		HeadlessUi.start();
		final NumberField input = NumberField.create().range(0, 3).value(2);
		final List<Double> changes = new ArrayList<>();
		input.onChange(changes::add);
		final Column content = Column.create();
		for (int iii = 0; iii < 40; iii++) {
			content.add(Label.create("Line " + iii));
		}
		final ScrollView scroller = ScrollView.create().content(Column.of(input, content));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Wheel").size(300, 200).content(scroller));
		// not focused: the ScrollView around scrolls, the value stays
		final Vector2f before = scroller.getScrollOffset();
		notch(input, 4);
		ui.frame();
		assertEquals(2, input.getValue());
		assertTrue(changes.isEmpty());
		assertFalse(before.equals(scroller.getScrollOffset()), "the ScrollView took the wheel");
		// focused: one step a notch, up then down, each change told, never past the limits
		entry(input).requestFocus();
		final Vector2f scrolled = scroller.getScrollOffset();
		assertTrue(notch(input, 5));
		assertEquals(3, input.getValue());
		assertTrue(notch(input, 5));
		assertEquals(3, input.getValue(), "the max holds");
		assertTrue(notch(input, 4));
		assertTrue(notch(input, 4));
		assertTrue(notch(input, 4));
		assertTrue(notch(input, 4));
		assertEquals(0, input.getValue(), "the min holds");
		assertEquals(List.of(3.0, 2.0, 1.0, 0.0), changes, "one change a step, none at a limit");
		ui.frame();
		assertEquals(scrolled, scroller.getScrollOffset(), "the ScrollView does not scroll under a focused input");
	}

	@Test
	void aHeldButtonRepeatsAfterTheDelayThenFaster() {
		final NumberField input = new NumberField();
		input.range(0, 1000).value(0);
		hold(input, 1);
		assertTrue(holding(input));
		tick(input, 0.3f);
		assertEquals(0, input.getValue(), "nothing before the delay");
		tick(input, 0.15f);
		assertEquals(1, input.getValue(), "first repeat after the delay");
		tick(input, 0.05f);
		assertEquals(1, input.getValue());
		tick(input, 0.06f);
		assertEquals(2, input.getValue(), "then one every interval");
		// the interval shrinks: a second of holding does more than 1 / start interval
		final double before = input.getValue();
		for (int iii = 0; iii < 100; iii++) {
			tick(input, 0.01f);
		}
		assertTrue(input.getValue() - before > 1.0f / 0.15f + 1);
		release(input);
		assertFalse(holding(input));
		final double stopped = input.getValue();
		tick(input, 5.0f);
		assertEquals(stopped, input.getValue());
	}

	@Test
	void aHeldButtonStopsAtTheLimit() {
		final NumberField input = new NumberField();
		input.range(0, 3).value(0);
		hold(input, 1);
		tick(input, 0.4f);
		tick(input, 5.0f);
		assertEquals(3, input.getValue());
		assertFalse(holding(input));
	}

	@Test
	void theClickThatFollowsAHoldIsNotAStep() {
		final NumberField input = new NumberField();
		input.range(0, 1000).value(0);
		UserInput.press(up(input));
		tick(input, 0.45f);
		assertEquals(1, input.getValue());
		UserInput.release(up(input));
		UserInput.click(up(input));
		assertEquals(1, input.getValue());
		// a plain click: pressed and released before the delay
		UserInput.press(up(input));
		tick(input, 0.1f);
		UserInput.release(up(input));
		assertEquals(1, input.getValue());
	}

	@Test
	void settingTheValueByCodeDoesNotEmit() {
		final NumberField input = new NumberField();
		final List<Double> seen = new ArrayList<>();
		input.onChange(seen::add);
		input.range(0, 10).value(5);
		assertTrue(seen.isEmpty());
		// a range that moves the value does not tell it either
		input.max(3);
		assertEquals(3, input.getValue());
		assertTrue(seen.isEmpty());
	}

	@Test
	void moreDecimalsThanTheMantisIsInvalidAndRoundedOnCommit() {
		final NumberField input = new NumberField();
		input.range(0, 1000).value(1);
		type(input, "2.5");
		assertTrue(input.isInvalid());
		assertEquals(1, input.getValue(), "a text that goes past the decimals is not applied");
		input.commit();
		assertFalse(input.isInvalid());
		assertEquals(3, input.getValue());
		type(input, "1,000");
		assertTrue(input.isInvalid(), "a thousands separator is not read");
		input.commit();
		assertEquals(1, input.getValue());
		input.decimals(2);
		type(input, "1.5");
		assertFalse(input.isInvalid());
		type(input, "1.505");
		assertTrue(input.isInvalid());
		input.commit();
		assertEquals(1.51, input.getValue(), 1e-9);
		assertTrue(NumberField.hasExcessDecimals("2.50", 1));
		assertFalse(NumberField.hasExcessDecimals("2", 0));
	}

	@Test
	void aStepButtonDisabledByTheLossOfTheFocusOfTheEntryDoesNotTakeTheFocus() {
		final NumberField input = new NumberField();
		input.range(16, 64).value(32);
		entry(input).requestFocus();
		assertTrue(input.isEntryFocused());
		type(input, "0");
		assertTrue(input.isInvalid());
		// the press on "-" moves the focus: the entry commits 16, which disables "-"
		down(input).requestFocus();
		assertEquals(16, input.getValue());
		assertTrue(down(input).isSelfDisabled());
		assertFalse(down(input).isFocused(), "a disabled button does not take the focus");
		// the press goes on to the hold (a disabled button gets no input: start it as the press does): nothing to
		// hold, the keyboard goes back to the entry
		hold(input, -1);
		assertFalse(holding(input));
		assertTrue(input.isEntryFocused());
		entry(input).releaseFocus();
	}

	@Test
	void aDisabledWidgetCannotTakeTheFocusByAClick() {
		final NumberField input = new NumberField();
		entry(input).requestFocus();
		up(input).setDisabled(true);
		up(input).requestFocus();
		assertFalse(up(input).isFocused());
		assertTrue(input.isEntryFocused(), "the focus stays where it was");
		entry(input).releaseFocus();
	}

	@Test
	void aHoldThatReachesTheBoundIsOver() {
		final NumberField input = new NumberField();
		input.range(0, 2).value(0);
		UserInput.press(up(input));
		tick(input, 0.4f);
		tick(input, 1.0f);
		assertEquals(2, input.getValue());
		assertFalse(holding(input));
		assertTrue(up(input).isSelfDisabled());
		assertFalse(up(input).isPressed());
	}

	@Test
	void theFocusGivenToTheInputGoesToItsEntry() {
		final NumberField input = new NumberField();
		input.requestFocus();
		assertTrue(input.isEntryFocused(), "a dialog opens with the keys on the number");
		assertEquals(entry(input), Ewol.getContext().getFocusedWidget());
		Ewol.getContext().getWidgetManager().focusClear();
		input.requestFocus(FocusCause.KEYBOARD);
		assertTrue(input.isEntryFocused());
		Ewol.getContext().getWidgetManager().focusClear();
	}

	@Test
	void aDestroyedInputStopsItsHold() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(0);
		hold(input, 1);
		assertTrue(holding(input));
		input.dispose();
		assertFalse(holding(input));
	}

	@Test
	void aNumberTypedKeyByKeyIsAppliedAndToldAsItGrows() {
		final NumberField input = new NumberField();
		input.range(0, 100).value(0);
		final List<Double> seen = new ArrayList<>();
		input.onChange(seen::add);
		entry(input).requestFocus();
		entry(input).setText("");
		UserInput.type(entry(input), '4');
		UserInput.type(entry(input), '2');
		assertEquals(42, input.getValue());
		assertEquals(List.of(4.0, 42.0), seen);
		UserInput.type(entry(input), '9');
		assertTrue(input.isInvalid(), "429 is out of the range: not applied until the user is done");
		assertEquals(List.of(4.0, 42.0), seen);
		enter(input);
		assertEquals(100, input.getValue());
		assertEquals(List.of(4.0, 42.0, 100.0), seen);
		entry(input).releaseFocus();
	}
}
