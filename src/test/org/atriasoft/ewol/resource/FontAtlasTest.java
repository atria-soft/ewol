package org.atriasoft.ewol.resource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.esvg.raster.GlyphRaster;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.internal.DiskCache;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.resource.font.GlyphProperty;
import org.atriasoft.gale.context.GaleContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import test.atriasoft.ewol.EwolTestContext;

/**
 * The letters drawn together, prepared by another thread or read from the disk are the ones the font draws one by one.
 */
class FontAtlasTest {
	private static final Clock CLOCK = Clock.systemUTC();
	private static final String MORE = "éèàçôüßœ€";

	@TempDir
	private Path folder;

	@BeforeEach
	void setUp() {
		EwolTestContext.init();
		FontAtlases.clear();
	}

	@AfterEach
	void tearDown() throws InterruptedException {
		DiskCache.await();
		DiskCache.use(null);
		FontAtlases.clear();
	}

	private static Uri font(final int size, final int pad) {
		final Uri out = new Uri("FONTS", "FreeSans.svg", "esvg");
		out.setProperty("size", Integer.toString(size));
		if (pad > 0) {
			out.setProperty("pad", Integer.toString(pad));
		}
		return out;
	}

	private static int[] pixels(final BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	private static void assertSameLetters(final FontAtlas expected, final FontAtlas actual) {
		assertEquals(expected.image().getWidth(), actual.image().getWidth());
		assertEquals(expected.image().getHeight(), actual.image().getHeight());
		assertArrayEquals(FontAtlasTest.pixels(expected.image()), FontAtlasTest.pixels(actual.image()));
		assertArrayEquals(expected.height, actual.height);
		assertEquals(expected.lastGlyphPos[0], actual.lastGlyphPos[0]);
		assertEquals(expected.lastRawHeigh[0], actual.lastRawHeigh[0]);
		for (final FontMode mode : FontMode.values()) {
			assertEquals(expected.wrapping(mode), actual.wrapping(mode));
			final List<GlyphProperty> wanted = expected.listElement[mode.getValue()];
			final List<GlyphProperty> found = actual.listElement[mode.getValue()];
			assertEquals(wanted.size(), found.size());
			for (int iii = 0; iii < wanted.size(); iii++) {
				final GlyphProperty one = wanted.get(iii);
				final GlyphProperty other = found.get(iii);
				final String which = mode + " " + one.getUnicodeValue();
				assertEquals(one.getUnicodeValue(), other.getUnicodeValue(), which);
				assertEquals(one.exist(), other.exist(), which);
				assertEquals(one.sizeTexture, other.sizeTexture, which);
				assertEquals(one.texturePosStart, other.texturePosStart, which);
				assertEquals(one.texturePosSize, other.texturePosSize, which);
				assertEquals(one.getTextureRenderOffset(), other.getTextureRenderOffset(), which);
				assertEquals(one.inkTop, other.inkTop, which);
				assertEquals(one.getAdvanceX(), other.getAdvanceX(), which);
				for (char before = 0; before < 0x180; before++) {
					assertEquals(one.kerningGet(before), other.kerningGet(before), which + " after " + (int) before);
				}
				assertEquals(expected.index((char) one.getUnicodeValue(), mode), actual.index((char) one.getUnicodeValue(), mode), which);
			}
		}
	}

	private static FontAtlas drawn(final Uri uri, final int size, final int pad) {
		return FontAtlas.draw(new FontFaces(uri), size, pad, FontAtlases.BEHIND);
	}

	@Test
	void eachLetterIsTheOneOfTheFont() {
		final int size = 15;
		final FontFaces faces = new FontFaces(FontAtlasTest.font(size, 2));
		final FontAtlas atlas = FontAtlas.draw(faces, size, 2, FontAtlases.BEHIND);
		assertEquals(FontAtlas.Change.NONE, atlas.add("abc", FontAtlases.BEHIND), "they are there");
		assertTrue(atlas.add(FontAtlasTest.MORE, FontAtlases.BEHIND) != FontAtlas.Change.NONE);
		assertEquals(FontAtlas.Change.NONE, atlas.add(FontAtlasTest.MORE, FontAtlases.BEHIND));
		final SvgFont[] fonts = faces.fonts(FontAtlases.BEHIND);
		final BufferedImage image = atlas.image();
		int seen = 0;
		for (final FontMode mode : FontMode.values()) {
			// each style has a channel of its own: alpha, red, green, blue
			final int shift = new int[] { 24, 16, 8, 0 }[mode.getValue()];
			for (final char letter : ("AgjW~" + FontAtlasTest.MORE).toCharArray()) {
				final GlyphProperty glyph = atlas.listElement[mode.getValue()].get(atlas.index(letter, mode));
				assertEquals(letter, glyph.getUnicodeValue());
				final GlyphRaster raster = fonts[mode.getValue()].render(letter, size, faces.isMadeBold(mode.getValue()), faces.isMadeItalic(mode.getValue()));
				final int left = Math.round(glyph.texturePosStart.x() * image.getWidth());
				final int top = Math.round(glyph.texturePosStart.y() * image.getHeight());
				for (int y = 0; y < raster.getHeight(); y++) {
					for (int x = 0; x < raster.getWidth(); x++) {
						final int expected = (int) (raster.get(x, raster.getHeight() - 1 - y) * 255.0f) & 0xFF;
						assertEquals(expected, image.getRGB(left + x, top + y) >> shift & 0xFF, mode + " " + letter + " at " + x + ", " + y);
						seen += expected > 0 ? 1 : 0;
					}
				}
			}
		}
		assertTrue(seen > 1000, "there is something to see");
	}

	@Test
	void whatIsReadIsWhatWasWritten() {
		for (final int[] one : new int[][] { { 9, 0 }, { 14, 3 }, { 31, 0 } }) {
			final Uri uri = FontAtlasTest.font(one[0], one[1]);
			final FontAtlas drawn = FontAtlasTest.drawn(uri, one[0], one[1]);
			final FontAtlas read = FontAtlas.read(drawn.write(), new FontFaces(uri), one[0], one[1]);
			assertNotNull(read);
			FontAtlasTest.assertSameLetters(drawn, read);
			// letters added after go on in the same place
			drawn.add(FontAtlasTest.MORE, FontAtlases.BEHIND);
			read.add(FontAtlasTest.MORE, FontAtlases.BEHIND);
			FontAtlasTest.assertSameLetters(drawn, read);
			FontAtlasTest.assertSameLetters(drawn, FontAtlas.read(read.write(), new FontFaces(uri), one[0], one[1]));
			assertNull(FontAtlas.read(drawn.write(), new FontFaces(uri), one[0] + 1, one[1]), "another size");
			assertNull(FontAtlas.read(drawn.write(), new FontFaces(uri), one[0], one[1] + 1), "another room");
		}
	}

	@Test
	void whatIsBadlyWrittenIsNotRead() {
		final Uri uri = FontAtlasTest.font(9, 0);
		final byte[] whole = FontAtlasTest.drawn(uri, 9, 0).write();
		for (int length = 0; length < whole.length; length += length < 200 ? 1 : 1009) {
			assertNull(FontAtlas.read(Arrays.copyOf(whole, length), new FontFaces(uri), 9, 0), "cut at " + length);
		}
		assertNull(FontAtlas.read(Arrays.copyOf(whole, whole.length + 1), new FontFaces(uri), 9, 0));
		final Random random = new Random(12);
		for (int iii = 0; iii < 400; iii++) {
			final byte[] changed = whole.clone();
			// past the pixels, that may be anything
			final int at = iii < 40 ? iii : whole.length - 1 - random.nextInt(whole.length / 4);
			changed[at] = (byte) random.nextInt(256);
			final FontAtlas read = FontAtlas.read(changed, new FontFaces(uri), 9, 0);
			if (read == null) {
				continue;
			}
			// taken for good: nothing in it leaves the picture
			for (final List<GlyphProperty> glyphs : read.listElement) {
				for (final GlyphProperty glyph : glyphs) {
					assertTrue(glyph.texturePosStart.x() >= 0 && glyph.texturePosStart.x() + glyph.texturePosSize.x() <= 1);
					assertTrue(glyph.texturePosStart.y() >= 0 && glyph.texturePosStart.y() + glyph.texturePosSize.y() <= 1);
					assertTrue(Float.isFinite(glyph.getAdvanceX()) && Float.isFinite(glyph.inkTop));
				}
			}
		}
	}

	@Test
	void theLettersPreparedAreTheOnesTaken() {
		// a size that the texts of the other tests do not show
		final Uri uri = FontAtlasTest.font(37, 0);
		final FontAtlas expected = FontAtlasTest.drawn(uri, 37, 0);
		expected.add(FontAtlasTest.MORE, FontAtlases.BEHIND);
		ResourceTexturedFont.prepare(uri, "");
		ResourceTexturedFont.prepare(uri, FontAtlasTest.MORE).join();
		final ResourceTexturedFont font = ResourceTexturedFont.create(uri);
		final BufferedImage image = font.get();
		assertArrayEquals(FontAtlasTest.pixels(expected.image()), FontAtlasTest.pixels(image));
		assertEquals(expected.count(), font.getGlyphCount(), "the letters asked for are in it");
		assertSame(FontMode.BOLD, font.getWrappingMode(FontMode.BOLD));
		font.release();
	}

	/** Its letters come at the next turn of the window: the thread of the window may wait for the rest. */
	@Test
	void aFontThatIsShownGetsItsLettersAtTheNextTurn() {
		final Uri uri = FontAtlasTest.font(41, 0);
		final ResourceTexturedFont font = ResourceTexturedFont.create(uri);
		final int before = font.getGlyphCount();
		assertTimeoutPreemptively(Duration.ofSeconds(60), () -> ResourceTexturedFont.prepare(uri, FontAtlasTest.MORE).join());
		assertEquals(before, font.getGlyphCount());
		UiLoop.frame(CLOCK, System.nanoTime());
		assertEquals(before + FontAtlasTest.MORE.length(), font.getGlyphCount());
		font.release();
	}

	@Test
	void aFontThatComesBackIsNotDrawnAgain() {
		final Uri uri = FontAtlasTest.font(17, 0);
		final ResourceTexturedFont font = ResourceTexturedFont.create(uri);
		final BufferedImage image = font.get();
		font.release();
		// the clean-up waits for the turn of the thread that draws
		GaleContext.getContext().getResourcesManager().updateContext();
		final ResourceTexturedFont again = ResourceTexturedFont.create(uri);
		assertSame(image, again.get());
		assertEquals(17, again.getFontSize());
		again.release();
	}

	@Test
	void theLettersAreFoundOnTheDiskAtTheNextStart() throws Exception {
		DiskCache.use(this.folder);
		final Uri uri = FontAtlasTest.font(19, 1);
		final FontAtlas drawn = FontAtlases.take(uri);
		DiskCache.await();
		final List<Path> files;
		try (Stream<Path> all = Files.list(this.folder)) {
			files = all.toList();
		}
		assertEquals(1, files.size());
		final FontAtlas read = FontAtlases.take(uri);
		assertNull(read.listElement[0].get(40).glyph, "it comes from the disk: the file of the font is not read");
		FontAtlasTest.assertSameLetters(drawn, read);
		// a file that is spoiled is passed over, then written again
		final byte[] whole = Files.readAllBytes(files.get(0));
		Files.write(files.get(0), Arrays.copyOf(whole, whole.length / 2));
		final FontAtlas again = FontAtlases.take(uri);
		assertNotNull(again.listElement[0].get(40).glyph);
		FontAtlasTest.assertSameLetters(drawn, again);
		DiskCache.await();
		assertArrayEquals(whole, Files.readAllBytes(files.get(0)));
	}

	/** A file of the test's folder with the content of a font of esvg, dated so that each replacement is seen. */
	private Uri file(final String name, final String font, final int size, final int date) throws IOException {
		final Path path = this.folder.resolve(name);
		try (InputStream input = Uri.getStream(new Uri("FONTS", font, "esvg"))) {
			Files.copy(input, path, StandardCopyOption.REPLACE_EXISTING);
		}
		Files.setLastModifiedTime(path, FileTime.fromMillis(1_700_000_000_000L + 10_000L * date));
		final Uri out = new Uri("FILE", path.toString());
		out.setProperty("size", Integer.toString(size));
		return out;
	}

	private static FontAtlas nextStart(final Uri uri) throws InterruptedException {
		DiskCache.await();
		FontAtlases.clear();
		return FontAtlases.take(uri);
	}

	/** A font replaced while the program runs: the letters drawn from the old file are not taken for those of the new one. */
	@Test
	void aFileReplacedMeanwhileDoesNotGetTheOldLetters() throws Exception {
		DiskCache.use(this.folder.resolve("cache"));
		final int size = 13;
		final Uri uri = file("letters.svg", "FreeMonoBold.svg", size, 0);
		final FontAtlas old = FontAtlases.take(uri);
		file("letters.svg", "FreeSansBold.svg", size, 1);
		FontAtlases.giveBack(uri, old);
		FontAtlases.prepare(uri, FontAtlasTest.MORE).join();
		FontAtlasTest.assertSameLetters(FontAtlasTest.drawn(uri, size, 0), FontAtlasTest.nextStart(uri));

		// letters that came from the disk get others from the file, read then: replaced, it would mix the two
		final FontAtlas read = FontAtlasTest.nextStart(uri);
		assertNull(read.listElement[0].get(40).glyph, "it comes from the disk");
		file("letters.svg", "FreeMonoBold.svg", size, 2);
		FontAtlases.giveBack(uri, read);
		FontAtlases.prepare(uri, FontAtlasTest.MORE).join();
		file("letters.svg", "FreeSansBold.svg", size, 1);
		final FontAtlas again = FontAtlasTest.nextStart(uri);
		assertNull(again.listElement[0].get(40).glyph, "it comes from the disk");
		FontAtlasTest.assertSameLetters(FontAtlasTest.drawn(uri, size, 0), again);
	}

	/** A letter added is kept with the others, under the name they have. */
	@Test
	void theLettersAddedAreFoundAtTheNextStart() throws Exception {
		DiskCache.use(this.folder.resolve("cache"));
		final Uri uri = FontAtlasTest.font(12, 0);
		final int usual = FontAtlases.take(uri).count();
		FontAtlasTest.nextStart(uri);
		FontAtlases.prepare(uri, FontAtlasTest.MORE).join();
		assertEquals(usual + FontAtlasTest.MORE.length(), FontAtlasTest.nextStart(uri).count());
		try (Stream<Path> all = Files.list(this.folder.resolve("cache"))) {
			assertEquals(1, all.count());
		}
	}

	/** A style whose file stops the reading (here a range of letters esvg does not expect) is made from the regular one. */
	@Test
	void aStyleThatCannotBeReadIsMadeFromTheRegularOne() throws Exception {
		DiskCache.use(this.folder.resolve("cache"));
		final int size = 14;
		final Uri uri = file("letters.svg", "FreeMonoBold.svg", size, 0);
		final FontAtlas alone = FontAtlasTest.drawn(uri, size, 0);
		final String bad = "<svg xmlns=\"http://www.w3.org/2000/svg\"><defs><font horiz-adv-x=\"10\"><font-face unicode-range=\"U-2\"/></font></defs></svg>";
		Files.writeString(this.folder.resolve("lettersBold.svg"), bad);
		final ResourceTexturedFont font = ResourceTexturedFont.create(uri);
		assertNotNull(font, "the text keeps its font");
		assertArrayEquals(FontAtlasTest.pixels(alone.image()), FontAtlasTest.pixels(font.get()));
		font.release();
		DiskCache.await();
		assertFalse(Files.exists(this.folder.resolve("cache")), "nothing is kept of a font that may be whole at the next start");
		// the regular one alone: the font is refused, as any file that is no font
		final Uri refused = new Uri("FILE", this.folder.resolve("lettersBold.svg").toString());
		refused.setProperty("size", "14");
		assertNull(ResourceTexturedFont.create(refused));
		assertTrue(ResourceTexturedFont.isUnusable(refused));
	}

	/** The files of a font whose letters came from the disk are not there for a moment: a letter is asked again after it. */
	@Test
	void aLetterIsAskedAgainOnceTheFilesAreBack() throws Exception {
		DiskCache.use(this.folder.resolve("cache"));
		final Uri uri = file("letters.svg", "FreeMonoBold.svg", 16, 0);
		FontAtlases.take(uri);
		DiskCache.await();
		FontAtlases.clear();
		final Path path = this.folder.resolve("letters.svg");
		final byte[] whole = Files.readAllBytes(path);
		final ResourceTexturedFont font = ResourceTexturedFont.create(uri);
		final int before = font.getGlyphCount();
		final AtomicInteger failures = new AtomicInteger();
		final AppenderBase<ILoggingEvent> log = new AppenderBase<>() {
			@Override
			protected void append(final ILoggingEvent event) {
				failures.addAndGet(event.getMessage().startsWith("Cannot read the font") ? 1 : 0);
			}
		};
		log.start();
		final Logger logger = (Logger) LoggerFactory.getLogger(ResourceTexturedFont.class);
		logger.addAppender(log);
		try {
			Files.writeString(path, "no font");
			final long end = System.nanoTime() + 60_000_000_000L;
			while (failures.get() == 0 && System.nanoTime() < end) {
				font.getGlyph('é', FontMode.REGULAR);
				Thread.sleep(5);
			}
			for (int iii = 0; iii < 5; iii++) {
				font.getGlyph('é', FontMode.REGULAR);
				Thread.sleep(20);
			}
			assertEquals(1, failures.get(), "said once, however many texts ask");
			assertEquals(before, font.getGlyphCount());
			Files.write(path, whole);
			while (font.getGlyphCount() == before && System.nanoTime() < end) {
				font.getGlyph('é', FontMode.REGULAR);
				Thread.sleep(5);
				UiLoop.frame(CLOCK, System.nanoTime());
			}
			assertEquals(before + 1, font.getGlyphCount());
			assertTrue(font.getGlyph('é', FontMode.REGULAR).exist());
		} finally {
			logger.detachAppender(log);
			font.release();
		}
	}
}
