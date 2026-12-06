package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Configs;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The room a label keeps above its lines for the accents of the capitals: at least 3 logical px, more when a large
 * font needs it (the ring of the capital A rises above the em box of the line).
 */
class LabelAccentRoomTest {
	private static final float DELTA = 0.01f;
	private static final String TEXT = "Hello";

	/** A text whose font is gone: the label never has a rise to make room for. */
	private static final class NoFontText extends CompositingText {
		NoFontText() {
			this.font = null;
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** The font of the configuration before the test: the tests after this one measure with it. */
	private String fontName;
	private int fontSize;

	@BeforeEach
	void keepTheDefaults() {
		this.fontName = Configs.getConfigFonts().getName();
		this.fontSize = Configs.getConfigFonts().getSize();
	}

	@AfterEach
	void backToTheDefaults() {
		Ewol.setUiScale(1.0f);
		Configs.getConfigFonts().set(this.fontName, this.fontSize);
	}

	private static CompositingText textIn(final String font, final int size) {
		Configs.getConfigFonts().set(font, size);
		final CompositingText text = new CompositingText();
		text.setFont(font, size);
		return text;
	}

	/** The rise of the accents above the line, as the label measures it. */
	private static float rise(final String font, final int size) {
		return textIn(font, size).calculateAccentRise();
	}

	/** The room above the lines of a label: its height, less the text, less the 3 logical px under the lines. */
	private static float room(final String font, final int size) {
		final CompositingText text = textIn(font, size);
		final Label label = Label.create(TEXT).fontSize(size);
		WidgetInternals.measure(label);
		final float lines = text.calculateSizeDecorated(TEXT).y();
		return label.getMeasuredMinSize().y() - lines - 3.0f * Ewol.getUiScale();
	}

	@Test
	void theRiseOfTheAccentsGrowsWithTheFont() {
		final float small = rise("FreeSans", 12);
		final float medium = rise("FreeSans", 40);
		final float large = rise("FreeSans", 80);
		assertTrue(small > 0.0f, "the ring of the A is over the line: " + small);
		assertTrue(medium > small, "a larger font rises higher: " + small + " then " + medium);
		assertTrue(large > medium, "and higher again: " + medium + " then " + large);
		assertTrue(rise("FreeSherif", 40) > rise("FreeSherif", 12));
	}

	@Test
	void theRiseFollowsTheUiScaleLikeTheFont() {
		final float one = rise("FreeSans", 40);
		Ewol.setUiScale(2.0f);
		// the glyphs are made at twice the size: whole pixels, a few of rounding
		assertEquals(2.0f * one, rise("FreeSans", 40), 2.0f, "twice as high at the scale 2");
		Ewol.setUiScale(1.0f);
		assertEquals(one, rise("FreeSans", 40), DELTA, "back to the same rise");
	}

	@Test
	void aFontWithNoAccentOverTheLineAndAMissingFontHaveNoRise() {
		// the capitals of the mono font stay in the line
		assertEquals(0.0f, rise("FreeMono", 40), DELTA);
		assertEquals(0.0f, new NoFontText().calculateAccentRise(), DELTA, "no font, no rise");
	}

	@Test
	void theRoomIsAtLeastThreeLogicalPixelsAndGrowsWithTheFont() {
		assertEquals(3.0f, room("FreeSans", 12), DELTA, "a small font: the 3 px, its rise is not over them");
		final float large = room("FreeSans", 40);
		assertEquals(Math.ceil(rise("FreeSans", 40)), large, DELTA, "a large font: the whole rise, in whole pixels");
		assertTrue(large > 3.0f, "more than the 3 px: " + large);
		assertTrue(room("FreeSans", 80) > large, "and more with the font");
	}

	@Test
	void theRoomFollowsTheUiScale() {
		Ewol.setUiScale(2.0f);
		assertEquals(6.0f, room("FreeSans", 12), DELTA, "the 3 logical px are 6 px at the scale 2");
		final float large = room("FreeSans", 40);
		assertEquals(Math.ceil(rise("FreeSans", 40)), large, DELTA, "a large font: its rise at this scale");
		assertTrue(large > 6.0f, "more than the 6 px: " + large);
		Ewol.setUiScale(1.5f);
		assertEquals(4.5f, room("FreeMono", 20), DELTA, "a font with nothing over the line falls back to the 3 px");
	}

	@Test
	void aFontWithNoRiseKeepsTheThreeLogicalPixels() {
		assertEquals(3.0f, room("FreeMono", 40), DELTA, "no rise: the minimum, whatever the size");
		Ewol.setUiScale(2.0f);
		assertEquals(6.0f, room("FreeMono", 40), DELTA, "scaled with the UI");
	}
}
