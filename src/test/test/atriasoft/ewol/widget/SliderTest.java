package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

class SliderTest {

	private Slider slider;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		slider = new Slider();
	}

	@Test
	void testDefaultValues() {
		assertEquals(0.0f, slider.getPropertyValue(), 0.001f, "Default value should be 0");
		assertEquals(0.0f, slider.getPropertyMinimum(), 0.001f, "Default minimum should be 0");
		assertEquals(10.0f, slider.getPropertyMaximum(), 0.001f, "Default maximum should be 10");
		assertEquals(0.1f, slider.getPropertyStep(), 0.001f, "Default step should be 0.1");
	}

	@Test
	void testSetValue() {
		slider.setPropertyValue(5.0f);
		assertEquals(5.0f, slider.getPropertyValue(), 0.001f, "Value should be set to 5");
	}

	@Test
	void testValueClamping() {
		slider.setPropertyValue(15.0f);
		assertEquals(10.0f, slider.getPropertyValue(), 0.001f, "Value should be clamped to maximum");

		slider.setPropertyValue(-5.0f);
		assertEquals(0.0f, slider.getPropertyValue(), 0.001f, "Value should be clamped to minimum");
	}

	@Test
	void testStepRounding() {
		slider.setPropertyStep(1.0f);
		slider.setPropertyValue(5.4f);
		assertEquals(5.0f, slider.getPropertyValue(), 0.001f, "Value should be rounded to nearest step");

		slider.setPropertyValue(5.6f);
		assertEquals(6.0f, slider.getPropertyValue(), 0.001f, "Value should be rounded to nearest step");
	}

	@Test
	void testMinMaxChange() {
		slider.setPropertyValue(5.0f);
		slider.setPropertyMaximum(3.0f);
		assertEquals(3.0f, slider.getPropertyValue(), 0.001f, "Value should be clamped when max changes");

		slider.setPropertyMinimum(2.0f);
		slider.setPropertyValue(1.0f);
		assertEquals(2.0f, slider.getPropertyValue(), 0.001f, "Value should be clamped when below new min");
	}

	@Test
	void aValueSetBeforeTheRangeIsKept() {
		// the default range is 0..10: the 50 asked for was clamped to 10 and lost
		assertEquals(50.0f, Slider.create().value(50).range(0, 100).getPropertyValue(), 0.001f);
		assertEquals(50.0f, Slider.create().range(0, 100).value(50).getPropertyValue(), 0.001f);
		assertEquals(50.0f, Slider.create().value(50).max(100).getPropertyValue(), 0.001f);
		// a range that does not hold it still clamps it
		assertEquals(20.0f, Slider.create().value(50).range(0, 20).getPropertyValue(), 0.001f);
	}

	@Test
	void aValueGivenByTheUserIsNotReplacedByAnOlderRequestWhenTheRangeGrows() {
		slider.range(0, 100).value(90);
		slider.max(20);
		assertEquals(20.0f, slider.getPropertyValue(), 0.001f);
		// the user pushes it past its end: the value is clamped, and neither that push nor the 90 asked for before
		// comes back when the range grows
		key(KeyKeyboard.RIGHT);
		assertEquals(20.0f, slider.getPropertyValue(), 0.001f);
		slider.max(100);
		assertEquals(20.0f, slider.getPropertyValue(), 0.001f, "no silent jump");
		key(KeyKeyboard.LEFT);
		final float moved = slider.getPropertyValue();
		assertTrue(moved < 20.0f);
		// the value the user left (inside the range when given) is the one a range narrowed then widened gives back
		slider.max(10);
		slider.max(100);
		assertEquals(moved, slider.getPropertyValue(), 0.001f);
	}

	@Test
	void testSignalNotNull() {
		assertNotNull(slider.signalValue, "signalValue should not be null");
	}

	private boolean key(final KeyKeyboard type) {
		return slider.systemEventEntry(new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
	}

	private boolean wheel(final int notch, final KeyStatus status) {
		return slider.systemEventInput(
				new InputSystem(KeyType.mouse, status, notch, Vector2f.ZERO, slider, 0, new KeySpecial()));
	}

	@Test
	void testArrowsStepTheValue() {
		slider.setPropertyStep(1.0f);
		slider.setPropertyValue(5.0f);
		assertTrue(key(KeyKeyboard.RIGHT));
		assertEquals(6.0f, slider.getPropertyValue(), 0.001f);
		key(KeyKeyboard.UP);
		assertEquals(7.0f, slider.getPropertyValue(), 0.001f);
		key(KeyKeyboard.LEFT);
		key(KeyKeyboard.DOWN);
		assertEquals(5.0f, slider.getPropertyValue(), 0.001f);
	}

	@Test
	void testPagesHomeEnd() {
		slider.setPropertyStep(0.5f);
		slider.setPropertyValue(5.0f);
		key(KeyKeyboard.PAGE_UP);
		assertEquals(6.0f, slider.getPropertyValue(), 0.001f, "a tenth of the range");
		key(KeyKeyboard.PAGE_DOWN);
		key(KeyKeyboard.PAGE_DOWN);
		assertEquals(4.0f, slider.getPropertyValue(), 0.001f);
		key(KeyKeyboard.END);
		assertEquals(10.0f, slider.getPropertyValue(), 0.001f);
		key(KeyKeyboard.RIGHT);
		assertEquals(10.0f, slider.getPropertyValue(), 0.001f, "stays at the maximum");
		key(KeyKeyboard.START);
		assertEquals(0.0f, slider.getPropertyValue(), 0.001f);
	}

	@Test
	void testKeysEmitTheSignalOnceAndOtherKeysAreLeft() {
		final List<Float> values = new ArrayList<>();
		final Connection connection = slider.signalValue.connect(values::add);
		slider.setPropertyStep(1.0f);
		key(KeyKeyboard.RIGHT);
		assertEquals(List.of(1.0f), values);
		assertFalse(key(KeyKeyboard.F1));
		assertTrue(connection.isConnected());
	}

	@Test
	void testWheelChangesTheValueOnlyWhenFocused() {
		slider.setPropertyStep(1.0f);
		slider.setPropertyValue(5.0f);
		// no focus: the wheel is left to the ScrollView around
		assertFalse(wheel(5, KeyStatus.down));
		assertEquals(5.0f, slider.getPropertyValue(), 0.001f);
		slider.keepFocus();
		assertTrue(slider.isFocused());
		// the notch up (5) raises the value, the notch down (4) lowers it
		assertTrue(wheel(5, KeyStatus.down));
		assertEquals(6.0f, slider.getPropertyValue(), 0.001f);
		assertTrue(wheel(4, KeyStatus.down));
		assertTrue(wheel(4, KeyStatus.down));
		assertEquals(4.0f, slider.getPropertyValue(), 0.001f);
		// the release of the notch is taken too, without a second step
		assertTrue(wheel(4, KeyStatus.up));
		assertEquals(4.0f, slider.getPropertyValue(), 0.001f);
	}
}
