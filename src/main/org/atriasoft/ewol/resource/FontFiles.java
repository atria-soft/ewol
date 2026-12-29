package org.atriasoft.ewol.resource;

import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.internal.DiskCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The files of the fonts, each read once for all the sizes: a font of some thousand letters takes about a second to read, far
 * more than its letters take to draw. They are forgotten when the memory is short. Every method may be called from any thread;
 * those that ask for a file being read wait for it.
 */
final class FontFiles {
	private static final Logger LOGGER = LoggerFactory.getLogger(FontFiles.class);

	/** Guarded by itself. */
	private static final Map<String, SoftReference<SvgFont>> READ = new HashMap<>();
	/** Being read, guarded by {@link #READ}. */
	private static final Map<String, CompletableFuture<SvgFont>> COMING = new HashMap<>();
	private static final Map<String, byte[]> DIGESTS = new ConcurrentHashMap<>();

	private FontFiles() {}

	/** What names a file as it is now: its place, and for one that may be written over, its date and its size. */
	private static String key(final Uri file) {
		final StringBuilder key = new StringBuilder().append(file.getGroup()).append(':').append(file.getPath()).append("?lib=")
				.append(file.getProperty("lib"));
		if ("FILE".equals(file.getGroup())) {
			try {
				final Path path = Path.of(file.getPath());
				key.append('@').append(Files.getLastModifiedTime(path)).append(':').append(Files.size(path));
			} catch (final IOException | RuntimeException ex) {
				LOGGER.trace("The date of {} is not known", file, ex);
			}
		}
		return key.toString();
	}

	/**
	 * The font of a file.
	 * @param file the file, its other properties (the size) do not count
	 * @return the font, null when the file is no SVG font (the log says why)
	 */
	static SvgFont read(final Uri file) {
		final String key = FontFiles.key(file);
		final CompletableFuture<SvgFont> coming;
		final boolean mine;
		synchronized (FontFiles.READ) {
			final SoftReference<SvgFont> known = FontFiles.READ.get(key);
			final SvgFont font = known == null ? null : known.get();
			if (font != null) {
				return font;
			}
			mine = !FontFiles.COMING.containsKey(key);
			coming = FontFiles.COMING.computeIfAbsent(key, _ -> new CompletableFuture<>());
		}
		if (!mine) {
			return coming.join();
		}
		SvgFont font = null;
		try {
			font = SvgFont.load(file);
			return font;
		} catch (final RuntimeException ex) {
			// a measure of its font-face that esvg does not expect
			LOGGER.error("The font {} cannot be read", file, ex);
			return null;
		} finally {
			synchronized (FontFiles.READ) {
				if (font != null) {
					FontFiles.READ.put(key, new SoftReference<>(font));
				}
				FontFiles.COMING.remove(key);
			}
			coming.complete(font);
		}
	}

	/**
	 * Whether a font is there without a wait.
	 * @param file its file
	 * @return true when {@link #read} answers at once
	 */
	static boolean isRead(final Uri file) {
		synchronized (FontFiles.READ) {
			final SoftReference<SvgFont> known = FontFiles.READ.get(FontFiles.key(file));
			return known != null && known.get() != null;
		}
	}

	/**
	 * The digest of what a file holds, by which its letters are found again at the next start.
	 * @param file the file
	 * @return the digest, null when it cannot be read
	 */
	static byte[] digest(final Uri file) {
		final String key = FontFiles.key(file);
		final byte[] known = FontFiles.DIGESTS.get(key);
		if (known != null) {
			return known;
		}
		final MessageDigest digest = DiskCache.digest();
		try (InputStream input = Uri.getStream(file)) {
			if (input == null) {
				return null;
			}
			final byte[] buffer = new byte[65536];
			for (int count = input.read(buffer); count >= 0; count = input.read(buffer)) {
				digest.update(buffer, 0, count);
			}
		} catch (final IOException ex) {
			LOGGER.debug("The font {} cannot be read", file, ex);
			return null;
		}
		final byte[] made = digest.digest();
		FontFiles.DIGESTS.put(key, made);
		return made;
	}
}
