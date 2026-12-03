package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.NumberField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

class NumberFieldTest {

	private NumberField numberInput;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		numberInput = new NumberField();
	}

	@Test
	void testDefaultValues() {
		assertEquals(0, numberInput.getPropertyValue(), "Default value should be 0");
		assertEquals(Long.MIN_VALUE, numberInput.getPropertyMin(), "Default min should be Long.MIN_VALUE");
		assertEquals(Long.MAX_VALUE, numberInput.getPropertyMax(), "Default max should be Long.MAX_VALUE");
		assertEquals(1, numberInput.getPropertyIncrement(), "Default increment should be 1");
		assertEquals(0, numberInput.getPropertyMantis(), "Default mantis should be 0");
	}

	@Test
	void testSetValue() {
		numberInput.setPropertyValue(42);
		assertEquals(42, numberInput.getPropertyValue(), "Value should be set to 42");
	}

	@Test
	void testValueClamping() {
		numberInput.setPropertyMin(0);
		numberInput.setPropertyMax(100);

		numberInput.setPropertyValue(150);
		assertEquals(100, numberInput.getPropertyValue(), "Value should be clamped to max");

		numberInput.setPropertyValue(-10);
		assertEquals(0, numberInput.getPropertyValue(), "Value should be clamped to min");
	}

	@Test
	void testIncrement() {
		numberInput.setPropertyMin(0);
		numberInput.setPropertyMax(100);
		numberInput.setPropertyValue(50);
		numberInput.setPropertyIncrement(5);

		assertEquals(5, numberInput.getPropertyIncrement(), "Increment should be 5");
	}

	@Test
	void testMantisConversion() {
		numberInput.setPropertyMantis(2);
		numberInput.setPropertyValue(1234);

		assertEquals(12.34, numberInput.getValueAsDouble(), 0.001, "Value as double with mantis 2 should be 12.34");
	}

	@Test
	void testMantisZero() {
		numberInput.setPropertyMantis(0);
		numberInput.setPropertyValue(100);

		assertEquals(100.0, numberInput.getValueAsDouble(), 0.001, "Value as double with mantis 0 should be 100.0");
	}

	@Test
	void testSignalsNotNull() {
		assertNotNull(numberInput.signalValue, "signalValue should not be null");
		assertNotNull(numberInput.signalValueDouble, "signalValueDouble should not be null");
	}

	@Test
	void theFocusRingGoesAroundTheEntryAndItsStepsTogether() {
		numberInput.calculateMinMaxSize();
		final Vector2f size = numberInput.getCalculateMinSize().add(40, 0);
		numberInput.setOrigin(new Vector2f(100, 50));
		numberInput.setSize(size);
		numberInput.onChangeSize();
		final Style input = numberInput.getStyle();
		final float offset = input.number("outline-offset", StyleState.FOCUSED, 0.0f);
		assertTrue(input.number("outline-width", StyleState.FOCUSED, 0.0f) > 0.0f);
		// the entry draws no ring of its own: it would be cut where the steps join it
		final Style entry = ThemeManager.style("NumberField.entry");
		assertEquals(0.0f, entry.number("outline-width", StyleState.FOCUSED, -1.0f));
		assertEquals(ThemeManager.get().color("focus"), entry.color("border-color", StyleState.FOCUSED));
		// the ring of the whole input lies in the margin of its parts, inside the input
		final Vector2f[] bounds = numberInput.getFrameBounds();
		assertNotNull(bounds);
		assertEquals(offset, bounds[0].x(), 0.01f);
		assertEquals(offset, bounds[0].y(), 0.01f);
		assertEquals(size.x() - offset, bounds[1].x(), 0.01f);
		assertEquals(size.y() - offset, bounds[1].y(), 0.01f);
		assertFalse(numberInput.isEntryFocused());
	}

	@Test
	void aRingKeepsTheSquareCornersOfItsFrameSquare() {
		assertEquals(new BorderRadius(8, 0, 0, 8), Box.ringRadius(new BorderRadius(6, 0, 0, 6), 2));
		assertEquals(new BorderRadius(6, 0, 0, 6), Box.ringRadius(new BorderRadius(6, 0, 0, 6), 0));
		assertEquals(new BorderRadius(0), Box.ringRadius(new BorderRadius(0), 2));
	}
}
