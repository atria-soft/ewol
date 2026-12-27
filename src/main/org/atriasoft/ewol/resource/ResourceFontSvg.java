/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource;

import java.awt.image.BufferedImage;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.esvg.font.Glyph;
import org.atriasoft.esvg.raster.GlyphRaster;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.resource.font.GlyphProperty;
import org.atriasoft.gale.resource.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// show : http://www.freetype.org/freetype2/docs/tutorial/step2.html
public class ResourceFontSvg extends Resource {
	private static final Logger LOGGER = LoggerFactory.getLogger(ResourceFontSvg.class);
	
	/**
	 * Get the font of {@code uri} (its size property apart), shared: the living
	 * one is kept (count of references + 1), otherwise it is loaded. Call
	 * {@link #release()} once when it is not used any more.
	 * @param uri File of the font.
	 * @return the font.
	 * @throws IllegalStateException if a resource of another type has this name, or the file is not an SVG font
	 *         esvg can read.
	 */
	public static ResourceFontSvg create(final Uri uri) {
		LOGGER.trace("KEEP: FontFreeType: {}", uri);
		// Create cache key without size property (it's only for rendering, not loading)
		// Keep other properties like 'lib' that are needed for resource resolution
		final Uri cacheKey = uri.clone();
		cacheKey.getproperties().remove("size");

		final ResourceFontSvg existing = keepExisting(cacheKey.toString(), ResourceFontSvg.class);
		if (existing != null) {
			return existing;
		}
		LOGGER.debug("CREATE: FontFreeType: {}", uri);
		// need to crate a new one ...
		return new ResourceFontSvg(cacheKey);
	}
	
	private final SvgFont font;
	
	private ResourceFontSvg(final Uri uri) {
		super(uri);
		this.font = FontFiles.read(uri);
		if (this.font == null) {
			// esvg said why (no <font> in it, not XML): the half-built font leaves the cache, the caller refuses the file
			abandonConstruction();
			throw new IllegalStateException("the file '" + uri + "' is not an SVG font esvg can read");
		}
		LOGGER.debug("load font: '{}' glyph count = {}", uri, this.font.getNumGlyphs());
	}
	
	@Override
	public void cleanUp() {
		// nothing to do...
	}
	
	public synchronized void display() {
		LOGGER.debug("    number of glyph = {}", this.font.getNumGlyphs());
	}
	
	public synchronized boolean drawGlyph(
			final BufferedImage imageOut,
			final int fontSize,
			final Vector2i glyphPosition,
			final GlyphProperty property,
			final int posInImage) {
		return drawGlyph(imageOut, fontSize, glyphPosition, property, posInImage, false, false);
	}

	public synchronized boolean drawGlyph(
			final BufferedImage imageOut,
			final int fontSize,
			final Vector2i glyphPosition,
			final GlyphProperty property,
			final int posInImage,
			final boolean syntheticBold,
			final boolean syntheticItalic) {
		final GlyphRaster weight = this.font.render(property.glyph.getUnicodeValue(), fontSize,
				syntheticBold, syntheticItalic);
		if (weight == null) {
			return false;
		}
		ResourceFontSvg.place(imageOut, glyphPosition, property, posInImage, weight);
		return true;
	}

