package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** The text of a label is plain: tags show as they are; markup goes through its own setter. */
class LabelPlainTextTest {
	private static final String TAGGED = "<b>a</b>";

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Vector2f minSizeOf(final Label label) {
		WidgetInternals.measure(label);
		return label.getMeasuredMinSize();
	}

	@Test
	void setTextIsPlainAndMarkupIsMarkup() {
		final Label plain = Label.create("x").text(TAGGED);
		assertEquals(TAGGED, plain.getText());
		assertFalse(plain.isMarkup());
		final Label markup = Label.create("x").markup(TAGGED);
		assertEquals(TAGGED, markup.getText());
		assertTrue(markup.isMarkup());
		// back to plain text
		markup.setText(TAGGED);
		assertFalse(markup.isMarkup());
	}

	@Test
	void aPlainTextMeasuresAsItsEscapedMarkup() {
		final Vector2f plain = minSizeOf(Label.create("x").text(TAGGED));
		final Vector2f escaped = minSizeOf(Label.create("x").markup(TextBase.escapeMarkup(TAGGED)));
		assertEquals(escaped.x(), plain.x(), 0.01f);
		assertEquals(escaped.y(), plain.y(), 0.01f);
		final Vector2f bold = minSizeOf(Label.create("x").markup(TAGGED));
		assertTrue(bold.x() < plain.x(), "the tags of the markup take no room, the ones of the plain text do");
	}
}
