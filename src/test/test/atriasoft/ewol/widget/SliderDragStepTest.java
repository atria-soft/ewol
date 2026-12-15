/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A key or wheel step during a drag of a slider leaves the end of the change to the release of the pointer. */
class SliderDragStepTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private static Vector2f at(final Slider slider, final float fraction) {
		return new Vector2f(slider.getOrigin().x() + slider.getSize().x() * fraction, slider.getOrigin().y() + slider.getSize().y() / 2.0f);
	}

	@Test
	void aStepDuringADragDoesNotEndTheChangeTheReleaseDoes() {
		final Slider slider = Slider.create().range(0, 100).step(1).stretch();
		final List<Double> ends = new ArrayList<>();
		slider.onChangeEnd(ends::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Slider").size(400, 200).content(Column.of(slider)));
		slider.requestFocus();
		ui.frame();
		ui.pointerDown(at(slider, 0.25f));
		assertTrue(slider.isDragging());
		ui.press("right");
		assertTrue(ends.isEmpty(), "a step during the drag ends nothing: the pointer is still down");
		ui.pointerDrag(at(slider, 0.75f));
		ui.pointerUp(at(slider, 0.75f));
		assertEquals(1, ends.size(), "one end for the whole gesture, at the release");
		assertEquals(slider.getValue(), ends.get(0), 0.001);
	}

	@Test
	void aStepOutsideADragStillEndsAtOnce() {
		final Slider slider = Slider.create().range(0, 100).step(1).stretch();
		final List<Double> ends = new ArrayList<>();
		slider.onChangeEnd(ends::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Slider").size(400, 200).content(Column.of(slider)));
		slider.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(1, ends.size());
	}
}
