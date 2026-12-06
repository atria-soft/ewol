package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ProgressLabel;
import org.atriasoft.ewol.widget.ProgressSize;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.SoftwareRaster;

class ProgressBarTest {

	private ProgressBar progressBar;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		progressBar = new ProgressBar();
	}

	@Test
	void testDefaultValues() {
		assertEquals(0.0f, progressBar.getProgress(), 0.001f, "Default value should be 0");
	}

	@Test
	void testSetValue() {
		progressBar.setProgress(0.5f);
		assertEquals(0.5f, progressBar.getProgress(), 0.001f, "Value should be 0.5");
	}

	@Test
	void testValueClamping() {
		progressBar.setProgress(1.5f);
		assertEquals(1.0f, progressBar.getProgress(), 0.001f, "Value should be clamped to 1.0");

		progressBar.setProgress(-0.5f);
		assertEquals(0.0f, progressBar.getProgress(), 0.001f, "Value should be clamped to 0.0");
	}

	@Test
	void testSetProgress() {
		progressBar.setProgress(0.75f);
		assertEquals(0.75f, progressBar.getProgress(), 0.001f, "Value should be 0.75");
	}

	@Test
	void testProgressClampingAbove() {
		progressBar.setProgress(1.5f);
		assertEquals(1.0f, progressBar.getProgress(), 0.001f, "Value should be clamped to 1.0");
	}

	@Test
	void testColorProperties() {
		progressBar.setFillColor(Color.BLUE);
		assertEquals(Color.BLUE, progressBar.getFillColor(), "Color on should be BLUE");

		progressBar.setTrackColor(Color.RED);
		assertEquals(Color.RED, progressBar.getTrackColor(), "Color off should be RED");
	}

	/** The bar drawn at a size, its painter read back without OpenGL. */
	private static SoftwareRaster drawn(final ProgressBar bar) {
		WidgetInternals.setSize(bar, new Vector2f(200, 30));
		bar.requestRedraw();
		WidgetInternals.systemRegenerateDisplay(bar);
		return SoftwareRaster.of(bar, ProgressBar.class, "vectorialDraw");
	}

	@Test
	void theFrameOfTheApplicationShowsOverTheFill() {
		// the bar is inside a padding of 5: (5, 5) to (195, 25); its frame is a band of 1 px inside it
		final ProgressBar bar = new ProgressBar().fillColor(Color.BLUE).trackColor(Color.RED).borderColor(Color.GREEN);
		bar.setProgress(1.0f);
		final SoftwareRaster full = drawn(bar);
		assertEquals(Color.BLUE, full.colorAt(100, 15), "the fill");
		assertEquals(Color.GREEN, full.colorAt(100, 5.5f), "the bottom of the frame, over the fill");
		assertEquals(Color.GREEN, full.colorAt(100, 24.5f), "the top of the frame, over the fill");
		assertEquals(Color.GREEN, full.colorAt(5.5f, 15), "the left of the frame, over the fill");
		assertEquals(Color.GREEN, full.colorAt(194.5f, 15), "the right of the frame, over the fill");
		bar.setProgress(0.0f);
		final SoftwareRaster empty = drawn(bar);
		assertEquals(Color.RED, empty.colorAt(100, 15), "the track");
		assertEquals(Color.GREEN, empty.colorAt(100, 5.5f), "the frame over the track");
	}

	@Test
	void anEmptyBarOfTheDefaultHeightShowsTheTrackOfASlider() {
		// the least height (12) gives a bar of 8 px, centered: from 2 to 10, not a hairline
		final ProgressBar bar = new ProgressBar();
		final Color sliderTrack = ThemeManager.style("Slider").color("track-color", 0);
		assertEquals(sliderTrack, bar.getTrackColor(), "the track is the one of a Slider");
		WidgetInternals.setSize(bar, new Vector2f(200, 12));
		bar.requestRedraw();
		WidgetInternals.systemRegenerateDisplay(bar);
		final SoftwareRaster empty = SoftwareRaster.of(bar, ProgressBar.class, "vectorialDraw");
		assertEquals(sliderTrack, empty.colorAt(100, 2.5f), "the bottom of the bar");
		assertEquals(sliderTrack, empty.colorAt(100, 6.0f), "the middle of the bar");
		assertEquals(sliderTrack, empty.colorAt(100, 9.5f), "the top of the bar");
		assertNotEquals(sliderTrack, empty.colorAt(100, 1.0f), "under the bar");
	}

	// ---- the range, the indeterminate bar, the label, the sizes (new; the tests above are the old behaviour) ----

	private final AtomicLong clock = new AtomicLong(0);

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		HeadlessUi.reset();
	}

	/** Whether any pixel of a row of the bar has a color. */
	private static boolean rowHas(final SoftwareRaster raster, final float y, final Color color) {
		for (int x = 6; x < 194; x++) {
			if (color.equals(raster.colorAt(x + 0.5f, y))) {
				return true;
			}
		}
		return false;
	}

	@Test
	void theRangeSetsTheValueAndTheFraction() {
		final ProgressBar bar = new ProgressBar().range(0, 200);
		bar.setProgress(50);
		assertEquals(0.25f, bar.getFraction(), 1e-6f);
		assertEquals("25%", bar.getLabelText());
		bar.setProgress(500);
		assertEquals(200.0f, bar.getProgress(), "the value is cut to the range");
		bar.setRange(100, 300);
		assertEquals(200.0f, bar.getProgress());
		assertEquals(0.5f, bar.getFraction(), 1e-6f);
		bar.setRange(300, 400);
		assertEquals(300.0f, bar.getProgress(), "a range that leaves the value out brings it in");
		assertThrows(IllegalArgumentException.class, () -> bar.setRange(5, 5));
	}

	@Test
	void theDefaultRangeKeepsTheOldBehaviour() {
		final ProgressBar bar = new ProgressBar();
		assertEquals(0.0f, bar.getMin());
		assertEquals(1.0f, bar.getMax());
		assertFalse(bar.isIndeterminate());
		assertEquals(ProgressLabel.NONE, bar.getLabel());
		assertEquals(ProgressSize.MEDIUM, bar.getProgressSize());
		bar.setProgress(0.4f);
		assertEquals("40%", bar.getLabelText());
	}

	@Test
	void theLabelTextIsAPercentageOrTheFormatter() {
		final ProgressBar bar = new ProgressBar().range(0, 10).label(ProgressLabel.INSIDE);
		bar.setProgress(3);
		assertEquals("30%", bar.getLabelText());
		bar.setLabelFormat(value -> Math.round(value) + " of 10");
		assertEquals("3 of 10", bar.getLabelText());
		final ProgressBar fluent = new ProgressBar().range(0, 10).label(ProgressLabel.BESIDE, value -> "<" + value + ">");
		fluent.setProgress(2);
		assertEquals("<2.0>", fluent.getLabelText());
		assertEquals(ProgressLabel.BESIDE, fluent.getLabel());
	}

	@Test
	void aLabelBesideTheBarTakesRoomFromTheTrack() {
		final ProgressBar plain = new ProgressBar().fillColor(Color.BLUE).trackColor(Color.RED).borderColor(Color.NONE);
		final SoftwareRaster full = drawn(plain);
		assertEquals(Color.RED, full.colorAt(185, 15), "the track goes to the right padding");
		final ProgressBar beside = new ProgressBar().fillColor(Color.BLUE).trackColor(Color.RED).borderColor(Color.NONE)
				.label(ProgressLabel.BESIDE);
		final SoftwareRaster narrow = drawn(beside);
		assertNotEquals(Color.RED, narrow.colorAt(185, 15), "the room of the value is not the track");
		assertEquals(Color.RED, narrow.colorAt(20, 15), "the track is at the left");
		final ProgressBar inside = new ProgressBar().fillColor(Color.BLUE).trackColor(Color.RED).borderColor(Color.NONE)
				.label(ProgressLabel.INSIDE);
		assertEquals(Color.RED, drawn(inside).colorAt(185, 15), "inside the bar, the track is whole");
	}

	@Test
	void aStillIndeterminateBarIsAPatternAndNeverAValue() {
		ThemeManager.setAnimations(false);
		final ProgressBar bar = new ProgressBar().fillColor(Color.BLUE).trackColor(Color.RED).borderColor(Color.NONE);
		bar.setIndeterminate(true);
		assertFalse(bar.isAnimating(), "no motion, no timer");
		assertEquals(0.0f, bar.getStripePosition());
		final SoftwareRaster raster = drawn(bar);
		assertTrue(rowHas(raster, 15, Color.BLUE), "the dashes");
		assertTrue(rowHas(raster, 15, Color.RED), "and the track between them");
		assertEquals(Color.BLUE, raster.colorAt(10, 15), "a dash at the start");
		// the value does not change it
		bar.setProgress(0.5f);
		assertTrue(raster.drawsTheSameAs(drawn(bar)));
	}

	@Test
	void anIndeterminateBarSlidesWhileShownAndAnimated() {
		final ProgressBar bar = new ProgressBar().indeterminate(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Bar").size(300, 200)
				.content(Column.of(bar, Button.create("Other"))));
		assertFalse(bar.isAnimating(), "the animations are off");
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(this.clock::get);
		ui.frame();
		ui.frame();
		assertTrue(bar.isAnimating());
		assertEquals(0.0f, bar.getStripePosition(), 1e-6f);
		this.clock.set(1400L * 1_000_000L);
		assertEquals(1.0f, bar.getStripePosition(), 1e-6f, "one crossing takes a period (stripe-period): the other end");
		this.clock.set(2800L * 1_000_000L);
		assertEquals(0.0f, bar.getStripePosition(), 1e-6f, "there and back is two periods: back at the start");
		bar.setIndeterminate(false);
		ui.frame();
		ui.frame();
		assertFalse(bar.isAnimating(), "a determinate bar has no timer");
		ThemeManager.setAnimations(false);
		bar.setIndeterminate(true);
		ui.frame();
		assertFalse(bar.isAnimating(), "motion off: no timer, a still pattern");
		ui.checkLayout();
	}

	@Test
	void theSizesAreStylesOfTheTheme() {
		final ProgressBar bar = new ProgressBar().size(ProgressSize.SMALL);
		assertEquals("ProgressBar.small", bar.getStyleName());
		assertEquals(ProgressSize.SMALL, bar.getProgressSize());
		bar.setProgressSize(ProgressSize.LARGE);
		assertEquals("ProgressBar.large", bar.getStyleName());
		bar.setProgressSize(ProgressSize.MEDIUM);
		assertEquals("ProgressBar", bar.getStyleName());
		final float small = ThemeManager.style("ProgressBar.small").number("bar-height", 0, 0.0f);
		final float medium = ThemeManager.style("ProgressBar").number("bar-height", 0, 0.0f);
		final float large = ThemeManager.style("ProgressBar.large").number("bar-height", 0, 0.0f);
		assertTrue(small < medium && medium < large, small + " < " + medium + " < " + large);
	}

	@Test
	void theSizeAndTheStyleOfTheApplicationDoNotOverwriteEachOther() {
		ThemeManager.defineStyle("UploadBar", StyleDefinition.create().extend("ProgressBar").set("fill-color", Color.GREEN));
		ThemeManager.defineStyle("UploadBar.large", StyleDefinition.create().extend("ProgressBar.large").set("fill-color", Color.GREEN));
		try {
			final ProgressBar bar = new ProgressBar().style("UploadBar").size(ProgressSize.LARGE);
			assertEquals("UploadBar.large", bar.getStyleName(), "the style of the application, at the size");
			final ProgressBar other = new ProgressBar().size(ProgressSize.LARGE).style("UploadBar");
			assertEquals("UploadBar.large", other.getStyleName(), "the same whatever the order");
			other.setProgressSize(ProgressSize.SMALL);
			assertEquals("ProgressBar.small", other.getStyleName(), "no 'UploadBar.small': the one of the widget");
			other.setProgressSize(ProgressSize.MEDIUM);
			assertEquals("UploadBar", other.getStyleName());
		} finally {
			ThemeManager.removeStyle("UploadBar");
			ThemeManager.removeStyle("UploadBar.large");
		}
	}

	@Test
	void aLabelReservesTheHeightOfItsText() {
		final ProgressBar plain = new ProgressBar();
		final ProgressBar inside = new ProgressBar().label(ProgressLabel.INSIDE);
		final ProgressBar beside = new ProgressBar().label(ProgressLabel.BESIDE);
		WidgetInternals.measure(plain);
		WidgetInternals.measure(inside);
		WidgetInternals.measure(beside);
		final float plainHeight = plain.getMeasuredMinSize().y();
		assertTrue(inside.getMeasuredMinSize().y() > plainHeight,
				"the text inside the bar is higher than the least bar: " + inside.getMeasuredMinSize().y() + " > " + plainHeight);
		assertTrue(beside.getMeasuredMinSize().y() >= plainHeight);
		final ProgressBar large = new ProgressBar().label(ProgressLabel.INSIDE).size(ProgressSize.LARGE);
		WidgetInternals.measure(large);
		assertTrue(large.getMeasuredMinSize().y() >= plainHeight, "a large bar holds its text");
	}

	/** The color of the text the bar wrote at its last draw (the field of the painter). */
	private static Color textColor(final ProgressBar bar) {
		try {
			final Field field = TextBase.class.getDeclaredField("color");
			field.setAccessible(true);
			return (Color) field.get(textPainter(bar));
		} catch (final ReflectiveOperationException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static CompositingText textPainter(final ProgressBar bar) throws ReflectiveOperationException {
		final Field field = ProgressBar.class.getDeclaredField("textDraw");
		field.setAccessible(true);
		return (CompositingText) field.get(bar);
	}

	@Test
	void aBarThinnerThanItsTextWritesItInTheOutsideColor() {
		ThemeManager.defineStyle("TextBar", StyleDefinition.create().extend("ProgressBar").set("label-color", Color.RED)
				.set("label-fill-color", Color.GREEN).set("bar-height", 30.0f));
		ThemeManager.defineStyle("ThinTextBar", StyleDefinition.create().extend("ProgressBar").set("label-color", Color.RED)
				.set("label-fill-color", Color.GREEN));
		try {
			final ProgressBar thick = new ProgressBar().style("TextBar").label(ProgressLabel.INSIDE);
			thick.setProgress(1.0f);
			WidgetInternals.setSize(thick, new Vector2f(200, 40));
			thick.requestRedraw();
			WidgetInternals.systemRegenerateDisplay(thick);
			assertEquals(Color.GREEN, textColor(thick), "a bar that holds its text: the color made for the fill");
			final ProgressBar thin = new ProgressBar().style("ThinTextBar").label(ProgressLabel.INSIDE);
			thin.setProgress(1.0f);
			// the layout forced the least height of a bar without label: the text does not fit in the bar
			WidgetInternals.setSize(thin, new Vector2f(200, 12));
			thin.requestRedraw();
			WidgetInternals.systemRegenerateDisplay(thin);
			assertEquals(Color.RED, textColor(thin), "a bar thinner than its text: the color of the text outside");
		} finally {
			ThemeManager.removeStyle("TextBar");
			ThemeManager.removeStyle("ThinTextBar");
		}
	}

	@Test
	void theLabelPaddingAndTheDashLengthComeFromTheTheme() {
		assertEquals(4.0f, ThemeManager.style("ProgressBar").number("label-padding", 0, 0.0f));
		assertEquals(8.0f, ThemeManager.style("ProgressBar").number("dash-length", 0, 0.0f));
		ThemeManager.defineStyle("WideDash", StyleDefinition.create().extend("ProgressBar").set("dash-length", 60.0f)
				.set("fill-color", Color.BLUE).set("track-color", Color.RED).set("border-color", Color.NONE));
		try {
			final ProgressBar bar = new ProgressBar().style("WideDash");
			bar.setIndeterminate(true);
			final SoftwareRaster raster = drawn(bar);
			// dashes of 60 then a gap of 30: the first dash covers x = 20, the gap x = 80
			assertEquals(Color.BLUE, raster.colorAt(20, 15), "a dash");
			assertEquals(Color.RED, raster.colorAt(80, 15), "the gap, after a dash of 60 px (not 8)");
		} finally {
			ThemeManager.removeStyle("WideDash");
		}
	}

	@Test
	void aLargerBarIsThickerOnTheRaster() {
		final ProgressBar small = new ProgressBar().trackColor(Color.RED).borderColor(Color.NONE).size(ProgressSize.SMALL);
		final ProgressBar large = new ProgressBar().trackColor(Color.RED).borderColor(Color.NONE).size(ProgressSize.LARGE);
		for (final ProgressBar bar : new ProgressBar[] { small, large }) {
			WidgetInternals.setSize(bar, new Vector2f(200, 18));
			bar.requestRedraw();
			WidgetInternals.systemRegenerateDisplay(bar);
		}
		final SoftwareRaster thin = SoftwareRaster.of(small, ProgressBar.class, "vectorialDraw");
		final SoftwareRaster thick = SoftwareRaster.of(large, ProgressBar.class, "vectorialDraw");
		assertEquals(Color.RED, thin.colorAt(100, 9), "the middle of the thin bar");
		assertNotEquals(Color.RED, thin.colorAt(100, 15), "above the thin bar (8 px, from 5 to 13)");
		assertEquals(Color.RED, thick.colorAt(100, 15), "the thick bar (16 px, from 1 to 17) reaches it");
	}
}
