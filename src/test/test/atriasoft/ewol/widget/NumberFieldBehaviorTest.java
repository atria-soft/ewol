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
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The behavior of the number input: decimals, commit-time clamping, saturation, keys, wheel, press-and-hold.
 */
class NumberFieldBehaviorTest {

	/** Gives the tests the parts of the input and the hold timing. */
	private static final class Probe extends NumberField {
		TextField entry() {
			return this.widgetEntry;
		}

		Button down() {
			return this.widgetButtonDown;
		}

		Button up() {
			return this.widgetButtonUp;
		}

		/** What the user does: types a text in the entry. */
		void type(final String text) {
			this.widgetEntry.setPropertyValue(text);
			this.widgetEntry.signalModify.emit(text);
		}

		void enter() {
			this.widgetEntry.signalEnter.emit(getText());
		}

		void hold(final int direction) {
			startHold(direction);
		}

		void tick(final float seconds) {
			holdTick(seconds);
		}

		void release() {
			stopHold();
		}

		boolean holding() {
			return isHolding();
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static boolean key(final NumberField input, final KeyKeyboard type) {
		return input.systemEventEntry(new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
	}

	private static boolean wheel(final NumberField input, final int id, final KeyStatus status) {
		return input.systemEventInput(
				new InputSystem(KeyType.mouse, status, id, new Vector2f(1, 1), input, 0, new KeySpecial()));
	}

	@Test
	void theValueIsShownWithItsDecimals() {
		final Probe input = new Probe();
		input.setPropertyMantis(2);
		input.setPropertyValue(100);
		assertEquals("1.00", input.getText());
		input.setPropertyValue(-5);
		assertEquals("-0.05", input.getText());
		input.setPropertyMantis(0);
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
	void aTypedDecimalGivesTheScaledValueCallersRead() {
		final Probe input = new Probe();
		input.range(25, 400).value(100).mantis(2);
		input.type("2.5");
		assertEquals(250, input.getPropertyValue());
		assertEquals(2.5, input.getValueAsDouble(), 1e-9);
		input.enter();
		assertEquals("2.50", input.getText());
	}

	@Test
	void theRangeIsEnforcedOnCommitNotOnEachKey() {
		final Probe input = new Probe();
		input.range(25, 400).value(100);
		final List<Long> seen = new ArrayList<>();
		input.signalValue.connect(seen::add);
		// "50" typed: first "5", out of the range, then "50"
		input.type("5");
		assertEquals("5", input.getText(), "the text is not rewritten while typing");
		assertTrue(input.isInvalid());
		assertEquals(100, input.getPropertyValue(), "an out of range text is not applied");
		input.type("50");
		assertFalse(input.isInvalid());
		assertEquals(50, input.getPropertyValue());
		assertEquals(List.of(50L), seen);
		// out of the range at the end: clamped by Enter
		input.type("5");
		assertTrue(input.isInvalid());
		input.enter();
		assertFalse(input.isInvalid());
		assertEquals(25, input.getPropertyValue());
		assertEquals("25", input.getText());
		input.type("9999");
		assertTrue(input.isInvalid());
		input.commit();
		assertEquals(400, input.getPropertyValue());
		assertEquals("400", input.getText());
	}

	@Test
	void aTextThatIsNotANumberIsInvalidAndDroppedOnCommit() {
		final Probe input = new Probe();
		input.range(0, 100).value(40);
		input.type("4x");
		assertTrue(input.isInvalid());
		assertEquals(40, input.getPropertyValue());
		input.commit();
		assertFalse(input.isInvalid());
		assertEquals("40", input.getText());
		input.type("");
		assertTrue(input.isInvalid());
		input.commit();
		assertEquals("40", input.getText());
	}

	@Test
	void theInvalidStateIsInTheStyleOfTheEntry() {
		final Probe input = new Probe();
		final Style entry = ThemeManager.style("NumberField.entry");
		final int state = StyleState.INVALID | StyleState.FOCUSED;
		assertEquals(ThemeManager.get().color("danger"), entry.color("border-color", state));
		assertEquals(ThemeManager.get().color("focus"), entry.color("border-color", StyleState.FOCUSED));
		assertEquals(0.0f, entry.number("outline-width", state, -1.0f));
		assertEquals(StyleState.NORMAL, input.entry().getStyleState());
		input.type("abc");
		assertEquals(StyleState.INVALID, input.entry().getStyleState());
	}

	@Test
	void aStepNeverOverflowsAndSaturates() {
		final Probe input = new Probe();
		input.value(Long.MAX_VALUE - 5).increment(10);
		assertTrue(input.step(1));
		assertEquals(Long.MAX_VALUE, input.getPropertyValue());
		assertFalse(input.step(1));
		input.value(Long.MIN_VALUE + 5);
		assertTrue(input.step(-1));
		assertEquals(Long.MIN_VALUE, input.getPropertyValue());
		input.value(0).increment(Long.MAX_VALUE);
		input.step(10);
		assertEquals(Long.MAX_VALUE, input.getPropertyValue());
		assertEquals(Long.MAX_VALUE, NumberField.saturatedAdd(Long.MAX_VALUE, 1));
		assertEquals(Long.MIN_VALUE, NumberField.saturatedAdd(Long.MIN_VALUE, -1));
	}

	@Test
	void theStepButtonsAreDisabledAtTheLimits() {
		final Probe input = new Probe();
		input.range(0, 10).value(5);
		assertFalse(input.down().getPropertyDisabled());
		assertFalse(input.up().getPropertyDisabled());
		input.step(100);
		assertEquals(10, input.getPropertyValue());
		assertTrue(input.up().getPropertyDisabled());
		assertFalse(input.down().getPropertyDisabled());
		input.step(-100);
		assertTrue(input.down().getPropertyDisabled());
		assertFalse(input.up().getPropertyDisabled());
	}

	@Test
	void aClickOnAStepButtonMovesByTheIncrement() {
		final Probe input = new Probe();
		input.range(0, 100).value(50).increment(5);
		input.up().signalClick.emit();
		assertEquals(55, input.getPropertyValue());
		input.down().signalClick.emit();
		input.down().signalClick.emit();
		assertEquals(45, input.getPropertyValue());
		assertEquals("45", input.getText());
	}

	@Test
	void aStepStartsFromTheTypedText() {
		final Probe input = new Probe();
		input.range(0, 100).value(50);
		input.type("5");
		key(input, KeyKeyboard.UP);
		assertEquals(6, input.getPropertyValue());
		assertEquals("6", input.getText());
	}

	@Test
	void theKeysStepTheValue() {
		final Probe input = new Probe();
		input.range(0, 100).value(50).increment(2);
		assertTrue(key(input, KeyKeyboard.UP));
		assertEquals(52, input.getPropertyValue());
		assertTrue(key(input, KeyKeyboard.DOWN));
		assertTrue(key(input, KeyKeyboard.DOWN));
		assertEquals(48, input.getPropertyValue());
		assertTrue(key(input, KeyKeyboard.PAGE_UP));
		assertEquals(68, input.getPropertyValue());
		assertTrue(key(input, KeyKeyboard.PAGE_DOWN));
		assertTrue(key(input, KeyKeyboard.PAGE_DOWN));
		assertEquals(28, input.getPropertyValue());
		assertTrue(key(input, KeyKeyboard.START));
		assertEquals(0, input.getPropertyValue());
		assertTrue(key(input, KeyKeyboard.END));
		assertEquals(100, input.getPropertyValue());
		assertTrue(key(input, KeyKeyboard.PAGE_UP));
		assertEquals(100, input.getPropertyValue());
	}

	@Test
	void homeAndEndKeepTheTextCursorWithoutARange() {
		final NumberField input = new NumberField();
		input.value(5);
		assertFalse(key(input, KeyKeyboard.START));
		assertFalse(key(input, KeyKeyboard.END));
		assertEquals(5, input.getPropertyValue());
		input.min(0);
		assertTrue(key(input, KeyKeyboard.START));
		assertFalse(key(input, KeyKeyboard.END));
	}

	@Test
	void otherKeysAndReleasesAreNotTaken() {
		final NumberField input = new NumberField();
		assertFalse(key(input, KeyKeyboard.LEFT));
		assertFalse(input.systemEventEntry(new EntrySystem(KeyKeyboard.UP, KeyStatus.up, new KeySpecial(), null)));
		assertEquals(0, input.getPropertyValue());
	}

	@Test
	void theWheelStepsOnlyAFocusedInput() {
		final Probe input = new Probe();
		input.range(0, 100).value(50);
		// not focused: a ScrollView around keeps the wheel
		assertFalse(wheel(input, 5, KeyStatus.down));
		assertEquals(50, input.getPropertyValue());
		input.entry().keepFocus();
		assertTrue(input.isEntryFocused(), "the entry takes the focus");
		assertTrue(wheel(input, 5, KeyStatus.down));
		assertTrue(wheel(input, 5, KeyStatus.up));
		assertEquals(51, input.getPropertyValue());
		assertTrue(wheel(input, 4, KeyStatus.down));
		assertTrue(wheel(input, 4, KeyStatus.up));
		assertEquals(50, input.getPropertyValue());
		input.entry().rmFocus();
	}

	@Test
	void aHeldButtonRepeatsAfterTheDelayThenFaster() {
		final Probe input = new Probe();
		input.range(0, 1000).value(0);
		input.hold(1);
		assertTrue(input.holding());
		input.tick(0.3f);
		assertEquals(0, input.getPropertyValue(), "nothing before the delay");
		input.tick(0.15f);
		assertEquals(1, input.getPropertyValue(), "first repeat after the delay");
		input.tick(0.05f);
		assertEquals(1, input.getPropertyValue());
		input.tick(0.06f);
		assertEquals(2, input.getPropertyValue(), "then one every interval");
		// the interval shrinks: a second of holding does more than 1 / start interval
		final long before = input.getPropertyValue();
		for (int iii = 0; iii < 100; iii++) {
			input.tick(0.01f);
		}
		assertTrue(input.getPropertyValue() - before > 1.0f / 0.15f + 1);
		input.release();
		assertFalse(input.holding());
		final long stopped = input.getPropertyValue();
		input.tick(5.0f);
		assertEquals(stopped, input.getPropertyValue());
	}

	@Test
	void aHeldButtonStopsAtTheLimit() {
		final Probe input = new Probe();
		input.range(0, 3).value(0);
		input.hold(1);
		input.tick(0.4f);
		input.tick(5.0f);
		assertEquals(3, input.getPropertyValue());
		assertFalse(input.holding());
	}

	@Test
	void theClickThatFollowsAHoldIsNotAStep() {
		final Probe input = new Probe();
		input.range(0, 1000).value(0);
		input.up().signalDown.emit();
		input.tick(0.45f);
		assertEquals(1, input.getPropertyValue());
		input.up().signalUp.emit();
		input.up().signalClick.emit();
		assertEquals(1, input.getPropertyValue());
		// a plain click: pressed and released before the delay
		input.up().signalDown.emit();
		input.tick(0.1f);
		input.up().signalUp.emit();
		assertEquals(1, input.getPropertyValue());
	}

	@Test
	void settingTheValueByCodeDoesNotEmit() {
		final Probe input = new Probe();
		final List<Long> seen = new ArrayList<>();
		input.signalValue.connect(seen::add);
		input.range(0, 10).value(5);
		assertTrue(seen.isEmpty());
		// a range that moves the value does
		input.max(3);
		assertEquals(List.of(3L), seen);
	}

	@Test
	void moreDecimalsThanTheMantisIsInvalidAndRoundedOnCommit() {
		final Probe input = new Probe();
		input.range(0, 1000).value(1);
		input.type("2.5");
		assertTrue(input.isInvalid());
		assertEquals(1, input.getPropertyValue(), "a text that goes past the decimals is not applied");
		input.commit();
		assertFalse(input.isInvalid());
		assertEquals(3, input.getPropertyValue());
		input.type("1,000");
		assertTrue(input.isInvalid(), "a thousands separator is not read");
		input.commit();
		assertEquals(1, input.getPropertyValue());
		input.mantis(2);
		input.type("1.5");
		assertFalse(input.isInvalid());
		input.type("1.505");
		assertTrue(input.isInvalid());
		input.commit();
		assertEquals(151, input.getPropertyValue());
		assertTrue(NumberField.hasExcessDecimals("2.50", 1));
		assertFalse(NumberField.hasExcessDecimals("2", 0));
	}

	@Test
	void aStepButtonDisabledByTheLossOfTheFocusOfTheEntryDoesNotTakeTheFocus() {
		final Probe input = new Probe();
		input.range(16, 64).value(32);
		input.entry().keepFocus();
		assertTrue(input.isEntryFocused());
		input.type("0");
		assertTrue(input.isInvalid());
		// the press on "-" moves the focus: the entry commits 16, which disables "-"
		input.down().keepFocus();
		assertEquals(16, input.getPropertyValue());
		assertTrue(input.down().getPropertyDisabled());
		assertFalse(input.down().isFocused(), "a disabled button does not take the focus");
		// the press goes on to the hold: nothing to hold, the keyboard goes back to the entry
		input.down().signalDown.emit();
		assertFalse(input.holding());
		assertTrue(input.isEntryFocused());
		input.entry().rmFocus();
	}

	@Test
	void aDisabledWidgetCannotTakeTheFocusByAClick() {
		final Probe input = new Probe();
		input.entry().keepFocus();
		input.up().setPropertyDisabled(true);
		input.up().keepFocus();
		assertFalse(input.up().isFocused());
		assertTrue(input.isEntryFocused(), "the focus stays where it was");
		input.entry().rmFocus();
	}

	@Test
	void aHoldThatReachesTheBoundIsOver() {
		final Probe input = new Probe();
		input.range(0, 2).value(0);
		input.up().signalDown.emit();
		input.tick(0.4f);
		input.tick(1.0f);
		assertEquals(2, input.getPropertyValue());
		assertFalse(input.holding());
		assertTrue(input.up().getPropertyDisabled());
		assertFalse(input.up().isPressed());
	}

	@Test
	void theFocusGivenToTheInputGoesToItsEntry() {
		final Probe input = new Probe();
		input.keepFocus();
		assertTrue(input.isEntryFocused(), "a dialog opens with the keys on the number");
		assertEquals(input.entry(), Ewol.getContext().getWidgetManager().focusGet());
		Ewol.getContext().getWidgetManager().focusClear();
		input.keepFocusFromKeyboard();
		assertTrue(input.isEntryFocused());
		Ewol.getContext().getWidgetManager().focusClear();
	}

	@Test
	void aDestroyedInputStopsItsHold() {
		final Probe input = new Probe();
		input.range(0, 100).value(0);
		input.hold(1);
		assertTrue(input.holding());
		input.destroy();
		assertFalse(input.holding());
	}
}
