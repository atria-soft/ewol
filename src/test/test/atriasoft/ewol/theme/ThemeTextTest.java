package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.compositing.TextEffects;
import org.atriasoft.ewol.compositing.TextEffects.Shadow;
import org.atriasoft.ewol.compositing.TextEffects.Stroke;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import test.atriasoft.ewol.EwolTestContext;

/**
 * A theme gives a text its font and its effects in the syntax of CSS ({@code font-family}, {@code font-weight},
 * {@code letter-spacing}, {@code text-transform}, {@code text-shadow}, {@code -webkit-text-stroke}); a bad value is
 * logged and dropped.
 */
class ThemeTextTest {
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
				{ "palette": { "ink": "#102030" }, "styles": { "S": { "%s": %s } } }
				""".formatted(key, json)).style("S").get(key, StyleState.NORMAL);
	}

	private boolean logged(final String part) {
		return this.appender.list.stream()
				.anyMatch(event -> event.getLevel() == Level.ERROR && event.getFormattedMessage().contains(part));
	}

	@Test
	void shadowsInCssOrder() throws Exception {
		@SuppressWarnings("unchecked")
		final List<Shadow> shadows = (List<Shadow>) value("text-shadow", "\"2px 3px 4px #000000, -1px -1px @ink\"");
		assertEquals(2, shadows.size());
		assertEquals(new Shadow(2, 3, 4, Color.valueOf("#000000")), shadows.get(0));
		assertEquals(-1, shadows.get(1).offsetX(), EPSILON);
		assertEquals(0, shadows.get(1).blur(), EPSILON);
		assertEquals(Color.valueOf("#102030"), shadows.get(1).color());
	}

	@Test
	void shadowColorFirstAndFunctions() {
		@SuppressWarnings("unchecked")
		final List<Shadow> shadows = (List<Shadow>) value("text-shadow", "\"alpha(#FFFFFF, 0.5) 1px 1px, 0 0 2px\"");
		assertEquals(2, shadows.size());
		assertEquals(1, shadows.get(0).offsetY(), EPSILON);
		assertEquals(0.5f, shadows.get(0).color().a(), 0.01f);
		// no color: the color of the text
		assertNull(shadows.get(1).color());
	}

	@Test
	void shadowNone() {
		assertEquals(List.of(), value("text-shadow", "\"none\""));
	}

	@Test
	void strokeBothNames() throws Exception {
		assertEquals(new Stroke(2, Color.valueOf("#000000")), value("-webkit-text-stroke", "\"2px #000000\""));
		assertEquals(new Stroke(1.5f, Color.valueOf("#102030")), value("text-stroke", "\"@ink 1.5px\""));
		assertEquals(Stroke.NONE, value("text-stroke", "\"none\""));
	}

	@Test
	void fontKeys() {
		assertEquals(Boolean.TRUE, value("font-weight", "\"bold\""));
		assertEquals(Boolean.TRUE, value("font-weight", "700"));
		assertEquals(Boolean.FALSE, value("font-weight", "\"400\""));
		assertEquals(Boolean.TRUE, value("font-style", "\"italic\""));
		assertEquals(Boolean.FALSE, value("font-style", "\"normal\""));
		assertEquals(3.0f, (Float) value("letter-spacing", "\"3px\""), EPSILON);
		assertEquals(0.0f, (Float) value("letter-spacing", "\"normal\""), EPSILON);
		assertEquals("uppercase", value("text-transform", "\"UPPERCASE\""));
		final FontFamily family = (FontFamily) value("font-family", "\"'My Font', monospace\"");
		assertEquals(List.of("My Font", "FreeMono"), family.getNames());
		assertFalse(logged("font-family"));
	}

	@Test
	void brokenValuesAreLoggedAndDropped() {
		assertNull(value("text-shadow", "\"2px\""));
		assertTrue(logged("S 'text-shadow'"));
		assertNull(value("text-shadow", "\"1px 1px -2px #000\""));
		assertNull(value("text-shadow", "\"1px 1px, \""));
		assertNull(value("text-shadow", "\"1em 1px\""));
		assertNull(value("-webkit-text-stroke", "\"#000\""));
		assertNull(value("-webkit-text-stroke", "\"2px nocolor\""));
		assertNull(value("font-weight", "\"heavy\""));
		assertNull(value("font-style", "\"slanted\""));
		assertNull(value("letter-spacing", "\"wide\""));
		assertNull(value("text-transform", "\"capitalize-all\""));
		assertNull(value("font-family", "\"url(font.ttf), serif\""));
		assertTrue(logged("SVG fonts"));
		assertNull(value("font-family", "\"Sans,,serif\""));
		assertTrue(logged("S 'font-family'"));
	}

	@Test
	void fontFamilyFallsBack() {
		// an unknown name is skipped, a generic name maps to a bundled font
		assertEquals("FreeMono", FontFamily.parse("\"No Such Font\", monospace", Uri::valueOf).pick());
		assertEquals("FreeSherif", FontFamily.parse("serif", Uri::valueOf).pick());
		assertEquals("FreeSans", FontFamily.parse("FreeSans, monospace", Uri::valueOf).pick());
		// nothing known: the font of the configuration
		assertEquals("", FontFamily.parse("Unknown", Uri::valueOf).pick());
		// a missing file is reported (the theme logs it) and skipped
		final FontFamily missing = FontFamily.parse("url(no-such-font.svg), sans-serif", Uri::valueOf);
		assertEquals(1, missing.getMissingFiles().size());
		assertEquals("FreeSans", missing.pick());
	}

	@Test
	void missingFontFileIsLogged() {
		final FontFamily family = (FontFamily) value("font-family", "\"url(no-such-font.svg), serif\"");
		assertEquals("FreeSherif", family.pick());
		assertTrue(logged("no-such-font.svg"));
	}

	@Test
	void inkOverflowAndPasses() {
		assertTrue(TextEffects.NONE.isEmpty());
		assertEquals(0, TextEffects.NONE.getEffectPassCount());
		assertEquals(0, TextEffects.NONE.getAtlasPad(1.0f));
		final TextEffects effects = new TextEffects(List.of(new Shadow(3, 4, 2, null)), new Stroke(1, null));
		assertEquals(2, effects.getEffectPassCount());
		final float[] ink = effects.getInkOverflow();
		// left, top, right, bottom: the stroke all around, the blurred shadow moved to the right and down
		// (the blur reaches 1.5 times its length: 3 deviations of blur / 2)
		assertEquals(1, ink[0], EPSILON);
		assertEquals(1, ink[1], EPSILON);
		assertEquals(7, ink[2], EPSILON);
		assertEquals(8, ink[3], EPSILON);
		assertTrue(effects.getAtlasPad(1.0f) > 0);
		assertTrue(effects.getAtlasPad(2.0f) >= effects.getAtlasPad(1.0f));
	}

	@Test
	void roomIsTheLargestOfAll() {
		assertSame(TextEffects.NONE, TextEffects.room(List.of()));
		assertSame(TextEffects.NONE, TextEffects.room(List.of(TextEffects.NONE)));
		final TextEffects room = TextEffects.room(List.of(new TextEffects(List.of(new Shadow(5, 5, 2, null)), null),
				new TextEffects(List.of(new Shadow(0, 0, 6, null)), new Stroke(1, null)),
				new TextEffects(List.of(), new Stroke(3, null))));
		// the widest outline and the largest blur: the atlas of the room holds any of them
		assertEquals(3, room.getStroke().width(), EPSILON);
		assertEquals(6, room.getShadows().get(0).blur(), EPSILON);
		assertEquals(3 + 1.5f * 6, room.getReach(), EPSILON);
	}

	@Test
	void effectPastTheAtlasIsWarned() throws Exception {
		// drawn cut down to the room of the atlas: the theme says so
		assertEquals(new Stroke(50, Color.valueOf("#000000")), value("-webkit-text-stroke", "\"50px #000000\""));
		assertTrue(this.appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
				&& event.getFormattedMessage().contains("S '-webkit-text-stroke'")));
		this.appender.list.clear();
		value("text-shadow", "\"0 0 8px #000000\"");
		assertTrue(this.appender.list.stream().noneMatch(event -> event.getLevel() == Level.WARN));
	}

	@Test
	void aFontNameNotRegisteredIsWarned() {
		final ListAppender<ILoggingEvent> warnings = new ListAppender<>();
		final Logger familyLogger = (Logger) LoggerFactory.getLogger(FontFamily.class);
		final Logger textLogger = (Logger) LoggerFactory.getLogger(CompositingText.class);
		warnings.start();
		familyLogger.addAppender(warnings);
		textLogger.addAppender(warnings);
		try {
			// a theme that names its font instead of giving its file (url(...)): the next font draws, the log says why
			assertEquals("FreeSherif", FontFamily.parse("'ThemeTextTest Not Registered', serif", Uri::valueOf).pick());
			assertTrue(warned(warnings, "'ThemeTextTest Not Registered'"), String.valueOf(warnings.list));
			// a text asked for a font by a name nobody registered: the font of the configuration, said too
			final CompositingText text = new CompositingText();
			text.setFont("ThemeTextTest Never Registered", 14);
			assertTrue(text.calculateSize("Hello").x() > 0.0f);
			assertTrue(warned(warnings, "'ThemeTextTest Never Registered'"), String.valueOf(warnings.list));
			// once per name, however many texts ask for it
			final long count = warningCount(warnings);
			new CompositingText().setFont("ThemeTextTest Never Registered", 15);
			FontFamily.parse("'ThemeTextTest Not Registered', monospace", Uri::valueOf).pick();
			assertEquals(count, warningCount(warnings));
		} finally {
			familyLogger.detachAppender(warnings);
			textLogger.detachAppender(warnings);
			warnings.stop();
		}
	}

	private static long warningCount(final ListAppender<ILoggingEvent> appender) {
		return appender.list.stream().filter(event -> event.getLevel() == Level.WARN).count();
	}

	private static boolean warned(final ListAppender<ILoggingEvent> appender, final String part) {
		return appender.list.stream()
				.anyMatch(event -> event.getLevel() == Level.WARN && event.getFormattedMessage().contains(part));
	}

	@Test
	void fontFamilyPicksAgainWhenAFontIsRegistered() {
		final FontFamily family = FontFamily.parse("'ThemeTextTest Later', monospace", Uri::valueOf);
		assertEquals("FreeMono", family.pick());
		// registered after the theme was read (an application adds its fonts at its start)
		Configs.getConfigFonts().add("ThemeTextTest Later", Configs.getConfigFonts().getFontUri("FreeSans"));
		assertEquals("ThemeTextTest Later", family.pick());
	}

	@Test
	void aFontWithAWrongCapHeightIsRefused(@TempDir final Path folder) throws IOException {
		// a cap-height of 10 units for an em of 1000: esvg would draw its lines 100 times the size
		final Path path = folder.resolve("BadCap.svg");
		Files.writeString(path, """
				<svg xmlns="http://www.w3.org/2000/svg" version="1.1"><defs>
				<font id="Bad Cap" horiz-adv-x="600">
				<font-face font-family="Bad Cap" units-per-em="1000" ascent="800" descent="-200" cap-height="10"/>
				<missing-glyph horiz-adv-x="600" d="M50 0V700H550V0Z"/>
				<glyph glyph-name="A" unicode="A" horiz-adv-x="600" d="M50 0V700H550V0Z"/>
				</font></defs></svg>
				""", StandardCharsets.UTF_8);
		final Uri file = new Uri("FILE", path.toString());
		Configs.getConfigFonts().add("ThemeTextTest Bad Cap", file);
		final Uri sized = file.clone();
		sized.setProperty("size", "14");
		// its lines would be 100 times the size (an atlas past the memory): refused, logged, never loaded again
		assertNull(ResourceTexturedFont.create(sized));
		assertTrue(ResourceTexturedFont.isUnusable(file));
		assertEquals("FreeMono", FontFamily.parse("'ThemeTextTest Bad Cap', monospace", Uri::valueOf).pick());
		// a text asked to use it draws with the font of the configuration
		final CompositingText text = new CompositingText();
		final int loads = text.getFontLoadCount();
		text.setFont("ThemeTextTest Bad Cap", 14);
		assertEquals(loads + 1, text.getFontLoadCount());
		assertTrue(text.calculateSize("Hello").x() > 0.0f);
	}
}
