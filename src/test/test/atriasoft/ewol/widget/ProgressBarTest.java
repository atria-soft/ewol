package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.ProgressBar;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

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

	@Test
	void testSignalNotNull() {
		assertNotNull(progressBar.signalValue, "signalValue should not be null");
	}
}
