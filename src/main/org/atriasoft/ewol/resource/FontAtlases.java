package org.atriasoft.ewol.resource;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.internal.DiskCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The letters of the fonts that no text shows now: prepared by other threads before a text asks for them, or left by texts that
 * are gone. A {@link ResourceTexturedFont} takes its own here and gives it back at its end, so that a page that opens again draws
 * no letter again.
 * <p>
 * A picture not there is read from the disk when the application keeps them there ({@code Ewol.cacheOnDisk()}), else drawn.
 */
final class FontAtlases {
	private static final Logger LOGGER = LoggerFactory.getLogger(FontAtlases.class);
	private static final String KIND = "font";
	/** To be changed when what is written changes. */
	private static final int VERSION = 1;
	/** What the pictures that nobody shows may take; those not used for the longest time leave first. */
	private static final long MAX_IDLE_BYTES = 32L << 20;
	/** After a letter was added, the time in which others may follow, before the picture is written again. */
	private static final int SAVE_AFTER_SECONDS = 2;

	/** Threads that end when idle; there is one for each file or each size being made, never one that waits for a turn. */
	static final ExecutorService BEHIND = new ThreadPoolExecutor(0, Integer.MAX_VALUE, 5, TimeUnit.SECONDS, new SynchronousQueue<>(), task -> {
		final Thread thread = new Thread(task, "ewol-font");
		thread.setDaemon(true);
		return thread;
	});

	/** By name, guarded by itself. */
	private static final Map<String, FontAtlas> IDLE = new LinkedHashMap<>();
	/** Being prepared, guarded by {@link #IDLE}. */
	private static final Map<String, CompletableFuture<FontAtlas>> COMING = new HashMap<>();

	/** What the letters depend on beside the files, made at the first one: null when it cannot be told. */
	private static final class Renderer {
		private static final byte[] VERSION = Renderer.version();

		private static byte[] version() {
			final MessageDigest digest = DiskCache.digest();
			digest.update((byte) FontAtlases.VERSION);
			digest.update(System.getProperty("java.runtime.version", "").getBytes(StandardCharsets.UTF_8));
			final boolean known = DiskCache.addCode(digest, SvgFont.class, "SvgFont.class", "SvgFontLoader.class", "font/Glyph.class",
					"raster/GlyphRenderer.class", "raster/GlyphRaster.class", "internal/SvgPathParser.class")
					&& DiskCache.addCode(digest, FontAtlas.class, "FontAtlas.class", "FontFaces.class", "ResourceFontSvg.class", "font/GlyphProperty.class");
			return known ? digest.digest() : null;
		}
	}

	private FontAtlases() {}

	private static String name(final Uri font) {
		return font.toString();
	}

	private static int number(final Uri font, final String property, final int otherwise) {
		final String value = font.getProperty(property);
		return value == null ? otherwise : Integer.parseInt(value);
	}

	/**
	 * The letters of a font at a size, for the only one that shows them: prepared, left by another, read from the disk or drawn
	 * now. Waits for those being prepared.
	 * @param font the file of the regular style, with the size and the empty room as properties
	 * @return the letters
	 * @throws IllegalStateException for a font that cannot be used
	 */
	static FontAtlas take(final Uri font) {
		final String name = FontAtlases.name(font);
		final CompletableFuture<FontAtlas> coming;
		synchronized (FontAtlases.IDLE) {
			final FontAtlas idle = FontAtlases.IDLE.remove(name);
			if (idle != null) {
				return idle;
			}
			coming = FontAtlases.COMING.get(name);
		}
		if (coming != null) {
			try {
				coming.join();
			} catch (final CompletionException ex) {
				LOGGER.debug("The letters of {} were not prepared", name, ex);
			}
			synchronized (FontAtlases.IDLE) {
				final FontAtlas prepared = FontAtlases.IDLE.remove(name);
				if (prepared != null) {
					return prepared;
				}
			}
		}
		return FontAtlases.make(font);
	}

	/**
	 * Take back the letters nobody shows any more.
	 * @param font what {@link #take} was asked
	 * @param letters what it gave
	 */
	static void giveBack(final Uri font, final FontAtlas letters) {
		synchronized (FontAtlases.IDLE) {
			FontAtlases.IDLE.remove(FontAtlases.name(font));
			FontAtlases.IDLE.put(FontAtlases.name(font), letters);
			long bytes = 0;
			for (final FontAtlas one : FontAtlases.IDLE.values()) {
				bytes += one.bytes();
			}
			final Iterator<FontAtlas> eldest = FontAtlases.IDLE.values().iterator();
			while (bytes > FontAtlases.MAX_IDLE_BYTES) {
				bytes -= eldest.next().bytes();
				eldest.remove();
			}
		}
	}

