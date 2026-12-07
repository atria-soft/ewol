/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.resource.font.GlyphProperty;
import org.atriasoft.gale.resource.ResourceTexture2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ResourceTexturedFont extends ResourceTexture2 {
	private static final Logger LOGGER = LoggerFactory.getLogger(ResourceTexturedFont.class);

	private static final String CACHE_PREFIX = "__TEXTURED_FONT__>>";
	
	/**
	 * Get the textured font of {@code fontBaseUri} (with its size property),
	 * shared: the living one is kept (count of references + 1), otherwise it is
	 * built. Call {@link #release()} once when it is not used any more.
	 * @param fontBaseUri File of the regular font, with the size property.
	 * @return the textured font, or null without a file name or for a font refused ({@link #isUnusable(Uri)}, logged
	 *         once).
	 * @throws IllegalStateException if a resource of another type has this name.
	 */
	public static ResourceTexturedFont create(final Uri fontBaseUri) {
		if (fontBaseUri.isEmpty()) {
			LOGGER.error("Can not create a Texture Font without a filename: {}", fontBaseUri);
			return null;
		}
		final ResourceTexturedFont existing = keepExisting(CACHE_PREFIX + fontBaseUri.toString(),
				ResourceTexturedFont.class);
		if (existing != null) {
			return existing;
		}
		if (isUnusable(fontBaseUri)) {
			return null;
		}
		try {
			return new ResourceTexturedFont(fontBaseUri);
		} catch (final IllegalStateException ex) {
			if (!isUnusable(fontBaseUri)) {
				throw ex;
			}
			LOGGER.error("Can not use a font: {}", ex.getMessage());
			return null;
		}
	}
	
	// font is define for a specific mode
	public GlyphProperty emptyGlyph;
	private final Uri[] fileName = new Uri[4];
	// specific element to have the the know if the specify element is known...
	// == > otherwise I can just generate italic ...
	// == > Bold is a little more complicated (maybe with the border-size)
	private final ResourceFontSvg[] font = new ResourceFontSvg[4];
	/** The fonts created for this one (a mode without its own file shares the reference font), released with it. */
	private final List<ResourceFontSvg> ownedFonts = new ArrayList<>();
	private final int[] height = new int[4];
	// for the texture generation :
	/** First character not preloaded in the atlas (characters 0x20..0x7E are, at index code - 0x1F). */
	private static final int FIRST_DYNAMIC_CHAR = 0x7F;
	public Vector2i[] lastGlyphPos = new Vector2i[4];
	public int[] lastRawHeigh = new int[4];
	public List<GlyphProperty>[] listElement = new ArrayList[4];
	/** Per mode, unicode value of a glyph added after the ASCII set to its index in {@link #listElement} (first one wins). */
	private final List<Map<Integer, Integer>> extraGlyphIndex = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
	private final FontMode[] modeWrapping = new FontMode[4]; // !< This is a wrapping mode to prevent the fact that no
	private final boolean[] syntheticBold = new boolean[4];
	private final boolean[] syntheticItalic = new boolean[4];
	private int size = 10;
	/**
	 * Empty pixels kept around each glyph of the atlas (the URI property {@code pad}, 0 by default): the effects of a
	 * text (blur, outline) read around the letters without reaching the next glyph.
	 */
	private int pad = 0;

	/**
	 * The most a line of a font may be high, in times its size: a common font is 1.2 to 1.6 times. Past it, the font is
	 * refused (its letters would fill the memory).
	 */
	private static final int MAX_HEIGHT_RATIO = 4;
	/** The font files refused ({@link #isUnusable(Uri)}), by group, path and library. */
	private static final Set<String> UNUSABLE = ConcurrentHashMap.newKeySet();

	private static String fileKey(final Uri uri) {
		return uri.getGroup() + ":" + uri.getPath() + "?lib=" + uri.getProperty("lib");
	}

	private static void markUnusable(final Uri uri) {
		UNUSABLE.add(fileKey(uri));
	}

	/**
	 * Whether a font file was refused when it was loaded (letters far too big for their size: a wrong cap-height). A
	 * {@code font-family} goes to its next font.
	 * @param uri the file of the font (its size and other properties do not count)
	 * @return true when it is refused
	 */
	public static boolean isUnusable(final Uri uri) {
		return uri != null && UNUSABLE.contains(fileKey(uri));
	}

	/**
	 * The number of font files refused so far: a choice among fonts made before is made again when it changes.
	 * @return the count
	 */
	public static int getUnusableCount() {
		return UNUSABLE.size();
	}

	protected ResourceTexturedFont(final Uri fontBaseUri) {
		super(CACHE_PREFIX + fontBaseUri.toString());
		try {
			load(fontBaseUri);
		} catch (final RuntimeException | Error ex) {
			// The half-built font leaves the cache: the fonts it kept, then its own reference, are given back.
			releaseOwnedFonts();
			abandonConstruction();
			throw ex;
		}
	}

	private void load(final Uri fontBaseUri) {
		LOGGER.debug("Load font: '{}'", fontBaseUri);
		
		this.font[0] = null;
		this.font[1] = null;
		this.font[2] = null;
		this.font[3] = null;
		
		this.modeWrapping[0] = FontMode.REGULAR;
		this.modeWrapping[1] = FontMode.REGULAR;
		this.modeWrapping[2] = FontMode.REGULAR;
		this.modeWrapping[3] = FontMode.REGULAR;
		
		this.lastGlyphPos[0] = Vector2i.ONE;
		this.lastGlyphPos[1] = Vector2i.ONE;
		this.lastGlyphPos[2] = Vector2i.ONE;
		this.lastGlyphPos[3] = Vector2i.ONE;
		
		this.lastRawHeigh[0] = 0;
		this.lastRawHeigh[1] = 0;
		this.lastRawHeigh[2] = 0;
		this.lastRawHeigh[3] = 0;
		
		this.listElement[0] = new ArrayList<>();
		this.listElement[1] = new ArrayList<>();
		this.listElement[2] = new ArrayList<>();
		this.listElement[3] = new ArrayList<>();
		
		final String sizeString = fontBaseUri.getProperty("size");
		if (sizeString == null) {
			this.size = 25;
		} else {
			this.size = Integer.parseInt(sizeString);
		}
		final String padString = fontBaseUri.getProperty("pad");
		this.pad = padString == null ? 0 : Math.max(0, Integer.parseInt(padString));
		// find all the fonts...
		final Uri fontBaseUriBold = new Uri(fontBaseUri.getGroup(), fontBaseUri.getPath().replace(".svg", "Bold.svg"),
				fontBaseUri.getproperties());
		final Uri fontBaseUriOblique = new Uri(fontBaseUri.getGroup(),
				fontBaseUri.getPath().replace(".svg", "Oblique.svg"), fontBaseUri.getproperties());
		final Uri fontBaseUriBoldOblique = new Uri(fontBaseUri.getGroup(),
				fontBaseUri.getPath().replace(".svg", "BoldOblique.svg"), fontBaseUri.getproperties());
		if (fontBaseUri.exist()) {
			this.fileName[FontMode.REGULAR.getValue()] = fontBaseUri;
		}
		if (fontBaseUriBold.exist()) {
			this.fileName[FontMode.BOLD.getValue()] = fontBaseUriBold;
		}
		if (fontBaseUriOblique.exist()) {
			this.fileName[FontMode.ITALIC.getValue()] = fontBaseUriOblique;
		}
		if (fontBaseUriBoldOblique.exist()) {
			this.fileName[FontMode.BOLD_ITALIC.getValue()] = fontBaseUriBoldOblique;
		}
		
		// try to find the reference mode :
		FontMode refMode = FontMode.REGULAR;
		for (int iii = 3; iii >= 0; iii--) {
			if (this.fileName[iii] != null) {
				refMode = FontMode.get(iii);
			}
		}
		LOGGER.debug("         set reference mode: {}", refMode);
		// generate the wrapping on the preventing error
		for (int iii = 3; iii >= 0; iii--) {
			if (this.fileName[iii] != null) {
				this.modeWrapping[iii] = FontMode.get(iii);
			} else {
				this.modeWrapping[iii] = refMode;
			}
		}
		
		// Load native font variants
		for (int iiiFontId = 0; iiiFontId < 4; iiiFontId++) {
			if (this.fileName[iiiFontId] == null) {
				LOGGER.trace("can not load FONT [{}] name: \"{}\" ==> size={}", iiiFontId, this.fileName[iiiFontId],
						this.size);
				this.font[iiiFontId] = null;
				continue;
			}
			LOGGER.debug("Load FONT [{}] name: \"{}\" ==> size={}", iiiFontId, this.fileName[iiiFontId], this.size);
			try {
				this.font[iiiFontId] = ResourceFontSvg.create(this.fileName[iiiFontId]);
			} catch (final IllegalStateException ex) {
				LOGGER.error("Cannot load the font [{}] '{}': {}", iiiFontId, this.fileName[iiiFontId], ex.getMessage());
				this.font[iiiFontId] = null;
			}
			if (this.font[iiiFontId] != null) {
				this.ownedFonts.add(this.font[iiiFontId]);
			} else {
				LOGGER.warn("error in loading FONT [{}] name: \"{}\" ==> size={}", iiiFontId, this.fileName[iiiFontId],
						this.size);
			}
		}
		// For missing variants, use the reference font with synthetic transformations
		final ResourceFontSvg refFont = this.font[refMode.getValue()];
		if (refFont == null) {
			// a file that is not an SVG font (logged above): refused as a font with a wrong cap-height is, the text
			// takes the next font of its font-family or the font of the configuration
			markUnusable(fontBaseUri);
			throw new IllegalStateException("the font '" + fontBaseUri + "' can not be read: it is not used");
		}
		for (int iiiFontId = 0; iiiFontId < 4; iiiFontId++) {
			if (this.font[iiiFontId] == null && refFont != null) {
				this.font[iiiFontId] = refFont;
				final FontMode mode = FontMode.get(iiiFontId);
				this.syntheticBold[iiiFontId] = (mode == FontMode.BOLD || mode == FontMode.BOLD_ITALIC);
				this.syntheticItalic[iiiFontId] = (mode == FontMode.ITALIC || mode == FontMode.BOLD_ITALIC);
				if (this.syntheticBold[iiiFontId] || this.syntheticItalic[iiiFontId]) {
					LOGGER.debug("Using synthetic {} for mode {}",
							(this.syntheticBold[iiiFontId] && this.syntheticItalic[iiiFontId]) ? "bold+italic" :
							this.syntheticBold[iiiFontId] ? "bold" : "italic", mode);
				}
			}
		}
		for (int iiiFontId = 0; iiiFontId < 4; iiiFontId++) {
			// set the basic char-set:
			this.listElement[iiiFontId].clear();
			this.extraGlyphIndex.get(iiiFontId).clear();
			if (this.font[iiiFontId] == null) {
				continue;
			}
			this.height[iiiFontId] = this.font[iiiFontId].getHeight(this.size);
			if (this.height[iiiFontId] > MAX_HEIGHT_RATIO * Math.max(this.size, 4)) {
				// esvg sizes a glyph from the cap-height of the font: a wrong one makes letters ten times too big, and
				// an atlas of them takes the whole memory
				markUnusable(fontBaseUri);
				throw new IllegalStateException("the font '" + this.fileName[iiiFontId] + "' draws a line "
						+ this.height[iiiFontId] + " px high at the size " + this.size
						+ " (a wrong cap-height in its font-face?): it is not used");
			}
			// TODO : basic font use 512 is better ... == > maybe estimate it with the dpi
			// ???
			setImageSize(new Vector2i(FMath.nextP2(256 * this.size / 10), 32));
			// now we can access directly on the image
			this.data = new BufferedImage(this.data.getWidth(), this.data.getHeight(), BufferedImage.TYPE_INT_ARGB);
		}
		// add error glyph
		addGlyph((char) 0);
		// by default we set only the first AINSI char available
		for (int iii = 0x20; iii < FIRST_DYNAMIC_CHAR; iii++) {
			LOGGER.trace("Add glyph: {}", iii);
			addGlyph((char) iii);
		}
		flush();
		LOGGER.debug("Wrapping properties:");
		LOGGER.debug("    {} ==> {}", FontMode.REGULAR, getWrappingMode(FontMode.REGULAR));
		LOGGER.debug("    {} ==> {}", FontMode.ITALIC, getWrappingMode(FontMode.ITALIC));
		LOGGER.debug("    {} ==> {}", FontMode.BOLD, getWrappingMode(FontMode.BOLD));
		LOGGER.debug("    {} ==> {}", FontMode.BOLD_ITALIC, getWrappingMode(FontMode.BOLD_ITALIC));
	}
	
	/**
	 * Delete the texture and release the fonts created for this one.
	 */
	@Override
	public void cleanUp() {
		super.cleanUp();
		releaseOwnedFonts();
	}

	/** Release once each font created for this one. */
	private void releaseOwnedFonts() {
		for (final ResourceFontSvg it : this.ownedFonts) {
			it.release();
		}
		this.ownedFonts.clear();
	}

	/**
	 * Append a glyph to the list of a mode and keep the lookup of the non-ASCII glyphs in step.
	 * @param mode Index of the font mode.
	 * @param glyph The glyph to append (may be null when the mode has no font).
	 */
	private synchronized void appendGlyph(final int mode, final GlyphProperty glyph) {
		final int index = this.listElement[mode].size();
		this.listElement[mode].add(glyph);
		if (glyph != null && index >= FIRST_DYNAMIC_CHAR - 0x1F) {
			this.extraGlyphIndex.get(mode).putIfAbsent(glyph.getUnicodeValue(), index);
		}
	}

	/**
	 * add a glyph in a texture font.
	 * All 4 font modes share the same texture atlas position for each glyph
	 * to avoid spatial overlap between channels.
	 * @param val Char value to add.
	 * @return true if the image size have change, false otherwise
	 */
	private synchronized boolean addGlyph(final Character val) {
		boolean hasChange = false;
		// Step 1: Create GlyphProperty for all 4 modes and find max size
		final GlyphProperty[] glyphProps = new GlyphProperty[4];
		int maxWidth = 0;
		int maxHeight = 0;
		for (int iii = 0; iii < 4; iii++) {
			if (this.font[iii] == null) {
				continue;
			}
			final GlyphProperty tmpchar = this.font[iii].getGlyphProperty(this.size, val);
			glyphProps[iii] = tmpchar;
			if (tmpchar != null && tmpchar.exist()) {
				// Use the renderer's own size calculation for synthetic bold/italic
				if (this.syntheticBold[iii] || this.syntheticItalic[iii]) {
					final Vector2i rasterSize = this.font[iii].calculateRasterSize(
							this.size, val, this.syntheticBold[iii], this.syntheticItalic[iii]);
					if (rasterSize != null) {
						tmpchar.sizeTexture = rasterSize;
					}
				}
				if (tmpchar.sizeTexture.x() > maxWidth) {
					maxWidth = tmpchar.sizeTexture.x();
				}
				if (tmpchar.sizeTexture.y() > maxHeight) {
					maxHeight = tmpchar.sizeTexture.y();
				}
			}
		}
		// Step 2: Use a single shared position for all modes
		if (maxWidth > 0) {
			hasChange = true;
			// Check if we need to wrap to next line (use shared position from mode 0)
			if (this.lastGlyphPos[0].x() + maxWidth + 2 * this.pad + 3 > this.data.getWidth()) {
				this.lastGlyphPos[0] = new Vector2i(1, this.lastGlyphPos[0].y() + this.lastRawHeigh[0]);
				this.lastRawHeigh[0] = 0;
			}
			// Check if we need to grow the image vertically
			while (this.lastGlyphPos[0].y() + maxHeight + 2 * this.pad + 3 > this.data.getHeight()) {
				this.data = resizeImage(this.data, this.data.getWidth(), this.data.getHeight() * 2);
				for (int kkk = 0; kkk < 4; kkk++) {
					for (final GlyphProperty element : this.listElement[kkk]) {
						element.texturePosStart = element.texturePosStart.multiply(new Vector2f(1.0f, 0.5f));
						element.texturePosSize = element.texturePosSize.multiply(new Vector2f(1.0f, 0.5f));
					}
				}
			}
			final Vector2i sharedPos = this.pad == 0 ? this.lastGlyphPos[0]
					: this.lastGlyphPos[0].add(new Vector2i(this.pad, this.pad));
			// Step 3: Draw each mode at the shared position
			for (int iii = 0; iii < 4; iii++) {
				final GlyphProperty tmpchar = glyphProps[iii];
				if (tmpchar == null || !tmpchar.exist() || this.font[iii] == null) {
					appendGlyph(iii, tmpchar);
					continue;
				}
				this.font[iii].drawGlyph(this.data, this.size, sharedPos, tmpchar, iii,
						this.syntheticBold[iii], this.syntheticItalic[iii]);
				tmpchar.texturePosStart = new Vector2f(
						(float) sharedPos.x() / (float) this.data.getWidth(),
						(float) sharedPos.y() / (float) this.data.getHeight());
				tmpchar.texturePosSize = new Vector2f(
						(float) tmpchar.sizeTexture.x() / this.data.getWidth(),
						(float) tmpchar.sizeTexture.y() / this.data.getHeight());
				appendGlyph(iii, tmpchar);
			}
			// Update shared position tracking
			if (this.lastRawHeigh[0] < maxHeight + 2 * this.pad) {
				this.lastRawHeigh[0] = maxHeight + 2 * this.pad + 1;
			}
			this.lastGlyphPos[0] = this.lastGlyphPos[0].add(new Vector2i(maxWidth + 2 * this.pad + 1, 0));
		} else {
			// No existing glyph in any mode — just add the properties
			for (int iii = 0; iii < 4; iii++) {
				appendGlyph(iii, glyphProps[iii]);
			}
		}
		if (hasChange) {
			LOGGER.trace("All gliph added ====> request a redraw of all the GUI");
			flush();
			// a font drawn without a window of ewol (a gale application that draws texts through UiFrame) has no one to redraw
			if (Ewol.getContext() != null) {
				Ewol.getContext().forceRedrawAllAsync();
			}
		}
		return hasChange;
	}
	
	/**
	 * get the number of glyphs known by this font (it only grows, as glyphs are added on demand)
	 * @return the number of glyphs of the regular mode
	 */
	public synchronized int getGlyphCount() {
		return this.listElement[FontMode.REGULAR.getValue()].size();
	}

	/**
	 * get the font height (user friendly)
	 * @return Dimention of the font the user requested
	 */
	public int getFontSize() {
		return this.size;
	}

	/**
	 * The empty room around each glyph of the atlas (URI property {@code pad}), in pixels of the atlas.
	 * @return the room, 0 for a font made for plain text
	 */
	public int getPad() {
		return this.pad;
	}
	
	/**
	 * get the pointer on the corresponding glyph
	 * @param charcode The unicodeValue
	 * @param displayMode Mode to display the current font
	 * @return The pointer on the glyph == > never null
	 */
	public synchronized GlyphProperty getGlyph(final Character charcode, final FontMode displayMode) {
		// index : " + this.modeWrapping[displayMode]);
		final int index = getIndex(charcode, displayMode);
		if (index < 0 || index >= this.listElement[displayMode.getValue()].size()) {
			LOGGER.warn("Try to get glyph index inexistant ==> return the index 0, id={}", index);
			if (this.listElement[displayMode.getValue()].size() > 0) {
				return this.listElement[displayMode.getValue()].get(0);
			}
			return this.emptyGlyph;
		}
		return this.listElement[displayMode.getValue()].get(index);
	}
	
	/**
	 * get the display height of this font
	 * @param DisplayMode Mode to display the current font
	 * @return Dimension of the font need between 2 lines
	 */
	public int getHeight() {
		return this.height[FontMode.REGULAR.getValue()];
	}
	
	public int getHeight(final FontMode displayMode) {
		return this.height[displayMode.getValue()];
	}
	
	/**
	 * get the ID of a unicode charcode
	 * @param charcode The unicodeValue
	 * @param displayMode Mode to display the current font
	 * @return The ID in the table (if it does not exist : return 0)
	 */
	private synchronized int getIndex(final Character charcode, final FontMode displayMode) {
		if (charcode < 0x20) {
			return 0;
		}
		if (charcode < FIRST_DYNAMIC_CHAR) {
			return charcode - 0x1F;
		}
		final int found = findDynamicIndex(charcode, displayMode);
		if (found >= 0) {
			return found;
		}
		// not in the atlas yet: add it (the atlas is updated at once), then look it up again
		addGlyph(charcode);
		final int added = findDynamicIndex(charcode, displayMode);
		return added >= 0 ? added : 0;
	}

	/**
	 * Search a character outside the basic ASCII range in the atlas.
	 * @param charcode The unicodeValue
	 * @param displayMode Mode to display the current font
	 * @return the index in the table, 0 if the font has no glyph for it, -1 if it is not in the atlas yet
	 */
	private int findDynamicIndex(final Character charcode, final FontMode displayMode) {
		final Integer found = this.extraGlyphIndex.get(displayMode.getValue()).get((int) charcode);
		if (found == null) {
			return -1;
		}
		return this.listElement[displayMode.getValue()].get(found).exist() ? found : 0;
	}
	
	/**
	 * The wrapping mode is used to prevent the non existance of a specific
	 *        mode. For exemple when a blod mode does not exist, this resend a
	 *        regular mode.
	 * @param source The requested mode.
	 * @return the best mode we have in stock.
	 */
	public FontMode getWrappingMode(final FontMode source) {
		return this.modeWrapping[source.getValue()];
	}

}
