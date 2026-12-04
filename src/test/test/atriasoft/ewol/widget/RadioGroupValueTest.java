package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioGroup;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

/** {@code RadioGroup<T>}: a value per radio, the value of the group, and a group that holds radios only. */
class RadioGroupValueTest {
	private enum Quality {
		LOW, HIGH
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void eachRadioStandsForAValueAndShowsItsText() {
		final RadioGroup<Quality> group = RadioGroup.<Quality>vertical().add(Quality.LOW, "Low").add(Quality.HIGH, "High")
				.value(Quality.HIGH);
		assertEquals(Quality.HIGH, group.getValue());
		assertEquals(1, group.getSelectedIndex());
		assertEquals("Low", group.getRadioButtons().get(0).getText());
		assertSame(group.getRadioButtons().get(1), group.getSelectedRadio());
		// a value alone: its text is String.valueOf
		final RadioGroup<Integer> numbers = RadioGroup.<Integer>horizontal().add(1).add(2);
		assertEquals("2", numbers.getRadioButtons().get(1).getText());
		assertNull(numbers.getValue(), "nothing checked yet");
	}

	@Test
	void theUserChoiceComesAsTheValue() {
		final List<Quality> chosen = new ArrayList<>();
		final RadioGroup<Quality> group = RadioGroup.<Quality>vertical().add(Quality.LOW, "Low")
				.add(Quality.HIGH, new Label("High")).onChange(quality -> chosen.add(quality));
		UserInput.click(group.getRadioButtons().get(1).getIndicator());
		assertEquals(List.of(Quality.HIGH), chosen);
		assertEquals(Quality.HIGH, group.getValue());
	}

	@Test
	void aValueGivenBeforeItsRadioIsCheckedWhenItArrives() {
		final RadioGroup<Quality> group = RadioGroup.<Quality>vertical().value(Quality.HIGH);
		assertNull(group.getValue());
		group.add(Quality.LOW, "Low");
		assertNull(group.getValue());
		group.add(Quality.HIGH, "High");
		assertEquals(Quality.HIGH, group.getValue());
		group.setValue(null);
		assertEquals(-1, group.getSelectedIndex());
	}

	@Test
	void aGroupHoldsRadiosOnlyAndARadioHasAValue() {
		final RadioGroup<String> group = RadioGroup.<String>vertical();
		final IllegalStateException widget = assertThrows(IllegalStateException.class, () -> group.add(new Label("x")));
		assertTrue(widget.getMessage().contains("add(value, widget)"), widget.getMessage());
		final IllegalArgumentException value = assertThrows(IllegalArgumentException.class, () -> group.add(null, "x"));
		assertTrue(value.getMessage().contains("setValue(null)"), value.getMessage());
		assertThrows(IllegalArgumentException.class, () -> group.add("a", (Label) null));
		assertEquals(0, group.getRadioButtons().size());
	}
}
