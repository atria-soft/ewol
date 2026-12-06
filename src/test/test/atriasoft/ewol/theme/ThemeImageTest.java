package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.compositing.BackgroundImage;
import org.atriasoft.ewol.compositing.BackgroundImage.SizeKind;
import org.atriasoft.ewol.compositing.BorderImage;
import org.atriasoft.ewol.compositing.BorderImage.Repeat;
import org.atriasoft.ewol.internal.Uris;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import test.atriasoft.ewol.EwolTestContext;

/**
 * A theme gives a box images in the syntax of CSS: a frame cut in nine ({@code border-image}), a background image
 * ({@code background-*}), their sampling ({@code image-rendering}), and its own icons; a bad value is logged and dropped.
 */
class ThemeImageTest {
	private static final float EPSILON = 1e-4f;
	private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
	private Logger logger;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void attach() {
		this.logger = (Logger) LoggerFactory.getLogger(Theme.class);
		this.appender.start();
		this.logger.addAppender(this.appender);
	}

	@AfterEach
	void detach() {
		this.logger.detachAppender(this.appender);
		this.appender.stop();
	}

	/** The value of a key of a style whose JSON value is given as is. */
	private static Object value(final String key, final String json) {
		return Theme.parse("""
				{ "styles": { "S": { "%s": %s } } }
				""".formatted(key, json)).style("S").get(key, StyleState.NORMAL);
	}

	/** Uri has no equals: the same text. */
	private static void assertSameUri(final Uri expected, final Uri actual) {
		assertEquals(expected.toString(), actual.toString());
	}

	private boolean logged(final String part) {
		return this.appender.list.stream()
				.anyMatch(event -> event.getLevel() == Level.ERROR && event.getFormattedMessage().contains(part));
	}

	@Test
	void borderImageShorthand() {
		final BorderImage image = (BorderImage) value("border-image", "\"url(frame.png) 24 fill / 12px round stretch\"");
		assertSameUri(Uri.valueOf("frame.png"), image.source());
		assertEquals(new Insets(24), image.slice());
		assertTrue(image.fillsMiddle());
		assertEquals(new Insets(12), image.width());
		assertEquals(Repeat.ROUND, image.repeatX());
		assertEquals(Repeat.STRETCH, image.repeatY());
		assertTrue(image.isDrawn());
	}

	@Test
	void borderImageDefaults() {
		// no width: the slice; no repeat: stretch; no fill: an empty middle; four slices in the order of CSS
		final BorderImage image = (BorderImage) value("border-image", "\"url('DATA:/frame.png') 1 2 3 4\"");
		assertEquals(new Insets(1, 2, 3, 4), image.slice());
		assertEquals(new Insets(1, 2, 3, 4), image.widthOrSlice());
		assertFalse(image.fillsMiddle());
		assertEquals(Repeat.STRETCH, image.repeatXOrStretch());
		// auto: the slice of that side
		final BorderImage auto = (BorderImage) value("border-image", "\"url(f.png) 10 / auto 6\"");
		assertEquals(new Insets(10, 6, 10, 6), auto.widthOrSlice());
	}

	@Test
	void borderImageLonghandsWinOverTheShorthand() {
		final Theme theme = Theme.parse("""
				{ "styles": { "S": { "border-image": "url(a.png) 8 / 8", "border-image-slice": "12 fill",
				  "border-image-repeat": "repeat", "border-image-source": "url(b.png)" } } }
				""");
		final BorderImage merged = BorderImage.cascade(theme.style("S").layers(StyleState.NORMAL));
		assertSameUri(Uri.valueOf("b.png"), merged.source());
		assertEquals(new Insets(12), merged.slice());
		assertTrue(merged.fillsMiddle());
		assertEquals(new Insets(8), merged.width());
		assertEquals(Repeat.REPEAT, merged.repeatX());
		assertEquals(Repeat.REPEAT, merged.repeatY());
	}

