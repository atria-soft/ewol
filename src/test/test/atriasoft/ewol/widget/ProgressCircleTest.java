/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.ProgressSize;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.SoftwareRaster;

/** The round progress: the arc of a value, the turning arc of a wait, still when the motion is off. */
class ProgressCircleTest {
	private final AtomicLong clock = new AtomicLong(0);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		HeadlessUi.reset();
	}

	@Test
	void theArcIsTheFractionOfAFullTurnFromTheTop() {
		final ProgressCircle circle = ProgressCircle.create();
		assertEquals(0.0f, circle.getSweep());
		circle.setProgress(0.25f);
		assertEquals(90.0f, circle.getSweep(), 1e-4f);
		assertEquals(0.0f, circle.getAngle(), 1e-4f, "the arc ends at the top (90) and starts a quarter turn before it: at the right (0)");
		circle.setProgress(1.0f);
		assertEquals(360.0f, circle.getSweep(), 1e-4f);
		circle.setProgress(7.0f);
		assertEquals(1.0f, circle.getProgress(), "the value is cut to the range");
		circle.setProgress(-1.0f);
		assertEquals(0.0f, circle.getProgress());
	}

	@Test
	void theRangeGivesTheFraction() {
		final ProgressCircle circle = ProgressCircle.create().range(10, 30);
		circle.setProgress(20);
		assertEquals(0.5f, circle.getFraction(), 1e-6f);
		assertEquals(180.0f, circle.getSweep(), 1e-4f);
		assertEquals("50%", circle.getLabelText());
		circle.setLabelFormat(value -> Math.round(value) + " s");
		assertEquals("20 s", circle.getLabelText());
		circle.setRange(0, 100);
		assertEquals(20.0f, circle.getProgress());
		assertThrows(IllegalArgumentException.class, () -> circle.setRange(3, 3));
	}

	@Test
	void theValueIsInTheMiddleOnlyWhenAsked() {
		final ProgressCircle circle = ProgressCircle.create();
		assertFalse(circle.isShowValue());
		final ProgressCircle shown = ProgressCircle.create().showValue(true);
		assertTrue(shown.isShowValue());
		final ProgressCircle formatted = ProgressCircle.create().range(0, 4).showValue(value -> "<" + Math.round(value) + ">");
		formatted.setProgress(3);
		assertTrue(formatted.isShowValue());
		assertEquals("<3>", formatted.getLabelText());
	}

	@Test
	void aStillWaitIsAPartialArcAtTheTop() {
		ThemeManager.setAnimations(false);
		final ProgressCircle circle = ProgressCircle.create().indeterminate(true);
		assertTrue(circle.isIndeterminate());
		assertFalse(circle.isAnimating());
		final float theme = ThemeManager.style("ProgressCircle").number("arc-length", 0, 0.0f);
		assertEquals(theme, circle.getSweep(), 1e-4f, "the arc of a wait is the one of the theme");
		assertTrue(circle.getSweep() > 0.0f && circle.getSweep() < 360.0f);
		assertEquals(90.0f - circle.getSweep(), circle.getAngle(), 1e-4f, "it ends at the top");
		this.clock.set(333L * 1_000_000L);
		assertEquals(90.0f - circle.getSweep(), circle.getAngle(), 1e-4f, "the clock moves nothing while the motion is off");
	}

	@Test
	void aWaitTurnsWhileShownAndAnimated() {
		final ProgressCircle circle = ProgressCircle.create().indeterminate(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Circle").size(300, 200)
				.content(Column.of(circle, Button.create("Other"))));
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(this.clock::get);
		ui.frame();
		ui.frame();
		assertTrue(circle.isAnimating());
		final float start = circle.getAngle();
		this.clock.set(250L * 1_000_000L);
		assertEquals(start - 90.0f, circle.getAngle(), 1e-3f, "a quarter of the period (1000 ms): a quarter turn clockwise");
		this.clock.set(1000L * 1_000_000L);
		assertEquals(start, circle.getAngle(), 1e-3f, "a whole period: back where it was");
		circle.setIndeterminate(false);
		ui.frame();
		ui.frame();
		assertFalse(circle.isAnimating(), "a value has no timer");
		ThemeManager.setAnimations(false);
		circle.setIndeterminate(true);
		ui.frame();
		assertFalse(circle.isAnimating(), "the motion is off: no timer");
		ui.checkLayout();
	}

	@Test
	void theSizesAreStylesOfTheTheme() {
		final ProgressCircle circle = ProgressCircle.create().size(ProgressSize.LARGE);
		assertEquals("ProgressCircle.large", circle.getStyleName());
		circle.setProgressSize(ProgressSize.SMALL);
		assertEquals("ProgressCircle.small", circle.getStyleName());
		circle.setProgressSize(null);
		assertEquals("ProgressCircle", circle.getStyleName());
		final float small = ThemeManager.style("ProgressCircle.small").number("size", 0, 0.0f);
		final float medium = ThemeManager.style("ProgressCircle").number("size", 0, 0.0f);
		final float large = ThemeManager.style("ProgressCircle.large").number("size", 0, 0.0f);
		assertTrue(small < medium && medium < large, small + " < " + medium + " < " + large);
	}

	@Test
	void theSizeAndTheStyleOfTheApplicationDoNotOverwriteEachOther() {
		ThemeManager.defineStyle("Upload", StyleDefinition.create().extend("ProgressCircle"));
		ThemeManager.defineStyle("Upload.large", StyleDefinition.create().extend("ProgressCircle.large"));
		try {
			assertEquals("Upload.large", ProgressCircle.create().style("Upload").size(ProgressSize.LARGE).getStyleName());
			final ProgressCircle circle = ProgressCircle.create().size(ProgressSize.LARGE).style("Upload");
			assertEquals("Upload.large", circle.getStyleName(), "the same whatever the order");
			circle.setProgressSize(ProgressSize.SMALL);
			assertEquals("ProgressCircle.small", circle.getStyleName(), "no 'Upload.small': the one of the widget");
			circle.setProgressSize(ProgressSize.MEDIUM);
			assertEquals("Upload", circle.getStyleName());
		} finally {
			ThemeManager.removeStyle("Upload");
			ThemeManager.removeStyle("Upload.large");
		}
	}

	@Test
	void theFontSizeOfTheValueIsTenInTheTheme() {
		assertEquals(10.0f, ThemeManager.style("ProgressCircle").number("font-size", 0, 0.0f));
		assertEquals(9.0f, ThemeManager.style("ProgressCircle.small").number("font-size", 0, 0.0f));
		assertEquals(16.0f, ThemeManager.style("ProgressCircle.large").number("font-size", 0, 0.0f));
	}

	/** The ring drawn in a square of 40: whether a point of the row through the center, on a side, has a color. */
	private static boolean sideHas(final SoftwareRaster raster, final boolean right, final Color color) {
		for (int offset = 8; offset < 20; offset++) {
			final float x = right ? 20.0f + offset + 0.5f : 20.0f - offset - 0.5f;
			if (color.equals(raster.colorAt(x, 20.0f))) {
				return true;
			}
		}
		return false;
	}

	@Test
	void theArcAndTheTrackAreDrawnFromTheTheme() {
		final Color arc = ThemeManager.style("ProgressCircle").color("arc-color", 0);
		final Color track = ThemeManager.style("ProgressCircle").color("track-color", 0);
		assertNotEquals(arc, track);
		final ProgressCircle circle = ProgressCircle.create().progress(0.25f);
		WidgetInternals.setSize(circle, new Vector2f(40, 40));
		circle.requestRedraw();
		WidgetInternals.systemRegenerateDisplay(circle);
		final SoftwareRaster raster = SoftwareRaster.of(circle, ProgressCircle.class, "drawing");
		assertTrue(sideHas(raster, true, arc), "a quarter turn from the top reaches the right");
		assertFalse(sideHas(raster, false, arc), "and not the left");
		assertTrue(sideHas(raster, false, track), "the track is the whole ring");
	}
}
