package org.atriasoft.ewol.resource;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.resource.font.FontMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The four styles of a font ({@link FontMode}): the file of each one, and those without a file, drawn from another one's letters
 * made bold or slanted. The files are read when a letter is to be drawn, not before.
 */
final class FontFaces {
	private static final Logger LOGGER = LoggerFactory.getLogger(FontFaces.class);
	static final int MODES = 4;

	/** The file of the regular style, with its properties. */
	final Uri base;
	/** By mode, null without a file. */
	private final Uri[] files = new Uri[MODES];
	private final FontMode[] wrapping = new FontMode[MODES];
	private final int reference;
	/** By mode, all of them once read; null before. Written under the lock of this. */
	private volatile SvgFont[] fonts = null;
	private final boolean[] syntheticBold = new boolean[MODES];
	private final boolean[] syntheticItalic = new boolean[MODES];
	private boolean whole = true;

	/**
	 * Look for the files, none is read.
	 * @param base the file of the regular style
	 */
	FontFaces(final Uri base) {
		this.base = base;
		find(FontMode.REGULAR, base);
		find(FontMode.BOLD, beside("Bold.svg"));
		find(FontMode.ITALIC, beside("Oblique.svg"));
		find(FontMode.BOLD_ITALIC, beside("BoldOblique.svg"));
		int first = FontMode.REGULAR.getValue();
		for (int iii = MODES - 1; iii >= 0; iii--) {
			if (this.files[iii] != null) {
				first = iii;
			}
		}
		this.reference = first;
		for (int iii = 0; iii < MODES; iii++) {
			this.wrapping[iii] = FontMode.get(this.files[iii] != null ? iii : first);
		}
	}

	private Uri beside(final String end) {
		return new Uri(this.base.getGroup(), this.base.getPath().replace(".svg", end), this.base.getproperties());
	}

	private void find(final FontMode mode, final Uri file) {
		if (file.exist()) {
			this.files[mode.getValue()] = file;
		}
	}

	/** @return the file of a mode, null without one */
	Uri file(final int mode) {
		return this.files[mode];
	}

	/** @return the mode that has a file for this one */
	FontMode wrapping(final int mode) {
		return this.wrapping[mode];
	}

	/** @return whether {@link #fonts} answers at once; never waits itself */
	boolean isRead() {
		if (this.fonts != null) {
			return true;
		}
		for (final Uri file : this.files) {
			if (file != null && !FontFiles.isRead(file)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The font of each mode, read all at once if they are not yet.
	 * @param behind reads those that the caller does not read itself
	 * @return by mode, none is null
	 * @throws IllegalStateException when the first one is no font
	 */
	synchronized SvgFont[] fonts(final Executor behind) {
		if (this.fonts != null) {
			return this.fonts;
		}
		final Map<Integer, CompletableFuture<SvgFont>> coming = new HashMap<>();
		for (int iii = 0; iii < MODES; iii++) {
			final Uri file = this.files[iii];
			if (file != null && iii != this.reference) {
				coming.put(iii, CompletableFuture.supplyAsync(() -> FontFiles.read(file), behind));
			}
		}
		final SvgFont[] read = new SvgFont[MODES];
		final Uri first = this.files[this.reference];
		read[this.reference] = first == null ? null : FontFiles.read(first);
		coming.forEach((mode, font) -> {
			try {
				read[mode] = font.join();
			} catch (final CompletionException ex) {
				LOGGER.debug("The font [{}] '{}' stopped its reading", mode, this.files[mode], ex);
			}
			if (read[mode] == null) {
				this.whole = false;
				LOGGER.error("Cannot load the font [{}] '{}': its letters are made from '{}'", mode, this.files[mode], first);
			}
		});
		if (read[this.reference] == null) {
			// a file that is not an SVG font: refused as a font with a wrong cap-height is, the text takes the next font of
			// its font-family or the font of the configuration
			throw new IllegalStateException("the font '" + this.base + "' can not be read: it is not used");
		}
		for (int iii = 0; iii < MODES; iii++) {
			if (read[iii] == null) {
				final FontMode mode = FontMode.get(iii);
				read[iii] = read[this.reference];
				this.syntheticBold[iii] = mode == FontMode.BOLD || mode == FontMode.BOLD_ITALIC;
				this.syntheticItalic[iii] = mode == FontMode.ITALIC || mode == FontMode.BOLD_ITALIC;
			}
		}
		this.fonts = read;
		return read;
	}

	/** @return false once a file that is there could not be read: its style is made from another one */
	synchronized boolean isWhole() {
		return this.whole;
	}

	/** @return whether the letters of a mode are made bold; known once {@link #fonts} answered */
	synchronized boolean isMadeBold(final int mode) {
		return this.syntheticBold[mode];
	}

	/** @return whether the letters of a mode are slanted; known once {@link #fonts} answered */
	synchronized boolean isMadeItalic(final int mode) {
		return this.syntheticItalic[mode];
	}
}
