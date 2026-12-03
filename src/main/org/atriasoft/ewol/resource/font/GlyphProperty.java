/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource.font;

import org.atriasoft.esvg.SvgFont;
import org.atriasoft.esvg.font.Glyph;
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
	public Glyph glyph = null;
	private final float scaleFactor;
	public Vector2i sizeTexture = new Vector2i(10, 10); //!< size of the element to display
	public Vector2f texturePosSize = Vector2f.ZERO; //!< Texture normalized size (SIZE)
	public Vector2f texturePosStart = Vector2f.ZERO; //!< Texture normalized position (START)
	public Vector2f textureRenderOffset = Vector2f.ZERO; //!< Offset to apply on the rendering to display glyph at the good position: x from the pen, y of the top of the texture above the bottom of the line
	public float inkTop = 0; //!< Top of the drawing of the glyph above the bottom of the line, its accent included (pixels, set when drawn in the texture)

	public GlyphProperty(final SvgFont font, final Glyph glyph, final int fontSize) {
		this.glyph = glyph;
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
		this.charcode = charcode;
		this.fontSize = fontSize;
		//this.sizeTexture = null;
		this.scaleFactor = 0;
	}
	
	/**
	 * get the status of the char, if it exist or not in the FONT
	 * @return true if the char is available, false otherwise
	 */
	public boolean exist() {
		return this.glyph != null;
	}
	
	public float getAdvanceX() {
		if (this.glyph == null) {
			return 500 * this.scaleFactor;
		}
		return this.glyph.getHorizAdvX() * this.scaleFactor;
	}
	
	public Vector2f getTextureRenderOffset() {
		return this.textureRenderOffset;
	}
	
	public int getUnicodeValue() {
		return this.charcode;
	}
	
	public float kerningGet(final Character charcode) {
		if (this.glyph == null) {
			return 0;
		}
		return this.glyph.getKerning(charcode) * this.scaleFactor;
	}
	
}
