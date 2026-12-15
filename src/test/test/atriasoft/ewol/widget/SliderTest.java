package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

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
import org.atriasoft.ewol.internal.WidgetInternals;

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
		assertEquals(0.0f, slider.getValue(), 0.001f, "Default value should be 0");
		assertEquals(0.0f, slider.getMin(), 0.001f, "Default minimum should be 0");
		assertEquals(10.0f, slider.getMax(), 0.001f, "Default maximum should be 10");
		assertEquals(0.1f, slider.getStep(), 0.001f, "Default step should be 0.1");
	}

	@Test
	void testSetValue() {
		slider.setValue(5.0f);
		assertEquals(5.0f, slider.getValue(), 0.001f, "Value should be set to 5");
	}

	@Test
	void testValueClamping() {
		slider.setValue(15.0f);
		assertEquals(10.0f, slider.getValue(), 0.001f, "Value should be clamped to maximum");

		slider.setValue(-5.0f);
		assertEquals(0.0f, slider.getValue(), 0.001f, "Value should be clamped to minimum");
	}

	@Test
	void testStepRounding() {
		slider.setStep(1.0f);
		slider.setValue(5.4f);
		assertEquals(5.0f, slider.getValue(), 0.001f, "Value should be rounded to nearest step");

		slider.setValue(5.6f);
		assertEquals(6.0f, slider.getValue(), 0.001f, "Value should be rounded to nearest step");
	}

	@Test
	void testMinMaxChange() {
		slider.setValue(5.0f);
		slider.setMax(3.0f);
		assertEquals(3.0f, slider.getValue(), 0.001f, "Value should be clamped when max changes");

		slider.setMin(2.0f);
		slider.setValue(1.0f);
		assertEquals(2.0f, slider.getValue(), 0.001f, "Value should be clamped when below new min");
	}

	@Test
	void aValueSetBeforeTheRangeIsKept() {
		// the default range is 0..10: the 50 asked for was clamped to 10 and lost
		assertEquals(50.0f, Slider.create().value(50).range(0, 100).getValue(), 0.001f);
		assertEquals(50.0f, Slider.create().range(0, 100).value(50).getValue(), 0.001f);
		assertEquals(50.0f, Slider.create().value(50).max(100).getValue(), 0.001f);
		// a range that does not hold it still clamps it
		assertEquals(20.0f, Slider.create().value(50).range(0, 20).getValue(), 0.001f);
	}

	@Test
	void aValueGivenByTheUserIsNotReplacedByAnOlderRequestWhenTheRangeGrows() {
		slider.range(0, 100).value(90);
		slider.max(20);
		assertEquals(20.0f, slider.getValue(), 0.001f);
		// the user pushes it past its end: the value is clamped, and neither that push nor the 90 asked for before
		// comes back when the range grows
		key(KeyKeyboard.RIGHT);
		assertEquals(20.0f, slider.getValue(), 0.001f);
		slider.max(100);
		assertEquals(20.0f, slider.getValue(), 0.001f, "no silent jump");
		key(KeyKeyboard.LEFT);
		final double moved = slider.getValue();
		assertTrue(moved < 20.0f);
		// the value the user left (inside the range when given) is the one a range narrowed then widened gives back
		slider.max(10);
		slider.max(100);
		assertEquals(moved, slider.getValue(), 0.001f);
	}

	private boolean key(final KeyKeyboard type) {
		return WidgetInternals.systemEventEntry(slider, new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
	}

	private boolean wheel(final int notch, final KeyStatus status) {
		return WidgetInternals.systemEventInput(slider, new InputSystem(KeyType.mouse, status, notch, Vector2f.ZERO, slider, 0, new KeySpecial()));
	}

	@Test
	void testArrowsStepTheValue() {
		slider.setStep(1.0f);
		slider.setValue(5.0f);
		assertTrue(key(KeyKeyboard.RIGHT));
		assertEquals(6.0f, slider.getValue(), 0.001f);
		key(KeyKeyboard.UP);
		assertEquals(7.0f, slider.getValue(), 0.001f);
		key(KeyKeyboard.LEFT);
		key(KeyKeyboard.DOWN);
		assertEquals(5.0f, slider.getValue(), 0.001f);
	}

	@Test
	void testPagesHomeEnd() {
		slider.setStep(0.5f);
		slider.setValue(5.0f);
		key(KeyKeyboard.PAGE_UP);
		assertEquals(6.0f, slider.getValue(), 0.001f, "a tenth of the range");
		key(KeyKeyboard.PAGE_DOWN);
		key(KeyKeyboard.PAGE_DOWN);
		assertEquals(4.0f, slider.getValue(), 0.001f);
		key(KeyKeyboard.END);
		assertEquals(10.0f, slider.getValue(), 0.001f);
		key(KeyKeyboard.RIGHT);
		assertEquals(10.0f, slider.getValue(), 0.001f, "stays at the maximum");
		key(KeyKeyboard.START);
		assertEquals(0.0f, slider.getValue(), 0.001f);
	}

	@Test
	void testKeysEmitTheChangeOnceAndOtherKeysAreLeft() {
		final List<Double> values = new ArrayList<>();
		slider.onChange(values::add);
		slider.setStep(1.0f);
		key(KeyKeyboard.RIGHT);
		assertEquals(List.of(1.0), values);
		assertFalse(key(KeyKeyboard.F1));
		assertEquals(List.of(1.0), values, "a key that is not the slider's emits nothing");
	}

	@Test
	void aKeyStepEndsItsChangeAndAStepAtTheEndEndsNothing() {
		final List<Double> ends = new ArrayList<>();
		slider.onChangeEnd(ends::add);
		slider.setStep(1.0f);
		key(KeyKeyboard.RIGHT);
		assertEquals(List.of(1.0), ends);
		key(KeyKeyboard.START);
		key(KeyKeyboard.LEFT);
		assertEquals(List.of(1.0, 0.0), ends, "a step that changes nothing ends nothing");
		assertFalse(slider.isDragging());
	}

	@Test
	void testWheelChangesTheValueOnlyWhenFocused() {
		slider.setStep(1.0f);
		slider.setValue(5.0f);
		// no focus: the wheel is left to the ScrollView around
		assertFalse(wheel(5, KeyStatus.down));
		assertEquals(5.0f, slider.getValue(), 0.001f);
		slider.requestFocus();
		assertTrue(slider.isFocused());
		// the notch up (5) raises the value, the notch down (4) lowers it
		assertTrue(wheel(5, KeyStatus.down));
		assertEquals(6.0f, slider.getValue(), 0.001f);
		assertTrue(wheel(4, KeyStatus.down));
		assertTrue(wheel(4, KeyStatus.down));
		assertEquals(4.0f, slider.getValue(), 0.001f);
		// the release of the notch is taken too, without a second step
		assertTrue(wheel(4, KeyStatus.up));
		assertEquals(4.0f, slider.getValue(), 0.001f);
	}
}
