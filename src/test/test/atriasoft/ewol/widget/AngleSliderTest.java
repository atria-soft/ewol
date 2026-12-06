/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.AngleDirection;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The dial: the angle of a point, snap, wrap and clamp, the keyboard, and the events (the user's only). */
class AngleSliderTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final AngleSlider dial) {
		return HeadlessUi.show(() -> Window.create("Dial").size(400, 300).content(Column.of(dial, Button.create("Other"))));
	}

	/** A point on the ring at a compass angle, in the coordinates of the window. */
	private static Vector2f onRing(final AngleSlider dial, final double compass) {
		final Vector2f middle = UserInput.center(dial);
		final double distance = Math.min(dial.getSize().x(), dial.getSize().y()) * 0.33;
		final double radians = Math.toRadians(compass);
		return new Vector2f(middle.x() + (float) (distance * Math.sin(radians)), middle.y() + (float) (distance * Math.cos(radians)));
	}

	private static void click(final AngleSlider dial, final double compass) {
		UserInput.mouse(dial, KeyStatus.pressSingle, 1, onRing(dial, compass));
	}

	// ---- the angle of a point ----

	@Test
	void theAngleOfAPointIsACompassAngle() {
		assertEquals(0.0, AngleSlider.compassAngle(0, 1), 1e-9);
		assertEquals(90.0, AngleSlider.compassAngle(1, 0), 1e-9);
		assertEquals(180.0, AngleSlider.compassAngle(0, -1), 1e-9);
		assertEquals(270.0, AngleSlider.compassAngle(-1, 0), 1e-9);
		assertEquals(45.0, AngleSlider.compassAngle(1, 1), 1e-9);
		assertEquals(315.0, AngleSlider.compassAngle(-1, 1), 1e-9);
	}

	@Test
	void aPointGivesAValueFromTheStartAngleAndTheDirection() {
		final AngleSlider dial = AngleSlider.create();
		assertEquals(90.0, dial.valueAt(1, 0), 1e-9);
		dial.setStartAngle(90);
		assertEquals(0.0, dial.valueAt(1, 0), 1e-9, "the min sits on the right");
		assertEquals(270.0, dial.valueAt(0, 1), 1e-9);
		dial.setDirection(AngleDirection.COUNTERCLOCKWISE);
		assertEquals(90.0, dial.valueAt(0, 1), 1e-9, "counter-clockwise: the top is a quarter turn from the right");
		assertEquals(0.0, dial.compassAngleOf(90.0), 1e-9, "on the ring: a value of 90 counter-clockwise from the right is the top");
	}

	// ---- snap, wrap, clamp ----

	@Test
	void theValueSnapsToTheStep() {
		final AngleSlider dial = AngleSlider.create().step(15);
		dial.setValue(22);
		assertEquals(15.0, dial.getValue());
		dial.setValue(23);
		assertEquals(30.0, dial.getValue());
		assertEquals(45.0, dial.valueAt(1, 1), 1e-9);
		assertEquals(60.0, dial.valueAt(Math.sin(Math.toRadians(58)), Math.cos(Math.toRadians(58))), 1e-9);
	}

	@Test
	void aFullDialWraps() {
		final AngleSlider dial = AngleSlider.create();
		assertTrue(dial.isWrapping());
		dial.setValue(370);
		assertEquals(10.0, dial.getValue(), 1e-9);
		dial.setValue(-30);
		assertEquals(330.0, dial.getValue(), 1e-9);
		dial.setValue(360);
		assertEquals(360.0, dial.getValue(), "the max itself is kept");
	}

	@Test
	void aGaugeClampsAndTheGapGoesToTheNearestEnd() {
		final AngleSlider dial = AngleSlider.create().range(0, 270);
		assertFalse(dial.isWrapping());
		dial.setValue(300);
		assertEquals(270.0, dial.getValue());
		dial.setValue(-10);
		assertEquals(0.0, dial.getValue());
		// the gap is from 270 to 360 (compass): 300 is near the max, 340 near the min
		assertEquals(270.0, dial.valueAt(Math.sin(Math.toRadians(300)), Math.cos(Math.toRadians(300))), 1e-9);
		assertEquals(0.0, dial.valueAt(Math.sin(Math.toRadians(340)), Math.cos(Math.toRadians(340))), 1e-9);
	}

	@Test
	void aBadRangeIsRefused() {
		final AngleSlider dial = AngleSlider.create();
		assertThrows(IllegalArgumentException.class, () -> dial.setRange(10, 10));
		assertThrows(IllegalArgumentException.class, () -> dial.setRange(0, 400));
		assertThrows(IllegalArgumentException.class, () -> dial.setStep(-1));
		dial.setRange(-180, 180);
		dial.setValue(200);
		assertEquals(-160.0, dial.getValue(), 1e-9);
	}

	@Test
	void theValueTextUsesTheFormatter() {
		final AngleSlider dial = AngleSlider.create().value(90);
		assertEquals("90°", dial.getValueText());
		dial.setValue(22.5);
		assertEquals("22.5°", dial.getValueText());
		dial.setValueFormat(v -> Math.round(v) + " deg");
		assertEquals("23 deg", dial.getValueText());
	}

	// ---- the pointer ----

	@Test
	void aClickOnTheRingJumpsThereAndEndsTheChange() {
		final List<Double> changes = new ArrayList<>();
		final List<Double> ends = new ArrayList<>();
		final AngleSlider dial = AngleSlider.create().step(15).onChange(changes::add).onChangeEnd(ends::add);
		final HeadlessUi ui = show(dial);
		click(dial, 90);
		assertEquals(90.0, dial.getValue(), 1e-9);
		assertTrue(dial.isFocused());
		assertEquals(List.of(90.0), changes);
		assertEquals(List.of(90.0), ends);
		click(dial, 90);
		assertEquals(1, changes.size(), "the same value is no change");
		ui.checkLayout();
	}

	@Test
	void theMiddleOfTheDialIsNotTheRing() {
		final AngleSlider dial = AngleSlider.create();
		show(dial);
		UserInput.click(dial);
		assertEquals(0.0, dial.getValue());
	}

	@Test
	void aDragFollowsThePointerAndEndsOnRelease() {
		final List<Double> changes = new ArrayList<>();
		final List<Double> ends = new ArrayList<>();
		final AngleSlider dial = AngleSlider.create().step(10).onChange(changes::add).onChangeEnd(ends::add);
		show(dial);
		UserInput.mouse(dial, KeyStatus.down, 1, onRing(dial, 90));
		assertTrue(dial.isDragging());
		UserInput.mouse(dial, KeyStatus.move, 1, onRing(dial, 180));
		UserInput.mouse(dial, KeyStatus.move, 1, onRing(dial, 270));
		assertEquals(270.0, dial.getValue(), 1e-9);
		assertTrue(ends.isEmpty(), "no end while the pointer is down");
		UserInput.mouse(dial, KeyStatus.up, 1, onRing(dial, 300));
		assertFalse(dial.isDragging());
		assertEquals(300.0, dial.getValue(), 1e-9);
		assertEquals(List.of(90.0, 180.0, 270.0, 300.0), changes);
		assertEquals(List.of(300.0), ends, "one end, after the drag");
	}

	@Test
	void aDisabledDialAnswersNothing() {
		final List<Double> changes = new ArrayList<>();
		final AngleSlider dial = AngleSlider.create().onChange(changes::add);
		dial.setDisabled(true);
		show(dial);
		click(dial, 90);
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(0.0, dial.getValue());
		assertTrue(changes.isEmpty());
	}

	// ---- the keyboard ----

	@Test
	void theArrowsStepAndWrap() {
		final List<Double> ends = new ArrayList<>();
		final AngleSlider dial = AngleSlider.create().step(15).onChangeEnd(ends::add);
		show(dial);
		UserInput.key(dial, KeyKeyboard.RIGHT);
		UserInput.key(dial, KeyKeyboard.UP);
		assertEquals(30.0, dial.getValue());
		UserInput.key(dial, KeyKeyboard.LEFT);
		UserInput.key(dial, KeyKeyboard.DOWN);
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(345.0, dial.getValue(), 1e-9, "a full dial wraps below the min");
		assertEquals(5, ends.size(), "each step of a key ends a change");
	}

	@Test
	void anArrowWithoutStepMovesOneDegree() {
		final AngleSlider dial = AngleSlider.create();
		show(dial);
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(1.0, dial.getValue());
	}

	@Test
	void thePageKeysTakeABigStepAndHomeEndGoToTheEnds() {
		final AngleSlider dial = AngleSlider.create().step(5);
		show(dial);
		UserInput.key(dial, KeyKeyboard.PAGE_UP);
		assertEquals(30.0, dial.getValue(), "a twelfth of the span");
		UserInput.key(dial, KeyKeyboard.PAGE_UP);
		UserInput.key(dial, KeyKeyboard.PAGE_DOWN);
		assertEquals(30.0, dial.getValue());
		UserInput.key(dial, KeyKeyboard.END);
		assertEquals(360.0, dial.getValue());
		UserInput.key(dial, KeyKeyboard.START);
		assertEquals(0.0, dial.getValue());
	}

	@Test
	void aGaugeStopsAtItsEnds() {
		final AngleSlider dial = AngleSlider.create().range(0, 90).step(30);
		show(dial);
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(0.0, dial.getValue());
		UserInput.key(dial, KeyKeyboard.END);
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(90.0, dial.getValue());
	}

	@Test
	void aStepThatDoesNotDivideTheSpanStaysOnTheGrid() {
		final AngleSlider dial = AngleSlider.create().step(7);
		dial.setValue(361);
		assertEquals(0.0, dial.getValue(), 1e-9, "wrapped first (1), then on the grid");
		dial.setValue(364);
		assertEquals(7.0, dial.getValue(), 1e-9, "wrapped first (4), then on the grid: never 364 - 360");
		dial.setValue(358);
		assertEquals(357.0, dial.getValue(), 1e-9);
		dial.setValue(359.5);
		assertEquals(0.0, dial.getValue(), 1e-9, "nearer to the end of the dial, which is the min");
		dial.setValue(360);
		assertEquals(360.0, dial.getValue(), "the max itself is a value");
	}

	@Test
	void theKeysGoTheSameDistanceBothWaysAroundTheEndsOfAWholeDial() {
		final AngleSlider dial = AngleSlider.create().step(7);
		show(dial);
		dial.setValue(357);
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(360.0, dial.getValue(), 1e-9, "up from the last point of the grid stops at the max");
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(7.0, dial.getValue(), 1e-9, "and goes on from the min");
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(0.0, dial.getValue(), 1e-9);
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(357.0, dial.getValue(), 1e-9, "down from the min goes to the last point of the grid");
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(350.0, dial.getValue(), 1e-9);
		dial.setValue(360);
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(357.0, dial.getValue(), 1e-9, "down from the max: the last point of the grid");
	}

	@Test
	void aGaugeSnapsItsEndsEvenOffTheGrid() {
		final AngleSlider dial = AngleSlider.create().range(0, 100).step(30);
		show(dial);
		dial.setValue(97);
		assertEquals(100.0, dial.getValue(), "nearer to the max than to the last point of the grid (90)");
		dial.setValue(80);
		assertEquals(90.0, dial.getValue());
		dial.setValue(100);
		UserInput.key(dial, KeyKeyboard.LEFT);
		assertEquals(90.0, dial.getValue(), "a step down from an off-grid max: the last point of the grid");
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(100.0, dial.getValue(), "and up again: the max");
		UserInput.key(dial, KeyKeyboard.RIGHT);
		assertEquals(100.0, dial.getValue(), "a gauge stays at its end");
	}

	// ---- events ----

	@Test
	void theCodeNeverEmits() {
		final List<Double> events = new ArrayList<>();
		final AngleSlider dial = AngleSlider.create().onChange(events::add).onChangeEnd(events::add);
		dial.setValue(45);
		dial.setRange(0, 180);
		dial.setStep(15);
		dial.setStartAngle(90);
		dial.setDirection(AngleDirection.COUNTERCLOCKWISE);
		dial.setValue(100);
		assertTrue(events.isEmpty());
		assertEquals(105.0, dial.getValue());
	}
}
