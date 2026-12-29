/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource.font;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.esvg.font.Glyph;
import org.atriasoft.esvg.font.Kerning;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;

/*
                             |            |          |            |            
                             |            |          |            |            
                             |            |          |            |            
                      Y      |            |          |            |            
                      ^      |------------|          |------------|            
                      |                                                        
    advance.y:   /->  |                                                        
                 |    |                                                        
                 |    |                                                        
 sizeTex.x /->   |    |         |------------|          |------------|         
           |     |    |         |            |          |            |         
           |     |    |         |            |          |            |         
           |     |    |         |            |          |            |         
           |     |    |         |            |          |            |         
           |     |    |         |     A      |          |     G      |         
           |     |    |         |            |          |            |         
           |     |    |         |            |          |            |         
           |     |    |         |            |          |            |         
           |     |    |         |            |          |            |         
           \->   |    |         |------------|          |------------|         
        /-->     |    |                                                        
        \-->     \->  |                                                        
  bearing.y           |                                                        
                      |>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>   X    
                           <------------------------> : advance.x              
                                <------------> : sizeTexture.x                 
                           <---> : bearing.x                                 
                       
*/
/**
 * @notindoc
 */
public class GlyphProperty {
	private final int charcode;
	private final int fontSize;
	/** The letter in the file of its font; null for one the font lacks, and for one read from the disk ({@link #read}). */
	public Glyph glyph = null;
	private final boolean exists;
	private final int horizAdvX;
	/** The kerning of a letter read from the disk: the letters before it, sorted, and their offsets in units of the font. */
	private final int[] kerningCodes;
	private final float[] kerningOffsets;
	private final float scaleFactor;
	public Vector2i sizeTexture = new Vector2i(10, 10); //!< size of the element to display
	public Vector2f texturePosSize = Vector2f.ZERO; //!< Texture normalized size (SIZE)
	public Vector2f texturePosStart = Vector2f.ZERO; //!< Texture normalized position (START)
	public Vector2f textureRenderOffset = Vector2f.ZERO; //!< Offset to apply on the rendering to display glyph at the good position: x from the pen, y of the top of the texture above the bottom of the line
	public float inkTop = 0; //!< Top of the drawing of the glyph above the bottom of the line, its accent included (pixels, set when drawn in the texture)

	public GlyphProperty(final SvgFont font, final Glyph glyph, final int fontSize) {
		this.glyph = glyph;
		this.exists = true;
		this.horizAdvX = glyph.getHorizAdvX();
		this.kerningCodes = null;
		this.kerningOffsets = null;
		this.charcode = this.glyph.getUnicodeValue();
		this.fontSize = fontSize;
		this.sizeTexture = font.calculateWidthRendering(glyph.getUnicodeValue(), fontSize);
		this.scaleFactor = font.calculateScaleFactor(fontSize);
		// The em box of the font fills the line (descent at its bottom): the texture starts above the line
		// by the rows it has over the em box, for what rises higher (the accents of the capitals).
		final Vector2f baseOffset = new Vector2f(0,
				font.calculateFontRealHeight(fontSize) + font.calculateRasterExtraTop(fontSize));
		// Compensate for glyphs that extend left of the origin (leftOverhang shifts right in texture)
		final float leftOverhang = font.getGlyphLeftOverhang(glyph.getUnicodeValue());
		if (leftOverhang > 0) {
			this.textureRenderOffset = new Vector2f(
					baseOffset.x() - leftOverhang * this.scaleFactor,
					baseOffset.y());
		} else {
			this.textureRenderOffset = baseOffset;
		}
	}
	
	public GlyphProperty(final SvgFont font, final int charcode, final int fontSize) {
		this.glyph = null;
		this.exists = false;
		this.horizAdvX = 0;
		this.kerningCodes = null;
		this.kerningOffsets = null;
		this.charcode = charcode;
		this.fontSize = fontSize;
		//this.sizeTexture = null;
		this.scaleFactor = 0;
	}