	@Test
	void borderImageCascadesLayerByLayer() {
		final Style style = Theme.parse("""
				{ "styles": { "S": { "border-image-source": "url(a.png)", "border-image-slice": "8",
				  "border-image-repeat": "round",
				  "states": { "hover": { "border-image": "none" },
				              "pressed": { "border-image-source": "url(c.png)" },
				              "focused": { "border-image": "url(f.png) 4" } } } } }
				""").style("S");
		final BorderImage normal = BorderImage.cascade(style.layers(StyleState.NORMAL));
		assertTrue(normal.isDrawn());
		assertSameUri(Uri.valueOf("a.png"), normal.source());
		// the shorthand of a state beats the longhands of the base: no frame on hover
		assertFalse(BorderImage.cascade(style.layers(StyleState.HOVER)).isDrawn());
		// a longhand of a state changes only its field
		final BorderImage pressed = BorderImage.cascade(style.layers(StyleState.PRESSED));
		assertSameUri(Uri.valueOf("c.png"), pressed.source());
		assertEquals(new Insets(8), pressed.slice());
		assertEquals(Repeat.ROUND, pressed.repeatX());
		// a shorthand resets the longhands below it (the repeat goes back to its default)
		final BorderImage focused = BorderImage.cascade(style.layers(StyleState.FOCUSED));
		assertSameUri(Uri.valueOf("f.png"), focused.source());
		assertEquals(new Insets(4), focused.slice());
		assertEquals(Repeat.STRETCH, focused.repeatXOrStretch());
		// the stronger state comes last: pressed over focused changes only the source of f.png's frame
		final BorderImage both = BorderImage.cascade(style.layers(StyleState.PRESSED | StyleState.FOCUSED));
		assertSameUri(Uri.valueOf("c.png"), both.source());
		assertEquals(new Insets(4), both.slice());
		// hover is stronger than focused: none wins
		assertFalse(BorderImage.cascade(style.layers(StyleState.HOVER | StyleState.FOCUSED)).isDrawn());
	}

	@Test
	void aBorderImageNeedsASlice() {
		// no default slice of 100% as in CSS: a source alone draws no frame
		final Theme theme = Theme.parse("""
				{ "styles": { "S": { "border-image-source": "url(a.png)" } } }
				""");
		assertFalse(BorderImage.cascade(theme.style("S").layers(StyleState.NORMAL)).isDrawn());
	}

	@Test
	void imageValuesCompareTheirUriByText() {
		assertTrue(Uris.same(Uri.valueOf("a.png"), Uri.valueOf("a.png")));
		assertFalse(Uris.same(Uri.valueOf("a.png"), Uri.valueOf("b.png")));
		assertFalse(Uris.same(Uri.valueOf("a.png"), null));
		assertTrue(Uris.same(null, null));
		assertEquals(value("border-image", "\"url(a.png) 8\""), value("border-image", "\"url(a.png) 8\""));
		assertEquals(value("border-image", "\"url(a.png) 8\"").hashCode(),
				value("border-image", "\"url(a.png) 8\"").hashCode());
		assertEquals(value("background-image", "\"url(a.png)\""), value("background-image", "\"url(a.png)\""));
	}

	@Test
	void borderImageNoneIsNotDrawn() {
		final BorderImage none = (BorderImage) value("border-image", "\"none\"");
		assertFalse(none.isDrawn());
		// none on top clears an image below
		final BorderImage image = (BorderImage) value("border-image", "\"url(a.png) 8\"");
		assertFalse(image.over(none).isDrawn());
	}

	@Test
	void brokenBorderImagesAreLoggedAndDropped() {
		assertNull(value("border-image", "\"url(a.png)\""));
		assertTrue(logged("no slice"));
		assertNull(value("border-image", "\"24\""));
		assertTrue(logged("no url"));
		assertNull(value("border-image", "\"url(a.png) 10%\""));
		assertTrue(logged("percentage"));
		assertNull(value("border-image", "\"url(a.png) 10 / 4 / 2\""));
		assertTrue(logged("outset"));
		assertNull(value("border-image", "\"url(a.png) 10 space\""));
		assertTrue(logged("'space'"));
		assertNull(value("border-image-repeat", "\"wobble\""));
		assertNull(value("border-image", "\"url(a.png) -3\""));
		assertNull(value("border-image", "true"));
	}

