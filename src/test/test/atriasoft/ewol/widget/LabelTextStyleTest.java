package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.compositing.TextEffects;
import org.atriasoft.ewol.compositing.TextEffects.Shadow;
import org.atriasoft.ewol.compositing.TextEffects.Stroke;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The keys of the text a theme gives a label: {@code letter-spacing} and {@code text-transform} count in its size, the
 * room of the effects too; a text draws one pass, one more per effect; the font and effects pass from a style to the
 * labels inside.
 */
class LabelTextStyleTest {
	private static final float DELTA = 0.01f;
	private static final String TEXT = "Hello";

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void backToTheDefaults() {
		Ewol.setUiScale(1.0f);
	}

	private static Vector2f measured(final String style) {
		final Label label = Label.create(TEXT);
		label.setStyleName(style);
		WidgetInternals.measure(label);
		return label.getMeasuredMinSize();
	}

	@Test
	void letterSpacingWidensTheText() {
		final CompositingText text = new CompositingText();
		final float plain = text.calculateSize(TEXT).x();
		text.setLetterSpacing(3.0f);
		// the room after each letter, the last one too (within a pixel: the ink of the last letter may stand past its
		// advance)
		assertEquals(plain + 3.0f * TEXT.length(), text.calculateSize(TEXT).x(), 1.0f);
		Ewol.setUiScale(1.5f);
		final CompositingText scaled = new CompositingText();
		final float plainScaled = scaled.calculateSize(TEXT).x();
		scaled.setLetterSpacing(3.0f);
		// logical pixels: times the UI scale on the screen (the letters stand on whole pixels)
		assertEquals(plainScaled + 4.5f * TEXT.length(), scaled.calculateSize(TEXT).x(), 1.0f);
	}

	@Test
	void labelSizeCountsTheSpacing() {
		ThemeManager.defineStyle("LabelTextStyleTest.plain", StyleDefinition.create().extend("Label"));
		ThemeManager.defineStyle("LabelTextStyleTest.spaced",
				StyleDefinition.create().extend("Label").set("letter-spacing", "4px"));
		final Vector2f plain = measured("LabelTextStyleTest.plain");
		final Vector2f spaced = measured("LabelTextStyleTest.spaced");
		assertEquals(plain.x() + 4.0f * TEXT.length(), spaced.x(), 1.0f);
		assertEquals(plain.y(), spaced.y(), DELTA);
	}

	@Test
	void uppercaseIsMeasured() {
		ThemeManager.defineStyle("LabelTextStyleTest.upper",
				StyleDefinition.create().extend("Label").set("text-transform", "uppercase"));
		final CompositingText text = new CompositingText();
		final float upper = text.calculateSize(TEXT.toUpperCase()).x();
		final Label label = Label.create(TEXT);
		final Label shouting = Label.create(TEXT.toUpperCase());
		label.setStyleName("LabelTextStyleTest.upper");
		WidgetInternals.measure(label);
		WidgetInternals.measure(shouting);
		assertEquals(shouting.getMeasuredMinSize().x(), label.getMeasuredMinSize().x(), DELTA);
		assertTrue(upper > text.calculateSize(TEXT).x());
	}

	@Test
	void effectsKeepRoomAroundTheText() {
		ThemeManager.defineStyle("LabelTextStyleTest.plain", StyleDefinition.create().extend("Label"));
		ThemeManager.defineStyle("LabelTextStyleTest.shadowed",
				StyleDefinition.create().extend("Label").set("text-shadow", "2px 3px 1px #000000"));
		final Vector2f plain = measured("LabelTextStyleTest.plain");
		final Vector2f shadowed = measured("LabelTextStyleTest.shadowed");
		// the same room on both sides: the blur reaches 1.5, + offset 2 across (4), + 3 down (5)
		assertEquals(plain.x() + 2 * 4, shadowed.x(), DELTA);
		assertEquals(plain.y() + 2 * 5, shadowed.y(), DELTA);
	}

	@Test
	void passesOnlyWhenAsked() {
		final CompositingText text = new CompositingText();
		assertEquals(1, text.getDrawPassCount());
		assertSame(TextEffects.NONE, text.getTextEffects());
		text.setTextEffects(new TextEffects(List.of(new Shadow(1, 1, 0, null), new Shadow(-1, -1, 0, null)),
				new Stroke(2, null)));
		assertEquals(4, text.getDrawPassCount());
		text.setTextEffects(new TextEffects(List.of(), null));
		assertEquals(1, text.getDrawPassCount());
		text.setTextEffects(null);
		assertEquals(1, text.getDrawPassCount());
	}

	@Test
	void aStyleGivesItsTextToTheLabelsInside() {
		ThemeManager.defineStyle("LabelTextStyleTest.box", StyleDefinition.create().extend("Box")
				.set("letter-spacing", "2px").set("text-shadow", "0 0 2px #000000"));
		ThemeManager.defineStyle("LabelTextStyleTest.plain", StyleDefinition.create().extend("Label"));
		final Vector2f alone = measured("LabelTextStyleTest.plain");
		final Label inside = Label.create(TEXT);
		inside.setStyleName("LabelTextStyleTest.plain");
		final Box box = new Box().content(inside);
		box.setStyleName("LabelTextStyleTest.box");
		WidgetInternals.measure(inside);
		// 2 px per letter, and 2 px of blur on each side (reaching 3)
		assertEquals(alone.x() + 2.0f * TEXT.length() + 6.0f, inside.getMeasuredMinSize().x(), 1.0f);
	}