	/**
	 * Have the letters of a font at a size there before a text asks for them, on another thread.
	 * @param font the file of the regular style, with the size and the empty room as properties
	 * @param more letters beside the usual ones
	 * @return ends once they are there; a font that cannot be used ends it as well, the text that asks for it says why
	 */
	static CompletableFuture<Void> prepare(final Uri font, final String more) {
		final String name = FontAtlases.name(font);
		final CompletableFuture<FontAtlas> mine = new CompletableFuture<>();
		final CompletableFuture<FontAtlas> before;
		synchronized (FontAtlases.IDLE) {
			before = FontAtlases.COMING.get(name);
			if (before == null) {
				FontAtlases.COMING.put(name, mine);
			}
		}
		if (before != null) {
			// more letters than the first time: added to what the first one makes
			return before.handle((_, _) -> null).thenCompose(_ -> more.isEmpty() ? CompletableFuture.completedFuture(null) : FontAtlases.prepare(font, more));
		}
		FontAtlases.BEHIND.execute(() -> {
			FontAtlas letters = null;
			Throwable failure = null;
			try {
				synchronized (FontAtlases.IDLE) {
					letters = FontAtlases.IDLE.remove(name);
				}
				if (letters == null) {
					letters = FontAtlases.make(font);
				}
				if (letters.add(more, FontAtlases.BEHIND) != FontAtlas.Change.NONE) {
					FontAtlases.save(font, letters);
				}
			} catch (final RuntimeException | Error ex) {
				LOGGER.debug("The letters of {} are not prepared", name, ex);
				failure = ex;
			}
			synchronized (FontAtlases.IDLE) {
				if (letters != null) {
					FontAtlases.giveBack(font, letters);
				}
				FontAtlases.COMING.remove(name);
			}
			if (failure == null) {
				mine.complete(letters);
			} else {
				mine.completeExceptionally(failure);
			}
		});
		return mine.handle((_, _) -> null);
	}

	private static FontAtlas make(final Uri font) {
		final int size = FontAtlases.number(font, "size", 25);
		final int pad = Math.max(0, FontAtlases.number(font, "pad", 0));
		final FontFaces faces = new FontFaces(font);
		final byte[] key = DiskCache.isOn() ? FontAtlases.key(faces, size, pad) : null;
		final byte[] stored = key == null ? null : DiskCache.read(FontAtlases.KIND, key);
		final FontAtlas read = stored == null ? null : FontAtlas.read(stored, faces, size, pad);
		if (read != null) {
			LOGGER.debug("The letters of {} are read from the disk", font);
			read.key = key;
			return read;
		}
		final FontAtlas drawn = FontAtlas.draw(faces, size, pad, FontAtlases.BEHIND);
		drawn.key = key;
		FontAtlases.save(font, drawn);
		return drawn;
	}

	/** Have the letters written again, once no other one was added for a moment. */
	static void saveLater(final Uri font, final FontAtlas letters) {
		if (!DiskCache.isOn()) {
			return;
		}
		final int count = letters.count();
		CompletableFuture.delayedExecutor(FontAtlases.SAVE_AFTER_SECONDS, TimeUnit.SECONDS, FontAtlases.BEHIND).execute(() -> {
			if (letters.count() == count) {
				FontAtlases.save(font, letters);
			}
		});
	}

	/**
	 * Keep the letters on the disk under the key they were made with. Not when a file of the font was replaced since: they may come
	 * from the old one, the new one, or both; nor when a file could not be read, which the next start may do.
	 */
	private static void save(final Uri font, final FontAtlas letters) {
		if (letters.key != null && letters.isWhole()
				&& Arrays.equals(letters.key, FontAtlases.key(new FontFaces(font), letters.size, letters.pad))) {
			DiskCache.write(FontAtlases.KIND, letters.key, letters::write);
		}
	}

	/** What names the letters on the disk: all that makes them. Null when some of it cannot be told. */
	private static byte[] key(final FontFaces faces, final int size, final int pad) {
		if (Renderer.VERSION == null) {
			return null;
		}
		final MessageDigest digest = DiskCache.digest();
		digest.update(Renderer.VERSION);
		digest.update(ByteBuffer.allocate(8).putInt(size).putInt(pad).array());
		for (int iii = 0; iii < FontFaces.MODES; iii++) {
			final Uri file = faces.file(iii);
			digest.update((byte) (file == null ? 0 : 1));
			if (file != null) {
				final byte[] content = FontFiles.digest(file);
				if (content == null) {
					return null;
				}
				digest.update(content);
			}
		}
		return digest.digest();
	}

	/** Forget the pictures nobody shows (for the tests). */
	static void clear() {
		synchronized (FontAtlases.IDLE) {
			FontAtlases.IDLE.clear();
		}
	}
}
