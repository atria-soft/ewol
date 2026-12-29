package org.atriasoft.ewol.resource;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.stream.IntStream;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.esvg.font.Glyph;
import org.atriasoft.esvg.raster.GlyphRaster;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.resource.font.GlyphProperty;

/**
 * The picture of the letters of a font at one size, and the measures of each: what a {@link ResourceTexturedFont} sends to the
 * graphics card. It needs no card and no window, so any thread may make one ({@link FontAtlases}); it is written to the disk and
 * read back whole.
 * <p>
 * The four styles share one place in the picture, each in a channel of its own. The letters are drawn several at a time, then
 * put in the picture one after the other, always in the same order: the picture does not depend on the threads.
 * <p>
 * Thread safety: every method locks this. What a resource holds is only changed by the thread of the window.
 */
final class FontAtlas {
	private static final int MODES = FontFaces.MODES;
	/** First character not drawn beforehand (characters 0x20..0x7E are, at index code - 0x1F, after the one of the unknown letter). */
	static final int FIRST_DYNAMIC_CHAR = 0x7F;
	private static final int FIRST_DYNAMIC_INDEX = FIRST_DYNAMIC_CHAR - 0x1F;
	/**
	 * The most a line of a font may be high, in times its size: a common font is 1.2 to 1.6 times. Past it, the font is
	 * refused (its letters would fill the memory).
	 */
	private static final int MAX_HEIGHT_RATIO = 4;
	/** The largest picture kept on disk, in pixels, and its largest side. */
	private static final int MAX_PIXELS = 16 << 20;
	private static final int MAX_SIDE = 16384;
	/** Under this many letters at once, no other thread is worth waking. */
	private static final int FEW = 4;

	/** What adding letters changed. */
	enum Change {
		/** Nothing to draw: the font has none of them. */
		NONE,
		/** New letters in the picture, the others where they were. */
		DRAWN,
		/** The picture is higher: every letter has other coordinates in it. */
		GROWN
	}

	/** A letter in the four styles, not in the picture yet. */
	private record Drawn(GlyphProperty[] glyphs, GlyphRaster[] rasters, int width, int height) {}

	private final FontFaces faces;
	final int size;
	/** Empty pixels kept around each letter. */
	final int pad;
	final int[] height = new int[MODES];
	/** Where the next letter goes (the first one alone is used). */
	final Vector2i[] lastGlyphPos = new Vector2i[MODES];
	final int[] lastRawHeigh = new int[MODES];
	final List<GlyphProperty>[] listElement;
	/** Per mode, unicode value of a letter added after the ASCII set to its index in {@link #listElement} (first one wins). */
	private final List<Map<Integer, Integer>> extraGlyphIndex = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
	private BufferedImage image;
	/**
	 * What names the letters on the disk, made with the files they come from ({@link FontAtlases}, before another thread sees them):
	 * null when they are not kept there.
	 */
	byte[] key = null;

	@SuppressWarnings("unchecked")
	private FontAtlas(final FontFaces faces, final int size, final int pad) {
		this.faces = faces;
		this.size = size;
		this.pad = pad;
		this.listElement = new ArrayList[MODES];
		for (int iii = 0; iii < MODES; iii++) {
			this.listElement[iii] = new ArrayList<>();
			this.lastGlyphPos[iii] = Vector2i.ONE;
		}
	}

	private static int widthFor(final int size) {
		// TODO : basic font use 512 is better ... == > maybe estimate it with the dpi
		return FMath.nextP2(256 * size / 10);
	}