	private GlyphProperty(final DataInput in, final int fontSize, final int width, final int height) throws IOException {
		this.fontSize = fontSize;
		this.charcode = in.readUnsignedShort();
		this.exists = in.readBoolean();
		this.horizAdvX = in.readInt();
		this.scaleFactor = finite(in.readFloat());
		this.sizeTexture = new Vector2i(in.readInt(), in.readInt());
		this.texturePosStart = new Vector2f(finite(in.readFloat()), finite(in.readFloat()));
		this.texturePosSize = new Vector2f(finite(in.readFloat()), finite(in.readFloat()));
		this.textureRenderOffset = new Vector2f(finite(in.readFloat()), finite(in.readFloat()));
		this.inkTop = finite(in.readFloat());
		if (this.sizeTexture.x() < 0 || this.sizeTexture.y() < 0 || this.exists && (this.sizeTexture.x() > width || this.sizeTexture.y() > height)
				|| outside(this.texturePosStart.x(), this.texturePosSize.x()) || outside(this.texturePosStart.y(), this.texturePosSize.y())) {
			throw new IOException("the letter " + this.charcode + " is out of the picture");
		}
		// at most one for each letter there can be
		final int pairs = in.readUnsignedShort();
		this.kerningCodes = new int[pairs];
		this.kerningOffsets = new float[pairs];
		for (int iii = 0; iii < pairs; iii++) {
			this.kerningCodes[iii] = in.readUnsignedShort();
			this.kerningOffsets[iii] = finite(in.readFloat());
			if (iii > 0 && this.kerningCodes[iii] <= this.kerningCodes[iii - 1]) {
				throw new IOException("the kerning of the letter " + this.charcode + " is not sorted");
			}
		}
	}

	private static float finite(final float value) throws IOException {
		if (!Float.isFinite(value)) {
			throw new IOException("a measure of a letter is no number");
		}
		return value;
	}

	private static boolean outside(final float start, final float size) {
		return start < 0.0f || size < 0.0f || start + size > 1.0f;
	}

	/**
	 * Read a letter written by {@link #write}: it is drawn and measured as the one that was written, without the file of its font.
	 * @param in where from
	 * @param fontSize the size of the font
	 * @param width the width of the picture of the letters
	 * @param height its height
	 * @return the letter
	 * @throws IOException when it is not whole, or is not one that such a picture can hold
	 */
	public static GlyphProperty read(final DataInput in, final int fontSize, final int width, final int height) throws IOException {
		return new GlyphProperty(in, fontSize, width, height);
	}

	/**
	 * Write all that a text asks of this letter.
	 * @param out where to
	 * @throws IOException when it cannot be written
	 */
	public void write(final DataOutput out) throws IOException {
		out.writeShort(this.charcode);
		out.writeBoolean(this.exists);
		out.writeInt(this.horizAdvX);
		out.writeFloat(this.scaleFactor);
		out.writeInt(this.sizeTexture.x());
		out.writeInt(this.sizeTexture.y());
		out.writeFloat(this.texturePosStart.x());
		out.writeFloat(this.texturePosStart.y());
		out.writeFloat(this.texturePosSize.x());
		out.writeFloat(this.texturePosSize.y());
		out.writeFloat(this.textureRenderOffset.x());
		out.writeFloat(this.textureRenderOffset.y());
		out.writeFloat(this.inkTop);
		final SortedMap<Integer, Float> pairs = new TreeMap<>();
		if (this.kerningCodes != null) {
			for (int iii = 0; iii < this.kerningCodes.length; iii++) {
				pairs.put(this.kerningCodes[iii], this.kerningOffsets[iii]);
			}
		} else if (this.glyph != null) {
			for (final Kerning pair : this.glyph.getKernings()) {
				// the first one of a letter is the one that counts; those of a letter a text cannot hold never do
				if (pair.unicode() > 0 && pair.unicode() <= Character.MAX_VALUE) {
					pairs.putIfAbsent(pair.unicode(), pair.offset());
				}
			}
		}
		out.writeShort(pairs.size());
		for (final Map.Entry<Integer, Float> pair : pairs.entrySet()) {
			out.writeShort(pair.getKey());
			out.writeFloat(pair.getValue());
		}
	}
	
	/**
	 * get the status of the char, if it exist or not in the FONT
	 * @return true if the char is available, false otherwise
	 */
	public boolean exist() {
		return this.exists;
	}
	
	public float getAdvanceX() {
		if (!this.exists) {
			return 500 * this.scaleFactor;
		}
		return this.horizAdvX * this.scaleFactor;
	}
	
	public Vector2f getTextureRenderOffset() {
		return this.textureRenderOffset;
	}
	
	public int getUnicodeValue() {
		return this.charcode;
	}
	
	public float kerningGet(final Character charcode) {
		if (this.glyph != null) {
			return this.glyph.getKerning(charcode) * this.scaleFactor;
		}
		if (this.kerningCodes == null) {
			return 0;
		}
		final int found = Arrays.binarySearch(this.kerningCodes, charcode);
		return found < 0 ? 0 : this.kerningOffsets[found] * this.scaleFactor;
	}
	
}
