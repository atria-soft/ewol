package org.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.internal.DiskCache;
import org.atriasoft.gale.context.GaleContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;

/**
 * An SVG drawn once is the same picture each time it is asked for, from the memory or from the disk.
 */
class SvgRendersTest {
	private static final String ICON = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' width='24' height='24'>"
			+ "<path fill='#A05010' fill-opacity='0.5' d='M2 3l9 1 4 14-8-2z'/><circle cx='15' cy='9' r='5' fill='none' stroke='blue'/></svg>";

	@TempDir
	private Path folder;

	@BeforeEach
	void setUp() {
		EwolTestContext.init();
		SvgRenders.clear();
	}

	@AfterEach
	void tearDown() throws InterruptedException {
		DiskCache.await();
		DiskCache.use(null);
	}

	private static int[] pixels(final BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	private List<Path> files() throws Exception {
		DiskCache.await();
		try (Stream<Path> all = Files.list(this.folder)) {
			return all.toList();
		}
	}

	@Test
	void theSamePictureFromTheMemoryAndFromTheDisk() throws Exception {
		DiskCache.use(this.folder);
		for (final Vector2i size : List.of(new Vector2i(0, 0), new Vector2i(16, 16), new Vector2i(33, 20))) {
			final BufferedImage drawn = CompositingSVG.rasterize(SvgRendersTest.ICON, size);
			final BufferedImage first = SvgRenders.get(SvgRendersTest.ICON, size);
			assertArrayEquals(SvgRendersTest.pixels(drawn), SvgRendersTest.pixels(first));
			assertSame(first, SvgRenders.get(SvgRendersTest.ICON, size), "drawn once");
			assertEquals(1, files().size());
			SvgRenders.clear();
			final BufferedImage read = SvgRenders.get(SvgRendersTest.ICON, size);
			assertNotSame(first, read);
			assertEquals(first.getWidth(), read.getWidth());
			assertArrayEquals(SvgRendersTest.pixels(drawn), SvgRendersTest.pixels(read));
			// spoiled: drawn again
			Files.write(files().get(0), new byte[] { 1, 2, 3 });
			SvgRenders.clear();
			assertArrayEquals(SvgRendersTest.pixels(drawn), SvgRendersTest.pixels(SvgRenders.get(SvgRendersTest.ICON, size)));
			Files.delete(files().get(0));
			SvgRenders.clear();
		}
	}

	@Test
	void thePictureGivenToACallerIsItsOwn() {
		final Vector2i size = new Vector2i(20, 20);
		final BufferedImage mine = CompositingSVG.render(SvgRendersTest.ICON, size);
		final int[] before = SvgRendersTest.pixels(mine);
		mine.setRGB(5, 5, 0x12345678);
		assertArrayEquals(before, SvgRendersTest.pixels(CompositingSVG.render(SvgRendersTest.ICON, size)));
	}

	@Test
	void whatDependsOnSomethingElseIsDrawnEachTime() {
		final Vector2i size = new Vector2i(20, 20);
		for (final String inside : List.of("<text x='1' y='9'>A</text>", "<image href='missing.png' width='4' height='4'/>",
				"<rect width='9' height='9' fill='url(other.svg#a)'/>")) {
			final String svg = "<svg xmlns='http://www.w3.org/2000/svg' width='20' height='20'>" + inside + "</svg>";
			SvgRenders.get(svg, size);
			final BufferedImage again = SvgRenders.get(svg, size);
			assertTrue(again == null || again != SvgRenders.get(svg, size), inside);
		}
		final String inner = "<svg xmlns='http://www.w3.org/2000/svg' width='20' height='20'><defs><linearGradient id='a'><stop stop-color='red'/>"
				+ "</linearGradient></defs><rect width='9' height='9' fill='url(#a)'/><rect id='b' width='2' height='2'/></svg>";
		assertSame(SvgRenders.get(inner, size), SvgRenders.get(inner, size), "a gradient of its own");
	}

	@Test
	void whatIsNoSvgIsNoPicture() {
		assertNull(SvgRenders.get("no svg at all", new Vector2i(8, 8)));
		assertNull(CompositingSVG.render("no svg at all", new Vector2i(8, 8)));
	}

	@Test
	void anEmptyDrawingMakesNoTexture() {
		final int before = GaleContext.getContext().getResourcesManager().getResourceCount();
		final CompositingSVG empty = new CompositingSVG();
		empty.print(new Vector2f(10, 10));
		empty.flush();
		empty.draw(true);
		empty.clear();
		// what draws it, shared by all, may come with the first one; no picture does
		final int first = GaleContext.getContext().getResourcesManager().getResourceCount() - before;
		final CompositingSVG second = new CompositingSVG();
		assertTrue(GaleContext.getContext().getResourcesManager().getResourceCount() - before - first <= 1, "at most its own points");
		second.release();
		empty.release();
	}

	/** A small picture may come from a long text: what is kept is bounded with both. */
	@Test
	void theTextsCountInWhatIsKept() {
		final Vector2i size = new Vector2i(8, 8);
		final String filling = "<!--" + "a".repeat(1 << 20) + "-->";
		final BufferedImage first = SvgRenders.get(SvgRendersTest.ICON + filling, size);
		for (int iii = 0; iii < 8; iii++) {
			SvgRenders.get(SvgRendersTest.ICON + filling + "<!--" + iii + "-->", size);
		}
		assertSame(first, SvgRenders.get(SvgRendersTest.ICON + filling, size), "there is room for them");
		for (int iii = 0; iii < 17; iii++) {
			SvgRenders.get(SvgRendersTest.ICON + filling + "<!--" + iii + " again-->", size);
		}
		final BufferedImage again = SvgRenders.get(SvgRendersTest.ICON + filling, size);
		assertNotSame(first, again, "34 MB of text came after it");
		assertSame(again, SvgRenders.get(SvgRendersTest.ICON + filling, size));
		final String tooLong = SvgRendersTest.ICON + "<!--" + "a".repeat(2 << 20) + "-->";
		assertNotSame(SvgRenders.get(tooLong, size), SvgRenders.get(tooLong, size), "it would push the others out");
	}
}