	/**
	 * Draw the usual letters of a font.
	 * @param faces its files, read if they are not yet
	 * @param size its size
	 * @param pad the empty pixels around each letter
	 * @param behind reads the files the caller does not read itself
	 * @return the letters 0x20 to 0x7E
	 * @throws IllegalStateException for a file that is no font, or whose letters are far too large for their size
	 */
	static FontAtlas draw(final FontFaces faces, final int size, final int pad, final Executor behind) {
		final FontAtlas out = new FontAtlas(faces, size, pad);
		final SvgFont[] fonts = faces.fonts(behind);
		for (int iii = 0; iii < MODES; iii++) {
			out.height[iii] = fonts[iii].calculateFontRealHeight(size);
			if (out.height[iii] > MAX_HEIGHT_RATIO * Math.max(size, 4)) {
				// esvg sizes a glyph from the cap-height of the font: a wrong one makes letters ten times too big, and
				// an atlas of them takes the whole memory
				throw new IllegalStateException("the font '" + faces.file(iii) + "' draws a line " + out.height[iii]
						+ " px high at the size " + size + " (a wrong cap-height in its font-face?): it is not used");
			}
		}
		out.image = new BufferedImage(FontAtlas.widthFor(size), 32, BufferedImage.TYPE_INT_ARGB);
		// the one of the unknown letter first
		out.put(IntStream.concat(IntStream.of(0), IntStream.range(0x20, FIRST_DYNAMIC_CHAR)).toArray(), behind);
		return out;
	}

	/** @return the picture: another one once letters were added */
	synchronized BufferedImage image() {
		return this.image;
	}

	/** @return whether a letter it lacks can be added at once: the files of the font are read */
	boolean canAdd() {
		return this.faces.isRead();
	}

	/** @return false when a style is made from another one because its file could not be read */
	boolean isWhole() {
		return this.faces.isWhole();
	}

	/** Read the files of the font if they are not yet: a letter can then be added at once. Does not lock this. */
	void readFiles(final Executor behind) {
		this.faces.fonts(behind);
	}

	/** @return the mode that has a file of its own for this one */
	FontMode wrapping(final FontMode mode) {
		return this.faces.wrapping(mode.getValue());
	}

	/**
	 * Add those of the letters that are not there.
	 * @param letters the letters
	 * @param behind reads the files of the font if they are not yet
	 * @return what it changed
	 */
	synchronized Change add(final String letters, final Executor behind) {
		final int[] missing = letters.chars().distinct().filter(letter -> letter >= FIRST_DYNAMIC_CHAR && !has(letter)).toArray();
		return missing.length == 0 ? Change.NONE : put(missing, behind);
	}

	/** Whether a letter was looked for in the font already, found or not. */
	synchronized boolean has(final int letter) {
		return letter < FIRST_DYNAMIC_CHAR || this.extraGlyphIndex.get(0).containsKey(letter);
	}

	/** Whether all the letters of a text were looked for in the font already. */
	synchronized boolean hasAll(final String letters) {
		return letters.chars().allMatch(this::has);
	}

	/** Draws letters, then puts them in the picture in their order. */
	private Change put(final int[] letters, final Executor behind) {
		final SvgFont[] fonts = this.faces.fonts(behind);
		final IntStream all = IntStream.of(letters);
		final List<Drawn> drawn = (letters.length > FEW ? all.parallel() : all).mapToObj(letter -> draw(fonts, letter)).toList();
		Change change = Change.NONE;
		for (final Drawn one : drawn) {
			final Change its = place(one);
			change = its.compareTo(change) > 0 ? its : change;
		}
		return change;
	}

	/** A letter in the four styles; touches nothing of this. */
	private Drawn draw(final SvgFont[] fonts, final int letter) {
		final GlyphProperty[] glyphs = new GlyphProperty[MODES];
		final GlyphRaster[] rasters = new GlyphRaster[MODES];
		int width = 0;
		int high = 0;
		for (int iii = 0; iii < MODES; iii++) {
			final SvgFont font = fonts[iii];
			final Glyph glyph = font.getGlyphNullIfMissing(letter);
			if (glyph == null) {
				glyphs[iii] = new GlyphProperty(font, letter, this.size);
				continue;
			}
			glyphs[iii] = new GlyphProperty(font, glyph, this.size);
			final boolean bold = this.faces.isMadeBold(iii);
			final boolean italic = this.faces.isMadeItalic(iii);
			if (bold || italic) {
				// the renderer's own size for a letter made bold or slanted
				final Vector2i rasterSize = font.calculateRasterSize(glyph.getUnicodeValue(), this.size, bold, italic);
				if (rasterSize != null) {
					glyphs[iii].sizeTexture = rasterSize;
				}
			}
			width = Math.max(width, glyphs[iii].sizeTexture.x());
			high = Math.max(high, glyphs[iii].sizeTexture.y());
			rasters[iii] = font.render(glyph.getUnicodeValue(), this.size, bold, italic);
		}
		return new Drawn(glyphs, rasters, width, high);
	}

