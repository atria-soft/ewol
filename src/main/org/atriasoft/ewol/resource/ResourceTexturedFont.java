/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.resource.font.GlyphProperty;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.resource.Resource;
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
	
	/** Never set: a letter the font lacks is the first of its list. */
	public GlyphProperty emptyGlyph;
	private final Uri fontUri;
	/** The picture and the measures of the letters: this alone shows them, and gives them back at its end. */
	private FontAtlas atlas;
	private final int size;
	private final int pad;
	private final int[] height;
	private final FontMode[] modeWrapping = new FontMode[FontFaces.MODES];
	/** Those of {@link #atlas}, the same arrays. */
	public Vector2i[] lastGlyphPos;
	public int[] lastRawHeigh;
	public List<GlyphProperty>[] listElement;
	/** The letters asked for before the files of the font were read (UI thread). */
	private final StringBuilder wanted = new StringBuilder();
	/** The log said that the files cannot be read: each layout may ask again. */
	private boolean failureTold = false;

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

	/**
	 * The file of a font with the properties {@link #create(Uri)} asks for.
	 * @param file the file of the regular style, as the configuration gives it
	 * @param fontSize the size in logical pixels
	 * @param scale the UI scale
	 * @param pad the empty pixels to keep around each letter (a text with effects reads around them), 0 for none
	 * @return the file with its size
	 */
	public static Uri sized(final Uri file, final int fontSize, final float scale, final int pad) {
		final Uri out = file.clone();
		out.setProperty("size", Integer.toString(Math.max(1, Math.round(fontSize * scale))));
		if (pad > 0) {
			out.setProperty("pad", Integer.toString(pad));
		}
		return out;
	}

	/**
	 * Have a font at a size ready before a text asks for it: its files are read and its letters drawn by other threads. What
	 * a text asks for meanwhile waits for it, and does not do it again. Applications go through {@code Ewol.prepareFont}.
	 * @param fontBaseUri File of the regular font, with the size property (the one of {@link #create(Uri)})
	 * @param more letters beside the ones of ASCII, which are always drawn
	 * @return ends once the letters are there, or the font is found unusable; for a font that texts show already, once nothing is
	 *         left that takes long (the thread of the window adds the letters at its next turn)
	 */
	public static CompletableFuture<Void> prepare(final Uri fontBaseUri, final String more) {
		if (fontBaseUri.isEmpty() || isUnusable(fontBaseUri)) {
			return CompletableFuture.completedFuture(null);
		}
		final Resource shown = GaleContext.getContext() == null ? null
				: getManager().localKeepAndRetain(CACHE_PREFIX + fontBaseUri.toString());
		if (shown instanceof final ResourceTexturedFont font) {
			return font.prepareMore(more);
		}
		if (shown != null) {
			shown.release();
		}
		return FontAtlases.prepare(fontBaseUri, more);
	}

	/**
	 * Add letters to a font that texts show already: its files are read by another thread, its picture belongs to the window, which
	 * adds them at its next turn.
	 * @return ends once the files are read, which is what takes long: not after the turn of the window, so that its own thread may wait
	 */
	private CompletableFuture<Void> prepareMore(final String more) {
		return CompletableFuture.runAsync(() -> {
			final FontAtlas mine;
			synchronized (this) {
				mine = this.atlas;
			}
			try {
				if (mine != null && !mine.hasAll(more)) {
					mine.readFiles(FontAtlases.BEHIND);
				}
			} catch (final RuntimeException ex) {
				LOGGER.warn("Cannot add letters to the font {}", this.fontUri, ex);
			} finally {
				UiLoop.post(() -> {
					try {
						if (mine != null && mine.canAdd()) {
							add(more);
						}
					} finally {
						release();
					}
				});
			}
		}, FontAtlases.BEHIND);
	}

	protected ResourceTexturedFont(final Uri fontBaseUri) {
		super(CACHE_PREFIX + fontBaseUri.toString());
		this.fontUri = fontBaseUri.clone();
		try {
			LOGGER.debug("Load font: '{}'", fontBaseUri);
			this.atlas = FontAtlases.take(this.fontUri);
		} catch (final RuntimeException | Error ex) {
			if (ex instanceof IllegalStateException) {
				markUnusable(fontBaseUri);
			}
			// The half-built font leaves the cache: its own reference is given back.
			abandonConstruction();
			throw ex;
		}
		this.size = this.atlas.size;
		this.pad = this.atlas.pad;
		this.height = this.atlas.height;
		for (final FontMode mode : FontMode.values()) {
			this.modeWrapping[mode.getValue()] = this.atlas.wrapping(mode);
		}
		this.lastGlyphPos = this.atlas.lastGlyphPos;
		this.lastRawHeigh = this.atlas.lastRawHeigh;
		this.listElement = this.atlas.listElement;
		this.data = this.atlas.image();
		flush();
		// no text had these letters before: the others have nothing to lay out again, the window is only drawn once more
		if (Ewol.getContext() != null) {
			Ewol.getContext().getWidgetManager().markDrawingIsNeeded();
		}
	}

	/**
	 * Delete the texture and give the letters back, for the next text that asks for this font.
	 */
	@Override
	public void cleanUp() {
		super.cleanUp();
		final FontAtlas mine;
		synchronized (this) {
			if (!isReleased()) {
				return;
			}
			mine = this.atlas;
			this.atlas = null;
		}
		if (mine != null) {
			FontAtlases.giveBack(this.fontUri, mine);
		}
	}

	/** Add those of the letters that are not in the atlas; the picture is sent once for all of them. */
	private synchronized void add(final String letters) {
		if (this.atlas == null) {
			return;
		}
		final FontAtlas.Change change = this.atlas.add(letters, FontAtlases.BEHIND);
		if (change == FontAtlas.Change.NONE) {
			return;
		}
		this.data = this.atlas.image();
		flush();
		FontAtlases.saveLater(this.fontUri, this.atlas);
		// a font drawn without a window of ewol (a gale application that draws texts through UiFrame) has no one to redraw
		if (Ewol.getContext() == null) {
			return;
		}
		if (change == FontAtlas.Change.GROWN) {
			// the letters of every text have other coordinates in the picture
			Ewol.getContext().forceRedrawAllAsync();
		} else {
			Ewol.getContext().getWidgetManager().markDrawingIsNeeded();
		}
	}

	/**
	 * Add a letter a text asks for. The files of a font whose letters came from the disk are not read yet, and take a second: the
	 * letter is then missing until another thread has read them, and the window does not stand still.
	 * @param letter the letter
	 */
	private synchronized void addWanted(final char letter) {
		if (this.atlas.canAdd() || UiLoop.getUiThread() == null || Ewol.getContext() == null) {
			add(String.valueOf(letter));
			return;
		}
		if (this.wanted.indexOf(String.valueOf(letter)) >= 0) {
			return;
		}
		this.wanted.append(letter);
		if (this.wanted.length() > 1) {
			return;
		}
		final FontAtlas mine = this.atlas;
		FontAtlases.BEHIND.execute(() -> {
			try {
				mine.readFiles(FontAtlases.BEHIND);
			} catch (final RuntimeException | Error ex) {
				notRead(ex);
				return;
			}
			UiLoop.post(this::addAllWanted);
		});
	}

	/** The letters wait no more: a text laid out later asks for them again, and the files may be there by then. */
	private synchronized void notRead(final Throwable failure) {
		this.wanted.setLength(0);
		if (!this.failureTold) {
			this.failureTold = true;
			LOGGER.error("Cannot read the font {} again: the letters it lacks are not drawn", this.fontUri, failure);
		}
	}

	private synchronized void addAllWanted() {
		final String letters = this.wanted.toString();
		this.wanted.setLength(0);
		add(letters);
		if (Ewol.getContext() != null) {
			// the texts were measured without them
			Ewol.getContext().forceRedrawAllAsync();
		}
	}

	/**
	 * get the number of glyphs known by this font (it only grows, as glyphs are added on demand)
	 * @return the number of glyphs of the regular mode
	 */
	public synchronized int getGlyphCount() {
		return this.atlas == null ? 0 : this.atlas.count();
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
	private int getIndex(final Character charcode, final FontMode displayMode) {
		if (this.atlas == null) {
			return 0;
		}
		final int found = this.atlas.index(charcode, displayMode);
		if (found >= 0) {
			return found;
		}
		// not in the atlas yet: add it, then look it up again
		addWanted(charcode);
		return Math.max(0, this.atlas.index(charcode, displayMode));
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