	@Test
	void backgroundImageAndItsLonghands() {
		final BackgroundImage source = (BackgroundImage) value("background-image", "\"url(stone.png)\"");
		assertSameUri(Uri.valueOf("stone.png"), source.source());
		assertTrue(source.tilesX() && source.tilesY());
		final BackgroundImage noRepeat = (BackgroundImage) value("background-repeat", "\"no-repeat\"");
		assertFalse(noRepeat.tilesX() || noRepeat.tilesY());
		final BackgroundImage repeatX = (BackgroundImage) value("background-repeat", "\"repeat-x\"");
		assertTrue(repeatX.tilesX());
		assertFalse(repeatX.tilesY());
		final BackgroundImage cover = (BackgroundImage) value("background-size", "\"cover\"");
		assertEquals(SizeKind.COVER, cover.size().kind());
		final BackgroundImage lengths = (BackgroundImage) value("background-size", "\"32px auto\"");
		assertEquals(SizeKind.LENGTHS, lengths.size().kind());
		assertNull(lengths.size().height());
		final BackgroundImage position = (BackgroundImage) value("background-position", "\"top right\"");
		assertEquals(100, position.positionX().value(), EPSILON);
		assertTrue(position.positionX().percent());
		assertEquals(0, position.positionY().value(), EPSILON);
	}

	@Test
	void brokenBackgroundImagesAreLoggedAndDropped() {
		assertNull(value("background-image", "\"stone.png\""));
		assertNull(value("background-size", "\"huge\""));
		assertNull(value("background-repeat", "\"sometimes\""));
		assertNull(value("background-position", "\"left right\""));
		assertTrue(logged("background-size"));
	}

	@Test
	void tileOfABackground() {
		// natural size times the UI scale, at the top left of the box (y up: the top is y1)
		final BackgroundImage plain = (BackgroundImage) value("background-image", "\"url(a.png)\"");
		assertArrayEquals(new float[] { 10, 100, 32, 16 }, plain.tile(10, 20, 210, 100, 16, 8, 2), EPSILON);
		// contain: the whole image in the box, centered
		final Theme theme = Theme.parse("""
				{ "styles": { "S": { "background-image": "url(a.png)", "background-size": "contain",
				  "background-position": "center" } } }
				""");
		BackgroundImage merged = BackgroundImage.EMPTY;
		for (final String key : BackgroundImage.KEYS) {
			if (theme.style("S").get(key, StyleState.NORMAL) instanceof final BackgroundImage part) {
				merged = merged.over(part);
			}
		}
		// a 16×8 image in 200×80: 160×80, 20 from the left
		assertArrayEquals(new float[] { 30, 100, 160, 80 }, merged.tile(10, 20, 210, 100, 16, 8, 1), EPSILON);
	}

	@Test
	void imageRendering() {
		assertEquals(Boolean.TRUE, value(Theme.IMAGE_RENDERING_KEY, "\"pixelated\""));
		assertEquals(Boolean.FALSE, value(Theme.IMAGE_RENDERING_KEY, "\"auto\""));
		assertNull(value(Theme.IMAGE_RENDERING_KEY, "\"blurry\""));
		assertTrue(logged("pixelated"));
	}

	@Test
	void iconsOfATheme() {
		final Theme theme = Theme.parse("""
				{ "icons": { "check": "url(icons/tick.svg)", "close": "DATA:/x.svg", "bad": "two words" } }
				""");
		assertSameUri(Uri.valueOf("icons/tick.svg"), theme.iconUri("check"));
		assertSameUri(Uri.valueOf("DATA:/x.svg"), theme.iconUri("close"));
		// not given, or broken: ewol's own
		assertSameUri(Theme.defaultIconUri("arrow-down"), theme.iconUri("arrow-down"));
		assertSameUri(Theme.defaultIconUri("bad"), theme.iconUri("bad"));
		assertTrue(logged("two words"));
		assertEquals(Set.of("check", "close", "bad"), theme.iconNames());
	}

	@Test
	void iconsAreInheritedAndOverridden() {
		final Theme light = Theme.builtin(Theme.LIGHT);
		assertSameUri(Theme.defaultIconUri("check"), light.iconUri("check"));
		final Theme child = Theme.parse("""
				{ "extends": "light", "icons": { "check": "url(a.svg)" } }
				""");
		assertSameUri(Uri.valueOf("a.svg"), child.iconUri("check"));
		assertSameUri(Theme.defaultIconUri("close"), child.iconUri("close"));
		// the styles of an application keep the icons
		assertSameUri(Uri.valueOf("a.svg"), child.withStyles(Map.of()).iconUri("check"));
	}
}