	/** Gives a letter its place, the same for the four styles. */
	private Change place(final Drawn one) {
		if (one.width() <= 0) {
			for (int iii = 0; iii < MODES; iii++) {
				append(iii, one.glyphs()[iii]);
			}
			return Change.NONE;
		}
		Change change = Change.DRAWN;
		// Check if we need to wrap to next line
		if (this.lastGlyphPos[0].x() + one.width() + 2 * this.pad + 3 > this.image.getWidth()) {
			this.lastGlyphPos[0] = new Vector2i(1, this.lastGlyphPos[0].y() + this.lastRawHeigh[0]);
			this.lastRawHeigh[0] = 0;
		}
		// Check if we need to grow the image vertically
		while (this.lastGlyphPos[0].y() + one.height() + 2 * this.pad + 3 > this.image.getHeight()) {
			grow();
			change = Change.GROWN;
		}
		final Vector2i at = this.lastGlyphPos[0].add(new Vector2i(this.pad, this.pad));
		for (int iii = 0; iii < MODES; iii++) {
			final GlyphProperty glyph = one.glyphs()[iii];
			if (glyph.exist()) {
				if (one.rasters()[iii] != null) {
					ResourceFontSvg.place(this.image, at, glyph, iii, one.rasters()[iii]);
				}
				glyph.texturePosStart = new Vector2f((float) at.x() / (float) this.image.getWidth(),
						(float) at.y() / (float) this.image.getHeight());
				glyph.texturePosSize = new Vector2f((float) glyph.sizeTexture.x() / this.image.getWidth(),
						(float) glyph.sizeTexture.y() / this.image.getHeight());
			}
			append(iii, glyph);
		}
		if (this.lastRawHeigh[0] < one.height() + 2 * this.pad) {
			this.lastRawHeigh[0] = one.height() + 2 * this.pad + 1;
		}
		this.lastGlyphPos[0] = this.lastGlyphPos[0].add(new Vector2i(one.width() + 2 * this.pad + 1, 0));
		return change;
	}

	/** Doubles the height of the picture. */
	private void grow() {
		final BufferedImage higher = new BufferedImage(this.image.getWidth(), this.image.getHeight() * 2, BufferedImage.TYPE_INT_ARGB);
		// the pixels as they are: a Graphics2D would drop the three styles that are under an alpha of 0
		higher.getRaster().setDataElements(0, 0, this.image.getRaster());
		this.image = higher;
		for (final List<GlyphProperty> glyphs : this.listElement) {
			for (final GlyphProperty glyph : glyphs) {
				glyph.texturePosStart = glyph.texturePosStart.multiply(new Vector2f(1.0f, 0.5f));
				glyph.texturePosSize = glyph.texturePosSize.multiply(new Vector2f(1.0f, 0.5f));
			}
		}
	}

	private void append(final int mode, final GlyphProperty glyph) {
		final int index = this.listElement[mode].size();
		this.listElement[mode].add(glyph);
		if (index >= FIRST_DYNAMIC_INDEX) {
			this.extraGlyphIndex.get(mode).putIfAbsent(glyph.getUnicodeValue(), index);
		}
	}

	/** @return how many letters were looked for in the font */
	synchronized int count() {
		return this.listElement[0].size();
	}

	/**
	 * Find a letter.
	 * @param letter the letter
	 * @param mode the style
	 * @return its index in {@link #listElement}, 0 when the font has none, -1 when it was not looked for yet
	 */
	synchronized int index(final char letter, final FontMode mode) {
		if (letter < 0x20) {
			return 0;
		}
		if (letter < FIRST_DYNAMIC_CHAR) {
			return letter - 0x1F;
		}
		final Integer found = this.extraGlyphIndex.get(mode.getValue()).get((int) letter);
		if (found == null) {
			return -1;
		}
		return this.listElement[mode.getValue()].get(found).exist() ? found : 0;
	}

	/** @return what it takes in memory, about */
	synchronized long bytes() {
		return 4L * this.image.getWidth() * this.image.getHeight() + 200L * MODES * count();
	}