	/**
	 * Put a letter in one of the four channels of an image, the other three left as they are, and give its measures to its
	 * property.
	 * @param imageOut the image
	 * @param glyphPosition the top left of the letter in it
	 * @param property the letter
	 * @param posInImage the channel: 0 alpha, 1 red, 2 green, 3 blue
	 * @param weight the letter drawn
	 */
	static void place(final BufferedImage imageOut, final Vector2i glyphPosition, final GlyphProperty property, final int posInImage,
			final GlyphRaster weight) {
		// Update sizeTexture to match actual raster size (authoritative source of truth)
		if (weight.getWidth() != property.sizeTexture.x() || weight.getHeight() != property.sizeTexture.y()) {
			property.sizeTexture = new Vector2i(
					Math.max(property.sizeTexture.x(), weight.getWidth()),
					Math.max(property.sizeTexture.y(), weight.getHeight()));
		}
		// top of the ink above the bottom of the line (the offset y is the one of the top of the raster)
		int row = weight.getHeight() - 1;
		while (row >= 0 && !hasInk(weight, row)) {
			row--;
		}
		property.inkTop = row < 0 ? 0 : property.getTextureRenderOffset().y() - (weight.getHeight() - 1 - row);
		final int maxX = Math.min(weight.getWidth(), imageOut.getWidth() - glyphPosition.x());
		final int maxY = Math.min(weight.getHeight(), imageOut.getHeight() - glyphPosition.y());
		if (maxX <= 0 || maxY <= 0) {
			return;
		}
		final int shift = switch (posInImage) {
			case 1 -> 16;
			case 2 -> 8;
			case 3 -> 0;
			default -> 24;
		};
		final int kept = ~(0xFF << shift);
		// the image of the letters holds its pixels as they are read here: no colour is computed for each of them
		final boolean asItIs = imageOut.getType() == BufferedImage.TYPE_INT_ARGB;
		final int[] pixels = asItIs
				? (int[]) imageOut.getRaster().getDataElements(glyphPosition.x(), glyphPosition.y(), maxX, maxY, null)
				: imageOut.getRGB(glyphPosition.x(), glyphPosition.y(), maxX, maxY, null, 0, maxX);
		for (int y = 0; y < maxY; y++) {
			for (int x = 0; x < maxX; x++) {
				final int byteVal = (int) (weight.get(x, weight.getHeight() - 1 - y) * 255.0f) & 0xFF;
				pixels[y * maxX + x] = pixels[y * maxX + x] & kept | byteVal << shift;
			}
		}
		if (asItIs) {
			imageOut.getRaster().setDataElements(glyphPosition.x(), glyphPosition.y(), maxX, maxY, pixels);
		} else {
			imageOut.setRGB(glyphPosition.x(), glyphPosition.y(), maxX, maxY, pixels, 0, maxX);
		}
	}

	public synchronized boolean drawGlyph(
			final BufferedImage imageOut,
			final int fontSize,
			final GlyphProperty property,
			final int borderSize) {
		final GlyphRaster weight = this.font.render(property.glyph.getUnicodeValue(), fontSize);
		for (int jjj = 0; jjj < weight.getHeight(); jjj++) {
			for (int iii = 0; iii < weight.getWidth(); iii++) {
				final float valueColor = weight.get(iii, weight.getHeight() - 1 - jjj);
				final int gray = (int) (valueColor * 255.0f) & 0xFF;
				imageOut.getRaster().setSample(borderSize + iii, borderSize + jjj, 0, gray);
			}
		}
		return true;
	}
	
	private static boolean hasInk(final GlyphRaster raster, final int row) {
		for (int x = 0; x < raster.getWidth(); x++) {
			if (raster.get(x, row) > 0.0f) {
				return true;
			}
		}
		return false;
	}

	public synchronized Vector2i calculateRasterSize(final int fontSize, final int unicodeVal,
			final boolean syntheticBold, final boolean syntheticItalic) {
		return this.font.calculateRasterSize(unicodeVal, fontSize, syntheticBold, syntheticItalic);
	}

	public synchronized GlyphProperty getGlyphProperty(final int fontSize, final int uicodeVal) {
		final Glyph glyph = this.font.getGlyphNullIfMissing(uicodeVal);
		GlyphProperty out;
		if (glyph == null) {
			out = new GlyphProperty(this.font, uicodeVal, fontSize);
		} else {
			out = new GlyphProperty(this.font, glyph, fontSize);
		}
		return out;
	}
	
	public synchronized int getHeight(final int fontSize) {
		return this.font.calculateFontRealHeight(fontSize);
	}
	
	public synchronized Vector2f getSize(final int fontSize, final String unicodeString) {
		final float width = this.font.calculateWidth(unicodeString, fontSize, false);
		final float height = this.font.calculateFontRealHeight(fontSize);
		return new Vector2f(width, height);
	}
	
	public synchronized float getSizeWithHeight(final float fontHeight) {
		return this.font.calculateFontSizeWithHeight(fontHeight);
	}
}
