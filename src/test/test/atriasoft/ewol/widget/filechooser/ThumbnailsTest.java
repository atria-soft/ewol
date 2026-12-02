package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import javax.imageio.ImageIO;

import org.atriasoft.ewol.widget.meta.filechooser.FileEntry;
import org.atriasoft.ewol.widget.meta.filechooser.Thumbnails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The thumbnails of the preview: scaled to fit, only regular files read.
 */
class ThumbnailsTest {
	@Test
	void anImageIsScaledToFitTheBox(@TempDir final Path dir) throws IOException {
		final Path png = dir.resolve("wide.png");
		ImageIO.write(new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB), "png", png.toFile());
		final Thumbnails.Result result = Thumbnails.read(png, 100, 100);
		assertNotNull(result);
		assertEquals(400, result.width());
		assertEquals(200, result.height());
		assertEquals(100, result.image().getWidth());
		assertEquals(50, result.image().getHeight());
		// a small image keeps its size
		final Thumbnails.Result small = Thumbnails.read(png, 1000, 1000);
		assertNotNull(small);
		assertEquals(400, small.image().getWidth());
	}

	@Test
	void onlyRegularImageFilesAreRead(@TempDir final Path dir) throws IOException {
		final Path folder = dir.resolve("folder.png");
		Files.createDirectories(folder);
		assertNull(Thumbnails.read(folder, 100, 100));
		assertNull(Thumbnails.read(dir.resolve("missing.png"), 100, 100));
		final Path notAnImage = dir.resolve("text.png");
		Files.writeString(notAnImage, "not an image");
		assertNull(Thumbnails.read(notAnImage, 100, 100));
		assertTrue(Thumbnails.accepts(FileEntry.of(dir.resolve("a.jpg"), false, 10, 1)));
		assertFalse(Thumbnails.accepts(FileEntry.of(dir.resolve("a.jpg"), true, 0, 1)));
		assertFalse(Thumbnails.accepts(FileEntry.of(dir.resolve("a.svg"), false, 10, 1)));
		assertFalse(Thumbnails.accepts(FileEntry.of(dir.resolve("a.png"), false, Thumbnails.MAX_BYTES + 1, 1)));
		assertFalse(Thumbnails.accepts(null));
	}

	@Test
	void aFifoNamedLikeAnImageIsNotOpened(@TempDir final Path dir) throws IOException, InterruptedException {
		final Path fifo = dir.resolve("pipe.png");
		int status;
		try {
			status = new ProcessBuilder("mkfifo", fifo.toString()).start().waitFor();
		} catch (final IOException ex) {
			status = -1;
		}
		assumeTrue(status == 0 && Files.exists(fifo), "mkfifo is not available");
		// opening a FIFO for reading blocks until a writer comes: it must not be opened at all
		assertNull(assertTimeoutPreemptively(Duration.ofSeconds(5), () -> Thumbnails.read(fifo, 100, 100)));
	}
}
