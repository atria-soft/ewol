package org.atriasoft.ewol.internal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import org.atriasoft.gale.platform.CacheDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What ewol draws once and finds again at the next start: the letters of the fonts, the pictures of the icons (INTERNAL: an
 * application turns it on with {@code Ewol.cacheOnDisk()}). Off by default: then nothing is read nor written.
 * <p>
 * A file is named after its key, the digest of all that makes its content: another version of a font, of the code that draws or
 * of Java looks for another file. Nothing read is trusted: a file that is cut, too large, changed or of another version counts as
 * absent, and is written again. A file is written beside and then moved, so that two programs that start at once each find a whole
 * one or none. The folder is kept under {@link #MAX_TOTAL} bytes, the files not used for the longest time leaving first.
 * <p>
 * Every method may be called from any thread; the files are written by a thread of their own.
 */
public final class DiskCache {
	private static final Logger LOGGER = LoggerFactory.getLogger(DiskCache.class);
	/** The system property: {@code off}, or the folder of the cache; it wins over what the application asks. */
	public static final String PROPERTY = "ewol.cache";
	private static final String OFF = "off";
	private static final String SUFFIX = ".bin";
	private static final String TEMPORARY = ".tmp";
	/** The names of its files: nothing else of the folder, which may be shared, is ever deleted. */
	private static final Pattern OURS = Pattern.compile("[a-z]+-[0-9a-f]{64}\\.bin(?:.*\\.tmp)?");

	/** Largest file read or written. */
	static final int MAX_FILE = 32 << 20;
	/** Largest content of a file, once inflated. */
	static final int MAX_CONTENT = 96 << 20;
	/** What the folder may hold. */
	static final long MAX_TOTAL = 128L << 20;
	private static final int MAX_FILES = 8192;
	/** The folder is looked through before the first file written in it, then each time so many files or bytes were. */
	private static final int PURGE_FILES = 512;
	private static final long PURGE_BYTES = 16L << 20;
	/** A temporary file is left by a writer that was killed once it is this old. */
	private static final Duration STALE = Duration.ofHours(1);
	/** A file read says so (its date) when the last time is older than this. */
	private static final Duration TOUCH = Duration.ofDays(1);

	private static final byte[] MAGIC = "EWOLCACH".getBytes(StandardCharsets.US_ASCII);
	private static final int VERSION = 1;
	private static final int DIGEST = 32;
	/** The magic, the version, the key, the length of the content, the digest of what follows. */
	static final int HEADER = DiskCache.MAGIC.length + Integer.BYTES + DiskCache.DIGEST + Integer.BYTES + DiskCache.DIGEST;

	/** How many contents are asked to be written and are not yet. */
	private static final AtomicInteger PENDING = new AtomicInteger();
	/** One thread that ends when idle; what is asked past the queue is not kept. */
	private static final ThreadPoolExecutor WRITER = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1024), task -> {
		final Thread thread = new Thread(task, "ewol-cache");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	}, (_, _) -> DiskCache.PENDING.decrementAndGet());

	static {
		DiskCache.WRITER.allowCoreThreadTimeOut(true);
	}

	/** The folder, null when the cache is off. */
	private static volatile Path folder = DiskCache.asked();
	private static final AtomicBoolean FAILURE_TOLD = new AtomicBoolean();
	/** The folder looked through last, and what was written in it since (the three, writer thread only). */
	private static Path looked = null;
	private static int filesSince = 0;
	private static long bytesSince = 0;

	private DiskCache() {}

	/** The folder of the system property, null without one. */
	private static Path asked() {
		final String property = System.getProperty(DiskCache.PROPERTY);
		if (property == null || property.isBlank() || DiskCache.OFF.equalsIgnoreCase(property.strip())) {
			return null;
		}
		try {
			return Path.of(property.strip());
		} catch (final InvalidPathException ex) {
			LOGGER.warn("The folder of -D{} is no path: nothing is kept on disk", DiskCache.PROPERTY, ex);
			return null;
		}
	}

	/** Keep under the cache folder of the platform ({@link CacheDirectory}). */
	public static void use() {
		DiskCache.use(CacheDirectory.of("atriasoft", "ewol"));
	}

	/**
	 * Keep in a folder, made when the first file is written. The system property {@link #PROPERTY} wins.
	 * @param directory the folder, null to keep nothing
	 */
	public static void use(final Path directory) {
		final String property = System.getProperty(DiskCache.PROPERTY);
		DiskCache.folder = property == null || property.isBlank() ? directory : DiskCache.asked();
	}

	/**
	 * @return whether something is kept on disk
	 */
	public static boolean isOn() {
		return DiskCache.folder != null;
	}

	/**
	 * Read what was kept.
	 * @param kind what it is, the start of the name of the file (letters only)
	 * @param key its key ({@link #digest()})
	 * @return the content, null when there is none that can be trusted
	 */
	public static byte[] read(final String kind, final byte[] key) {
		final Path directory = DiskCache.folder;
		if (directory == null) {
			return null;
		}
		final Path file = directory.resolve(DiskCache.fileName(kind, key));
		try (InputStream input = Files.newInputStream(file)) {
			// one byte more than allowed tells a file that is too large, whatever its size is said to be
			final byte[] bytes = input.readNBytes(DiskCache.MAX_FILE + 1);
			final byte[] content = DiskCache.open(bytes, key);
			if (content == null) {
				LOGGER.debug("{} is not used: cut, changed or of another version", file);
				return null;
			}
			DiskCache.touch(file);
			return content;
		} catch (final NoSuchFileException _) {
			return null;
		} catch (final IOException | RuntimeException ex) {
			LOGGER.debug("{} cannot be read: it will be made again", file, ex);
			return null;
		}
	}

	/**
	 * Keep something for the next start, behind the caller: a failure is said once in the log and changes nothing else.
	 * @param kind what it is, the start of the name of the file (letters only)
	 * @param key its key ({@link #digest()})
	 * @param content gives what to keep, on the thread that writes; null to keep nothing after all
	 */
	public static void write(final String kind, final byte[] key, final Supplier<byte[]> content) {
		final Path directory = DiskCache.folder;
		if (directory == null) {
			return;
		}
		DiskCache.PENDING.incrementAndGet();
		DiskCache.WRITER.execute(() -> {
			try {
				final byte[] raw = content.get();
				if (raw == null || raw.length > DiskCache.MAX_CONTENT) {
					return;
				}
				final byte[] file = DiskCache.close(raw, key);
				if (file.length <= DiskCache.MAX_FILE) {
					DiskCache.put(directory, DiskCache.fileName(kind, key), file);
				}
			} catch (final IOException | RuntimeException ex) {
				if (DiskCache.FAILURE_TOLD.compareAndSet(false, true)) {
					LOGGER.warn("Nothing can be kept in {}: the letters and the icons are drawn again at each start", directory, ex);
				}
			} finally {
				DiskCache.PENDING.decrementAndGet();
			}
		});
	}

	/**
	 * Wait until what was asked to be written is (for the tests, and for a program that ends at once).
	 * @throws InterruptedException when the thread is interrupted
	 */
	public static void await() throws InterruptedException {
		while (DiskCache.PENDING.get() > 0) {
			Thread.sleep(2);
		}
	}

	/** @return an empty digest, to be fed with all that makes a content */
	public static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (final NoSuchAlgorithmException ex) {
			throw new IllegalStateException("every Java has SHA-256", ex);
		}
	}

	/**
	 * Feed a digest with the code of classes, by which another version of what draws finds no picture of this one.
	 * @param digest the digest
	 * @param beside a class of the same library
	 * @param names the files of the classes, from the package of {@code beside}
	 * @return false when one is not found: its version is not known, so nothing can be kept
	 */
	public static boolean addCode(final MessageDigest digest, final Class<?> beside, final String... names) {
		for (final String name : names) {
			try (InputStream code = beside.getResourceAsStream(name)) {
				if (code == null) {
					LOGGER.debug("The code of {} is not found beside {}", name, beside);
					return false;
				}
				digest.update(code.readAllBytes());
			} catch (final IOException ex) {
				LOGGER.debug("The code of {} cannot be read", name, ex);
				return false;
			}
		}
		return true;
	}

	private static String fileName(final String kind, final byte[] key) {
		return kind + "-" + HexFormat.of().formatHex(key) + DiskCache.SUFFIX;
	}

	/** The content of a file, null when anything of it is not as it was written. */
	static byte[] open(final byte[] file, final byte[] key) {
		if (file.length <= DiskCache.HEADER || file.length > DiskCache.MAX_FILE) {
			return null;
		}
		final ByteBuffer in = ByteBuffer.wrap(file);
		final byte[] magic = new byte[DiskCache.MAGIC.length];
		in.get(magic);
		final int version = in.getInt();
		final byte[] itsKey = new byte[DiskCache.DIGEST];
		in.get(itsKey);
		final int length = in.getInt();
		final byte[] sum = new byte[DiskCache.DIGEST];
		in.get(sum);
		if (!Arrays.equals(magic, DiskCache.MAGIC) || version != DiskCache.VERSION || !Arrays.equals(itsKey, key) || length <= 0
				|| length > DiskCache.MAX_CONTENT) {
			return null;
		}
		final MessageDigest digest = DiskCache.digest();
		digest.update(file, DiskCache.HEADER, file.length - DiskCache.HEADER);
		if (!Arrays.equals(sum, digest.digest())) {
			return null;
		}
		final byte[] content = new byte[length];
		try (Inflater inflater = new Inflater()) {
			inflater.setInput(file, DiskCache.HEADER, file.length - DiskCache.HEADER);
			int at = 0;
			while (at < length) {
				final int count = inflater.inflate(content, at, length - at);
				if (count == 0) {
					return null;
				}
				at += count;
			}
			return inflater.finished() || inflater.inflate(new byte[1]) == 0 && inflater.finished() ? content : null;
		} catch (final DataFormatException _) {
			return null;
		}
	}

	/** The bytes of a file. */
	static byte[] close(final byte[] content, final byte[] key) {
		final ByteArrayOutputStream packed = new ByteArrayOutputStream(content.length / 4 + 64);
		try (Deflater deflater = new Deflater(Deflater.BEST_SPEED)) {
			deflater.setInput(content);
			deflater.finish();
			final byte[] buffer = new byte[16384];
			while (!deflater.finished()) {
				packed.write(buffer, 0, deflater.deflate(buffer));
			}
		}
		final byte[] body = packed.toByteArray();
		return ByteBuffer.allocate(DiskCache.HEADER + body.length).put(DiskCache.MAGIC).putInt(DiskCache.VERSION).put(key).putInt(content.length)
				.put(DiskCache.digest().digest(body)).put(body).array();
	}

	private static void put(final Path directory, final String name, final byte[] bytes) throws IOException {
		Files.createDirectories(directory);
		DiskCache.makeRoom(directory, bytes.length);
		final Path beside = Files.createTempFile(directory, name, DiskCache.TEMPORARY);
		try {
			Files.write(beside, bytes);
			try {
				Files.move(beside, directory.resolve(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (final AtomicMoveNotSupportedException _) {
				Files.move(beside, directory.resolve(name), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(beside);
		}
		DiskCache.filesSince++;
		DiskCache.bytesSince += bytes.length;
	}

	/**
	 * Before a file is written: look through the folder when what was written since the last time could bring it over its limits. What
	 * it leaves has room for this file and for all those written until the next time.
	 */
	private static void makeRoom(final Path directory, final long length) throws IOException {
		if (directory.equals(DiskCache.looked) && DiskCache.filesSince < DiskCache.PURGE_FILES
				&& DiskCache.bytesSince + length <= DiskCache.PURGE_BYTES) {
			return;
		}
		DiskCache.purge(directory, DiskCache.MAX_TOTAL - DiskCache.PURGE_BYTES - length, DiskCache.MAX_FILES - DiskCache.PURGE_FILES, Instant.now());
		DiskCache.looked = directory;
		DiskCache.filesSince = 0;
		DiskCache.bytesSince = 0;
	}

	private static void touch(final Path file) throws IOException {
		final Instant now = Instant.now();
		if (Files.getLastModifiedTime(file).toInstant().plus(DiskCache.TOUCH).isBefore(now)) {
			try {
				Files.setLastModifiedTime(file, FileTime.from(now));
			} catch (final IOException ex) {
				LOGGER.debug("{} does not tell that it was used", file, ex);
			}
		}
	}

	/** A file of the folder. */
	private record Kept(Path file, long size, Instant used) {}

	/** Delete what killed writers left, then the files not used for the longest time when the folder holds too much. */
	static void purge(final Path directory, final long most, final int files, final Instant now) throws IOException {
		final List<Kept> kept = new ArrayList<>();
		long total = 0;
		try (DirectoryStream<Path> all = Files.newDirectoryStream(directory)) {
			for (final Path file : all) {
				final String name = file.getFileName().toString();
				if (!DiskCache.OURS.matcher(name).matches()) {
					continue;
				}
				final boolean temporary = name.endsWith(DiskCache.TEMPORARY);
				try {
					final BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
					final Instant used = attributes.lastModifiedTime().toInstant();
					if (!attributes.isRegularFile()) {
						continue;
					}
					if (!temporary) {
						kept.add(new Kept(file, attributes.size(), used));
						total += attributes.size();
					} else if (used.plus(DiskCache.STALE).isBefore(now)) {
						Files.deleteIfExists(file);
					}
				} catch (final IOException ex) {
					// another program that purges the same folder may have deleted it
					LOGGER.debug("{} is passed over", file, ex);
				}
			}
		}
		if (total <= most && kept.size() <= files) {
			return;
		}
		kept.sort(Comparator.comparing(Kept::used));
		// well under the limit, for the next file not to purge again
		int left = kept.size();
		for (final Kept one : kept) {
			if (total <= most / 4 * 3 && left <= files / 4 * 3) {
				break;
			}
			try {
				Files.deleteIfExists(one.file());
				total -= one.size();
				left--;
			} catch (final IOException ex) {
				// another program reads it, on a system that keeps it for that: the next one leaves instead
				LOGGER.debug("{} stays", one.file(), ex);
			}
		}
	}
}