	/**
	 * All of it, to be read by {@link #read}.
	 * @return the bytes, null when it is larger than what is worth keeping
	 */
	synchronized byte[] write() {
		final int width = this.image.getWidth();
		final int high = this.image.getHeight();
		if ((long) width * high > MAX_PIXELS || high > MAX_SIDE) {
			return null;
		}
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream(4 * width * high + 65536);
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.writeInt(this.size);
			out.writeInt(this.pad);
			for (final int one : this.height) {
				out.writeInt(one);
			}
			out.writeInt(this.lastGlyphPos[0].x());
			out.writeInt(this.lastGlyphPos[0].y());
			out.writeInt(this.lastRawHeigh[0]);
			out.writeInt(width);
			out.writeInt(high);
			final ByteBuffer pixels = ByteBuffer.allocate(4 * width * high);
			pixels.asIntBuffer().put((int[]) this.image.getRaster().getDataElements(0, 0, width, high, null));
			out.write(pixels.array());
			out.writeInt(count());
			for (final List<GlyphProperty> glyphs : this.listElement) {
				for (final GlyphProperty glyph : glyphs) {
					glyph.write(out);
				}
			}
		} catch (final IOException ex) {
			throw new IllegalStateException("writing in memory does not fail", ex);
		}
		return bytes.toByteArray();
	}

	/**
	 * Read what {@link #write} gave.
	 * @param bytes the bytes
	 * @param faces the files of the font, that are not read here
	 * @param size the size expected
	 * @param pad the empty pixels around each letter expected
	 * @return the letters, null when they are not all there and in their place
	 */
	static FontAtlas read(final byte[] bytes, final FontFaces faces, final int size, final int pad) {
		final FontAtlas out = new FontAtlas(faces, size, pad);
		try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
			if (in.readInt() != size || in.readInt() != pad) {
				return null;
			}
			for (int iii = 0; iii < MODES; iii++) {
				out.height[iii] = in.readInt();
				if (out.height[iii] < 0 || out.height[iii] > MAX_HEIGHT_RATIO * Math.max(size, 4)) {
					return null;
				}
			}
			out.lastGlyphPos[0] = new Vector2i(in.readInt(), in.readInt());
			out.lastRawHeigh[0] = in.readInt();
			final int width = in.readInt();
			final int high = in.readInt();
			if (width != FontAtlas.widthFor(size) || high < 32 || high > MAX_SIDE || Integer.bitCount(high) != 1
					|| (long) width * high > MAX_PIXELS || out.lastGlyphPos[0].x() < 1 || out.lastGlyphPos[0].x() > width
					|| out.lastGlyphPos[0].y() < 1 || out.lastGlyphPos[0].y() > high || out.lastRawHeigh[0] < 0 || out.lastRawHeigh[0] > high) {
				return null;
			}
			final byte[] raw = in.readNBytes(4 * width * high);
			if (raw.length != 4 * width * high) {
				return null;
			}
			final int[] pixels = new int[width * high];
			ByteBuffer.wrap(raw).asIntBuffer().get(pixels);
			out.image = new BufferedImage(width, high, BufferedImage.TYPE_INT_ARGB);
			out.image.getRaster().setDataElements(0, 0, width, high, pixels);
			final int count = in.readInt();
			if (count < FIRST_DYNAMIC_INDEX || count > FIRST_DYNAMIC_INDEX + Character.MAX_VALUE) {
				return null;
			}
			for (int mode = 0; mode < MODES; mode++) {
				for (int iii = 0; iii < count; iii++) {
					final GlyphProperty glyph = GlyphProperty.read(in, size, width, high);
					final int letter = glyph.getUnicodeValue();
					// every style holds the same letters, the usual ones first
					if (iii < FIRST_DYNAMIC_INDEX ? letter != (iii == 0 ? 0 : iii + 0x1F)
							: letter < FIRST_DYNAMIC_CHAR || mode > 0 && letter != out.listElement[0].get(iii).getUnicodeValue()) {
						return null;
					}
					out.append(mode, glyph);
				}
			}
			return in.read() < 0 ? out : null;
		} catch (final IOException _) {
			return null;
		}
	}

	@Override
	public String toString() {
		return this.faces.base + " " + this.size + " px " + Arrays.toString(this.height);
	}
}
