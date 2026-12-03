package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.NumberInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The behavior of the number input: decimals, commit-time clamping, saturation, keys, wheel, press-and-hold.
 */
class NumberInputBehaviorTest {

	/** Gives the tests the parts of the input. */
	private static final class Probe extends NumberInput {
		Entry entry() {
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
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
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
		assertEquals("1.50", NumberInput.format(150, 2));
		assertEquals("150", NumberInput.format(150, 0));
	}

	@Test
	void aDecimalTextIsParsedToTheScaledValue() {
		assertEquals(150L, NumberInput.parse("1.5", 2));
		assertEquals(150L, NumberInput.parse(" 1,50 ", 2));
		assertEquals(-25L, NumberInput.parse("-.25", 2));
		assertEquals(2L, NumberInput.parse("1.5", 0));
		assertEquals(7L, NumberInput.parse("+7", 0));
		assertNull(NumberInput.parse("", 2));
		assertNull(NumberInput.parse("-", 2));
		assertNull(NumberInput.parse("1e3", 2));
		assertNull(NumberInput.parse("abc", 2));
		assertNull(NumberInput.parse("1.2.3", 2));
		assertNull(NumberInput.parse("99999999999999999999", 0));
		assertEquals(Long.MAX_VALUE, NumberInput.parse(Long.toString(Long.MAX_VALUE), 0));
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
		final Style entry = ThemeManager.style("NumberInput.entry");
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
		assertEquals(Long.MAX_VALUE, NumberInput.saturatedAdd(Long.MAX_VALUE, 1));
		assertEquals(Long.MIN_VALUE, NumberInput.saturatedAdd(Long.MIN_VALUE, -1));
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
		assertTrue(NumberInput.hasExcessDecimals("2.50", 1));
		assertFalse(NumberInput.hasExcessDecimals("2", 0));
	}
}
