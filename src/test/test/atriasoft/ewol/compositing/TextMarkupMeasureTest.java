package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.etk.util.Dynamic;
import org.atriasoft.ewol.compositing.AlignMode;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.tools.TextDecoration;
import org.atriasoft.ewol.resource.font.FontMode;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A text with tags (bold, italic) is drawn within the size it is measured with, as a Label sizes itself: its last
 * word is never clipped.
 */
class TextMarkupMeasureTest {
	/** The font these measures are made with (its bold is drawn from its regular face), named: not the one of the configuration. */
	private static final String FONT = "FreeSherif";
	private static final int FONT_SIZE = 12;

	/** Tells where the glyphs were drawn. */
	private static final class DrawnText extends CompositingText {
		float right() {
			float right = -Float.MAX_VALUE;
			for (final Vector3f point : this.pointPositions) {
				right = Math.max(right, point.x());
			}
			return right;
		}

		float height() {
			float bottom = Float.MAX_VALUE;
			float top = -Float.MAX_VALUE;
			for (final Vector3f point : this.pointPositions) {
				bottom = Math.min(bottom, point.y());
				top = Math.max(top, point.y());
			}
			return top - bottom;
		}
	}

	/** Glyphs twice as wide in bold: the measure of a line must follow the mode of each character. */
	private static final class ModeWidths extends CompositingText {
		@Override
		public void setFontMode(final FontMode mode) {
			this.mode = mode;
		}

		@Override
		public Vector2f calculateSizeChar(final Character charcode) {
			return new Vector2f(this.mode == FontMode.BOLD ? 20 : 10, 18);
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Vector2f measure(final CompositingText text, final String markup) {
		// as Label.measure
		text.setTextAlignment(0, 0, AlignMode.LEFT);
		return text.calculateSizeDecorated(markup);
	}

	/** Draw as Label.onRegenerateDisplay does in a label of its minimum size. */
	private static DrawnText drawAtItsMeasure(final String markup) {
		final DrawnText text = new DrawnText();
		text.setFont(FONT, FONT_SIZE);
		final Vector2f size = measure(text, markup);
		text.clear();
		text.reset();
		text.setPos(new Vector2f(0, 100));
		text.setTextAlignment(0, size.x() + 4, AlignMode.LEFT);
		text.setClipping(new Vector2f(-2, 0), new Vector2f(size.x() + 4, 200));
		text.printDecorated(markup);
		final float right = text.right();
		assertTrue(right <= size.x() + 0.5f, markup + ": drawn to " + right + ", measured " + size.x());
		// one line: the textures of its glyphs (taller than the line, for the accents) in one row, a second line
		// would start a line height lower
		assertTrue(text.height() <= text.getGlyphPointer('A').sizeTexture.y() + 0.5f, markup + ": drawn on one line");
		return text;
	}

	@Test
	void aTextWithTagsIsDrawnWithinItsMeasure() {
		drawAtItsMeasure("Some <b>bold</b> words end");
		drawAtItsMeasure("<b>Bold</b> then plain words");
		drawAtItsMeasure("Plain then <i>italic words end</i>");
		drawAtItsMeasure("<font color=\"#FF0000\">red</font> and <b>bold <i>both</i></b> end");
	}

	@Test
	void aTagAddsNoSpace() {
		final CompositingText text = new CompositingText();
		text.setFont(FONT, FONT_SIZE);
		final float bold = measure(text, "<b>bold</b>").x();
		final float regular = measure(text, "bold").x();
		Assumptions.assumeTrue(bold == regular, "the font of the tests has no bold face");
		assertEquals(measure(text, "Some bold words").x(), measure(text, "Some <b>bold</b> words").x(), 0.01f);
		assertEquals(measure(text, "Ctrl+S").x(), measure(text, "<b>Ctrl</b>+S").x(), 0.01f);
	}

	@Test
	void theFitOfALineFollowsTheModeOfEachCharacter() {
		final ModeWidths text = new ModeWidths();
		text.reset();
		text.setTextAlignment(0, 45, AlignMode.LEFT);
		// the mode a bold end of the previous line left
		text.setFontMode(FontMode.BOLD);
		final TextDecoration regular = new TextDecoration(Color.BLACK, Color.NONE, FontMode.REGULAR);
		final Dynamic<Integer> stop = new Dynamic<>(0);
		final Dynamic<Integer> space = new Dynamic<>(0);
		final Dynamic<Integer> freeSpace = new Dynamic<>(0);
		assertTrue(text.extrapolateLastId("aaaa", 0, stop, space, freeSpace, Collections.nCopies(4, regular)));
		assertEquals(4, stop.value, "four regular letters of 10 px fit in 46 px");
		assertEquals(FontMode.BOLD, text.getFontMode(), "the mode is given back");
		final TextDecoration bold = new TextDecoration(Color.BLACK, Color.NONE, FontMode.BOLD);
		text.setFontMode(FontMode.REGULAR);
		text.extrapolateLastId("aaaa", 0, stop, space, freeSpace, List.of(regular, bold));
		// the last decoration goes on: the letters after the second are bold too (measured regular: all four fit)
		assertEquals(2, stop.value, "10 + 20 fits in 46 px, a third letter in bold does not");
	}
}
