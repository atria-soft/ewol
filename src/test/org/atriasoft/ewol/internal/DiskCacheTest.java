package org.atriasoft.ewol.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What is kept on disk is given back as it was, or not at all.
 */
class DiskCacheTest {
	private static final byte[] KEY = DiskCache.digest().digest(new byte[] { 1 });

	@TempDir
	private Path folder;

	@AfterEach
	void off() {
		DiskCache.use(null);
	}

	private static byte[] content() {
		final byte[] out = new byte[5000];
		new Random(4).nextBytes(out);
		Arrays.fill(out, 1000, 4000, (byte) 7);
		return out;
	}

	private List<Path> files() throws IOException {
		try (Stream<Path> all = Files.list(this.folder)) {
			return all.toList();
		}
	}

	private Path keep(final byte[] content) throws IOException, InterruptedException {
		DiskCache.use(this.folder);
		DiskCache.write("test", DiskCacheTest.KEY, () -> content);
		DiskCache.await();
		assertEquals(1, files().size(), "one file and no temporary one");
		return files().get(0);
	}

	@Test
	void nothingIsWrittenUnlessAsked() throws Exception {
		DiskCache.use(null);
		assertFalse(DiskCache.isOn());
		DiskCache.write("test", DiskCacheTest.KEY, DiskCacheTest::content);
		DiskCache.await();
		assertNull(DiskCache.read("test", DiskCacheTest.KEY));
		assertEquals(0, files().size());
	}

	@Test
	void whatIsKeptComesBack() throws Exception {
		final Path file = keep(DiskCacheTest.content());
		assertTrue(Files.size(file) < 5000, "it is packed");
		assertArrayEquals(DiskCacheTest.content(), DiskCache.read("test", DiskCacheTest.KEY));
		assertNull(DiskCache.read("other", DiskCacheTest.KEY), "another kind");
		assertNull(DiskCache.read("test", DiskCache.digest().digest(new byte[] { 2 })), "another key");
	}

	@Test
	void aFileThatWasCutOrChangedIsNotRead() throws Exception {
		final Path file = keep(DiskCacheTest.content());
		final byte[] whole = Files.readAllBytes(file);
		for (int length = 0; length < whole.length; length += length < DiskCache.HEADER + 4 ? 1 : 97) {
			Files.write(file, Arrays.copyOf(whole, length));
			assertNull(DiskCache.read("test", DiskCacheTest.KEY), "cut at " + length);
		}
		for (int at = 0; at < whole.length; at += at < DiskCache.HEADER + 4 ? 1 : 53) {
			final byte[] changed = whole.clone();
			changed[at] ^= 0x10;
			Files.write(file, changed);
			assertNull(DiskCache.read("test", DiskCacheTest.KEY), "changed at " + at);
		}
		Files.write(file, Arrays.copyOf(whole, whole.length + 1));
		assertNull(DiskCache.read("test", DiskCacheTest.KEY), "something after the end");
		DiskCache.write("test", DiskCacheTest.KEY, DiskCacheTest::content);
		DiskCache.await();
		assertArrayEquals(DiskCacheTest.content(), DiskCache.read("test", DiskCacheTest.KEY), "written again over the bad one");
	}

	@Test
	void aLengthThatLiesTakesNoMemory() {
		final byte[] file = DiskCache.close(DiskCacheTest.content(), DiskCacheTest.KEY);
		final int at = DiskCache.HEADER - 32 - Integer.BYTES;
		for (final int length : new int[] { -1, 0, 4999, 5001, DiskCache.MAX_CONTENT + 1, Integer.MAX_VALUE }) {
			ByteBuffer.wrap(file).putInt(at, length);
			assertNull(DiskCache.open(file, DiskCacheTest.KEY), "said to be " + length);
		}
	}

	@Test
	void aFolderThatCannotBeMadeChangesNothing() throws Exception {
		final Path file = Files.writeString(this.folder.resolve("a file"), "x");
		DiskCache.use(file.resolve("under"));
		DiskCache.write("test", DiskCacheTest.KEY, DiskCacheTest::content);
		DiskCache.await();
		assertNull(DiskCache.read("test", DiskCacheTest.KEY));
	}

