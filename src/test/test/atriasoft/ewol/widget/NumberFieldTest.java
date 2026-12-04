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
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.TestAccess;

class NumberFieldTest {

	private NumberField numberInput;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.numberInput = new NumberField();
	}

	@Test
	void testDefaultValues() {
		assertEquals(0.0, this.numberInput.getValue(), "Default value should be 0");
		assertEquals(Double.NEGATIVE_INFINITY, this.numberInput.getMin(), "Default min should be unbounded");
		assertEquals(Double.POSITIVE_INFINITY, this.numberInput.getMax(), "Default max should be unbounded");
		assertEquals(1.0, this.numberInput.getIncrement(), "Default increment should be 1");
		assertEquals(0, this.numberInput.getDecimals(), "Default mantis should be 0");
	}

	@Test
	void testSetValue() {
		this.numberInput.setValue(42);
		assertEquals(42, this.numberInput.getValue(), "Value should be set to 42");
	}

	@Test
	void testValueClamping() {
		this.numberInput.setMin(0);
		this.numberInput.setMax(100);

		this.numberInput.setValue(150);
		assertEquals(100, this.numberInput.getValue(), "Value should be clamped to max");

		this.numberInput.setValue(-10);
		assertEquals(0, this.numberInput.getValue(), "Value should be clamped to min");
	}

	@Test
	void testIncrement() {
		this.numberInput.setMin(0);
		this.numberInput.setMax(100);
		this.numberInput.setValue(50);
		this.numberInput.setIncrement(5);

		assertEquals(5, this.numberInput.getIncrement(), "Increment should be 5");
	}

	@Test
	void testMantisConversion() {
		this.numberInput.setDecimals(2);
		this.numberInput.setValue(12.34);

		assertEquals(12.34, this.numberInput.getValue(), 0.001, "Value with 2 decimals should be 12.34");
		assertEquals("12.34", this.numberInput.getText(), "the entry shows the decimals");
	}

	@Test
	void testMantisZero() {
		this.numberInput.setDecimals(0);
		this.numberInput.setValue(100);

		assertEquals(100.0, this.numberInput.getValue(), 0.001, "Value with no decimal should be 100.0");
	}

	@Test
	void theFocusRingGoesAroundTheEntryAndItsStepsTogether() {
		WidgetInternals.measure(this.numberInput);
		final Vector2f size = this.numberInput.getMeasuredMinSize().add(40, 0);
		WidgetInternals.setOrigin(this.numberInput, new Vector2f(100, 50));
		WidgetInternals.setSize(this.numberInput, size);
		WidgetInternals.onLayout(this.numberInput);
		final Style input = this.numberInput.getStyle();
		final float offset = input.number("outline-offset", StyleState.FOCUSED, 0.0f);
		assertTrue(input.number("outline-width", StyleState.FOCUSED, 0.0f) > 0.0f);
		// the entry draws no ring of its own: it would be cut where the steps join it
		final Style entry = ThemeManager.style("NumberField.entry");
		assertEquals(0.0f, entry.number("outline-width", StyleState.FOCUSED, -1.0f));
		assertEquals(ThemeManager.get().color("focus"), entry.color("border-color", StyleState.FOCUSED));
		// the ring of the whole input lies in the margin of its parts, inside the input
		final Vector2f[] bounds = TestAccess.frameBounds(this.numberInput);
		assertNotNull(bounds);
		assertEquals(offset, bounds[0].x(), 0.01f);
		assertEquals(offset, bounds[0].y(), 0.01f);
		assertEquals(size.x() - offset, bounds[1].x(), 0.01f);
		assertEquals(size.y() - offset, bounds[1].y(), 0.01f);
		assertFalse(this.numberInput.isEntryFocused());
	}

	@Test
	void aRingKeepsTheSquareCornersOfItsFrameSquare() {
		assertEquals(new BorderRadius(8, 0, 0, 8), TestAccess.ringRadius(new BorderRadius(6, 0, 0, 6), 2));
		assertEquals(new BorderRadius(6, 0, 0, 6), TestAccess.ringRadius(new BorderRadius(6, 0, 0, 6), 0));
		assertEquals(new BorderRadius(0), TestAccess.ringRadius(new BorderRadius(0), 2));
	}
}
