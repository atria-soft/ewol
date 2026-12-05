package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.ProgressBar;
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
}