	/** The name of a file of the cache. */
	private static String name(final int number) {
		return "test-%064x.bin".formatted(number);
	}

	@Test
	void theOldestFilesLeaveFirst() throws Exception {
		final Instant now = Instant.now();
		for (int iii = 0; iii < 10; iii++) {
			final Path file = Files.write(this.folder.resolve(DiskCacheTest.name(iii)), new byte[1000]);
			Files.setLastModifiedTime(file, FileTime.from(now.minus(Duration.ofDays(iii))));
		}
		Files.write(this.folder.resolve("mine.txt"), new byte[1000]);
		final Path other = Files.write(this.folder.resolve("6162.bin"), new byte[1000]);
		Files.setLastModifiedTime(other, FileTime.from(now.minus(Duration.ofDays(400))));
		final Path killed = Files.write(this.folder.resolve(DiskCacheTest.name(10) + "123.tmp"), new byte[10]);
		Files.setLastModifiedTime(killed, FileTime.from(now.minus(Duration.ofHours(2))));
		final Path running = Files.write(this.folder.resolve(DiskCacheTest.name(11) + "456.tmp"), new byte[10]);
		DiskCache.purge(this.folder, 10_000, 100, now);
		assertFalse(Files.exists(killed));
		assertTrue(Files.exists(running), "another program writes it");
		assertEquals(13, files().size(), "within the limits");
		DiskCache.purge(this.folder, 8_000, 100, now);
		assertEquals(9, files().size());
		assertTrue(Files.exists(this.folder.resolve(DiskCacheTest.name(5))));
		assertFalse(Files.exists(this.folder.resolve(DiskCacheTest.name(6))));
		assertTrue(Files.exists(this.folder.resolve("mine.txt")), "it is not of the cache");
		assertTrue(Files.exists(other), "nor is what another library keeps in the same folder");
		DiskCache.purge(this.folder, 8_000, 4, now);
		assertEquals(6, files().size());
	}

	/** Files of other programs or of other starts, older than all: they are long, but take no place on the disk. */
	private void fill(final int first, final int count, final long length) throws IOException {
		for (int iii = first; iii < first + count; iii++) {
			final Path file = this.folder.resolve(DiskCacheTest.name(iii));
			try (RandomAccessFile out = new RandomAccessFile(file.toFile(), "rw")) {
				out.setLength(length);
			}
			Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(Duration.ofDays(2))));
		}
	}

	private long total() throws IOException {
		long out = 0;
		for (final Path file : files()) {
			out += Files.size(file);
		}
		return out;
	}

	@Test
	void theFolderIsWithinItsLimitFromTheFirstFile() throws Exception {
		fill(0, 10, 16 << 20);
		DiskCache.use(this.folder);
		DiskCache.write("test", DiskCacheTest.KEY, DiskCacheTest::content);
		DiskCache.await();
		assertTrue(total() <= DiskCache.MAX_TOTAL, "it holds " + total());
		assertArrayEquals(DiskCacheTest.content(), DiskCache.read("test", DiskCacheTest.KEY));
	}

	/** Some large pictures fill it, long before many files do. */
	@Test
	void theFolderStaysWithinItsLimitWhateverIsWritten() throws Exception {
		DiskCache.use(this.folder);
		DiskCache.write("test", DiskCacheTest.KEY, DiskCacheTest::content);
		DiskCache.await();
		fill(0, 11, 10 << 20);
		final Random random = new Random(6);
		for (int iii = 0; iii < 5; iii++) {
			final byte[] large = new byte[6 << 20];
			random.nextBytes(large);
			final byte[] key = DiskCache.digest().digest(new byte[] { 9, (byte) iii });
			DiskCache.write("test", key, () -> large);
			DiskCache.await();
			assertTrue(total() <= DiskCache.MAX_TOTAL, "after " + (iii + 1) + " it holds " + total());
			assertArrayEquals(large, DiskCache.read("test", key), "the last one stays");
		}
		assertTrue(Files.exists(this.folder.resolve(DiskCacheTest.name(10))) || files().size() > 6, "it is not emptied: " + files());
	}
}