	@Test
	void aStyleGivesItsFontSizeToTheLabelsInside() {
		ThemeManager.defineStyle("LabelTextStyleTest.big", StyleDefinition.create().extend("Box").set("font-size", 30));
		ThemeManager.defineStyle("LabelTextStyleTest.plain", StyleDefinition.create().extend("Label"));
		ThemeManager.defineStyle("LabelTextStyleTest.small",
				StyleDefinition.create().extend("Label").set("font-size", 10));
		final Vector2f alone = measured("LabelTextStyleTest.plain");
		final Label inside = Label.create(TEXT);
		inside.setStyleName("LabelTextStyleTest.plain");
		final Label own = Label.create(TEXT);
		own.setStyleName("LabelTextStyleTest.small");
		final Box box = new Box().content(Row.of(inside, own));
		box.setStyleName("LabelTextStyleTest.big");
		WidgetInternals.measure(inside);
		WidgetInternals.measure(own);
		// inherited as in CSS, the label's own size first
		assertTrue(inside.getMeasuredMinSize().y() > alone.y() * 1.5f);
		assertTrue(own.getMeasuredMinSize().y() < alone.y());
	}

	@Test
	void eitherNameOfTheOutlineWinsByItsLayer() {
		ThemeManager.defineStyle("LabelTextStyleTest.outer",
				StyleDefinition.create().extend("Box").set("-webkit-text-stroke", "5px #000000"));
		ThemeManager.defineStyle("LabelTextStyleTest.outlined",
				StyleDefinition.create().extend("Label").set("-webkit-text-stroke", "1px #000000")
						.set(StyleState.HOVER, "text-stroke", "3px #000000"));
		ThemeManager.defineStyle("LabelTextStyleTest.short",
				StyleDefinition.create().extend("Label").set("text-stroke", "2px #000000"));
		final Probe probe = new Probe();
		probe.setStyleName("LabelTextStyleTest.outlined");
		final Probe inner = new Probe();
		inner.setStyleName("LabelTextStyleTest.short");
		final Box box = new Box().content(Row.of(probe, inner));
		box.setStyleName("LabelTextStyleTest.outer");
		assertEquals(1.0f, probe.stroke().width(), DELTA);
		// the short name of the hover state wins over the long name of the base
		probe.hover = true;
		assertEquals(3.0f, probe.stroke().width(), DELTA);
		// the short name of the label wins over the long name of the box around it
		assertEquals(2.0f, inner.stroke().width(), DELTA);
	}

	@Test
	void theAtlasKeepsRoomForTheEffectsOfEveryState() {
		ThemeManager.defineStyle("LabelTextStyleTest.glow", StyleDefinition.create().extend("Label")
				.set(StyleState.HOVER, "text-shadow", "0 0 6px #FFCC00"));
		final Probe probe = new Probe();
		probe.setStyleName("LabelTextStyleTest.glow");
		// out of hover: no effect drawn, the room of the hover's glow kept
		final TextEffects room = probe.room();
		assertEquals(6.0f, room.getShadows().get(0).blur(), DELTA);
		final TextEffects glow = new TextEffects(List.of(new Shadow(0, 0, 6, null)), null);
		// (a text loads the font of the configuration when it is made)
		final CompositingText text = new CompositingText();
		text.setFont("", 0, TextEffects.NONE, room);
		final int loads = text.getFontLoadCount();
		// entering and leaving the hover loads no other atlas
		text.setTextEffects(glow, room);
		text.setTextEffects(TextEffects.NONE, room);
		assertEquals(loads, text.getFontLoadCount());
		// without the room, the glow needs another atlas
		final CompositingText bare = new CompositingText();
		final int bareLoads = bare.getFontLoadCount();
		bare.setTextEffects(glow);
		assertEquals(bareLoads + 1, bare.getFontLoadCount());
		// the font and its effects set together: one load
		final CompositingText together = new CompositingText();
		final int togetherLoads = together.getFontLoadCount();
		together.setFont("FreeMono", 0, glow, null);
		assertEquals(togetherLoads + 1, together.getFontLoadCount());
	}

	@Test
	void aGradientOfTheThemeIsMadeReadableOnABackgroundOfTheApplication() {
		ThemeManager.defineStyle("LabelTextStyleTest.pale", StyleDefinition.create().extend("Label")
				.set("text-color", "linear-gradient(to right, #FFFFFF, #F0F0F0)"));
		final Probe probe = new Probe();
		probe.setStyleName("LabelTextStyleTest.pale");
		final Box box = new Box().content(probe);
		final Gradient theme = probe.gradient();
		assertEquals(Color.WHITE, theme.getPaintStops().get(0).color());
		box.setBackground(Color.WHITE);
		for (final Gradient.Stop stop : probe.gradient().getPaintStops()) {
			assertTrue(Contrast.ratio(stop.color(), Color.WHITE) >= 4.5f, "readable: " + stop.color());
		}
	}

	/** A label that shows what it inherits, its hover state set by the test. */
	private static final class Probe extends Label {
		private boolean hover = false;

		Probe() {
			setText(TEXT);
		}

		@Override
		protected int getStyleState(final boolean disabled) {
			return super.getStyleState(disabled) | (this.hover ? StyleState.HOVER : 0);
		}

		Stroke stroke() {
			return (Stroke) getInheritedTextStyle(Theme.TEXT_STROKE_KEY, Theme.TEXT_STROKE_SHORT_KEY, false);
		}

		TextEffects room() {
			final List<TextEffects> all = new ArrayList<>();
			for (final Object shadows : getInheritedTextStyleValues(Theme.TEXT_SHADOW_KEY)) {
				@SuppressWarnings("unchecked")
				final List<Shadow> list = (List<Shadow>) shadows;
				all.add(new TextEffects(list, null));
			}
			return TextEffects.room(all);
		}

		Gradient gradient() {
			return getInheritedTextGradient();
		}
	}
}
