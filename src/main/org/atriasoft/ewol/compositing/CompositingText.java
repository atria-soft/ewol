
/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.ConfigFont;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.render.UiText;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.resource.font.GlyphProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CompositingText extends TextBase {
	private static final Logger LOGGER = LoggerFactory.getLogger(CompositingText.class);
	/** The font names asked for that are not registered, each one warned once (the font of the configuration draws). */
	private static final Set<String> UNKNOWN_FONTS = ConcurrentHashMap.newKeySet();
	protected List<Color> colors = new ArrayList<>();
	protected ResourceTexturedFont font; // !< Font resources
	protected List<Vector3f> pointPositions = new ArrayList<>();
	protected float size;
	/** The turn of what is printed ({@link #setRotation}). */
	private boolean rotated = false;
	private float rotationCos = 1.0f;
	private float rotationSin = 0.0f;
	private float rotationOriginX = 0.0f;
	private float rotationOriginY = 0.0f;
	protected List<Vector2f> texturePositions = new ArrayList<>();

	protected String currentFontName = "";
	protected int currentFontSize = -2; // -1 is to perform first initialization
	private int fontChangeCount = 0;
	/** The UI scale the font was loaded for: it is loaded again at its first use after a change of the scale. */
	private float loadedScale = 1.0f;
	/** The shadows and the outline drawn under the text ({@link #setTextEffects}). */
	private TextEffects effects = TextEffects.NONE;
	/**
	 * The largest effects the atlas keeps room for (the ones of every state of a style): a change of state between
	 * them does not load another atlas.
	 */
	private TextEffects effectRoom = TextEffects.NONE;
	/** The room around the glyphs of the atlas the font was loaded with (only for effects). */
	private int loadedPad = 0;
	/** The fonts loaded ({@link #getFontLoadCount()}). */
	private int fontLoadCount = 0;
	/** Whether the font of the configuration is missing too (logged once). */
	private boolean noFontLogged = false;
	/**
	 * The clipping of the text with effects, applied by the shader: a shadow is moved by its offset on the GPU, so the
	 * quads are not cut on the CPU (they would be cut at the place of the text, not of the shadow).
	 */
	private boolean effectClipEnabled = false;
	private Vector2f effectClipStart = Vector2f.ZERO;
	private Vector2f effectClipStop = Vector2f.ZERO;
	/** The room added after each letter, in logical pixels. */
	private float letterSpacing = 0.0f;
	/** The case the letters are drawn in: 0 as written, 1 uppercase, -1 lowercase. */
	private int letterCase = 0;
	/** The gradient of the text drawn in the default color, null for none, and its box (y up). */
	private Gradient fillGradient = null;
	private float gradientX0 = 0.0f;
	private float gradientY0 = 0.0f;
	private float gradientX1 = 0.0f;
	private float gradientY1 = 0.0f;

	public CompositingText() {
		this("");
	}

	public CompositingText(final String fontName) {
		this(fontName, 0);
	}

	/**
	 * generic constructor
	 *
	 * @param fontName Name of the font that might be loaded
	 * @param fontSize Size of the font that might be loaded
	 */
	public CompositingText(final String fontName, final int fontSize) {
		setFont(fontName, fontSize);
	}

	@Override
	public Vector2f calculateSize(final String text) {
		final Vector2f baseSize = super.calculateSize(text);
		if (text.isEmpty()) {
			return baseSize;
		}
		// Account for the last character's visual extent beyond its advance width.
		// The advance width is used for cursor positioning, but the glyph shape may
		// extend further right (e.g. italic overhang, serifs). Without this, the
		// widget may clip the last character.
		final char lastChar = text.charAt(text.length() - 1);
		final GlyphProperty lastGlyph = getGlyphPointer(lastChar);
		if (lastGlyph != null && lastGlyph.exist()) {
			final float visualWidth = lastGlyph.getTextureRenderOffset().x() + lastGlyph.sizeTexture.x();
			final float overhang = visualWidth - lastGlyph.getAdvanceX();
			if (overhang > 0) {
				return baseSize.withX(baseSize.x() + overhang);
			}
		}
		return baseSize;
	}

	@Override
	public Vector2f calculateSizeChar(final Character charcode) {
		final GlyphProperty myGlyphProperty = getGlyphPointer(charcode);
		final int fontHeight = (int) getHeight();
		if (myGlyphProperty == null) {
			if (this.font == null) {
				LOGGER.warn("no Glyph... in no font");
			} else {
				LOGGER.warn("no Glyph... in font : {}", this.font.getName());
			}
			return new Vector2f(0.2f, fontHeight);
		}
		float kerningOffset = 0F;
		if (this.kerning) {
			kerningOffset = myGlyphProperty.kerningGet(this.previousCharcode);
		}
		final Vector2f outputSize = new Vector2f(myGlyphProperty.getAdvanceX() + kerningOffset + getLetterSpacingPixels(),
				fontHeight);
		this.previousCharcode = shownChar(charcode);
		return outputSize;
	}

	@Override
	public void clear() {
		// call upper class
		super.clear();
		this.texturePositions.clear();
		// set display positions :
		this.pointPositions.clear();
		// set the color
		this.colors.clear();
		this.effectClipEnabled = false;
		this.rotated = false;
	}

	@Override
	public void reset() {
		super.reset();
		this.rotated = false;
	}

	/**
	 * Draw the registered text (and its background) in the pass of the window, or of the off-screen target of the veil, with the
	 * projection and the camera of the scope of the widget being drawn ({@code UiFrame}).
	 * @param disableDepthTest not used: ewol never draws with depth
	 */
	@Override
	public void drawDepth(final boolean disableDepthTest) {
		if (isReleased()) {
			return;
		}
		// draw BG in any case:
		this.vectorialDraw.draw(disableDepthTest);

		if (this.vertices.count() <= 0 || this.font == null) {
			return;
		}
		if (drawsEffects()) {
			UiText.instance().drawEffects(this.vertices, this.font.getTexture(), this.font.samplerDesc(), this.matrixApply, OverlayMotion.opacity(),
					this.font.getPad(), effectClip(), effectPasses());
			return;
		}
		UiText.instance().draw(this.vertices, this.font.getTexture(), this.font.samplerDesc(), this.matrixApply, OverlayMotion.opacity());
	}

	/**
	 * Draw the registered text (and its background) in a 3D view, with the projection and the camera of that view given: a text in a 3D
	 * view, as the labels of the editors ({@code BillboardText3D}). The text goes into the pass of the 3D view that is open when there is
	 * one (it cannot be interrupted), else into the pass of the window.
	 *
	 * <p>With the depth test the text is tested {@code LEQUAL} and writes no depth ({@code ewol.text.depth}, Q-R4-20): what is drawn before it
	 * in front hides it, but it hides nothing, so a shape drawn after the text shows over it even when that shape is behind. The caller draws its
	 * texts after every shape of the view, the far ones first.
	 * @param projection the projection of the view, in [-1, 1]
	 * @param camera the camera matrix of the view
	 * @param transformationMatrix the model matrix of the text
	 * @param enableDepthTest true to test the depth, with no write (the pass must have a depth attachment)
	 */
	public void drawMatrix(final Matrix4f projection, final Matrix4f camera, final Matrix4f transformationMatrix, final boolean enableDepthTest) {
		if (isReleased()) {
			return;
		}
		// draw BG in any case, with the projection and the camera of the view:
		this.vectorialDraw.draw(projection, camera);

		if (this.vertices.count() <= 0 || this.font == null) {
			return;
		}
		if (drawsEffects()) {
			UiText.instance().drawEffects(this.vertices, this.font.getTexture(), this.font.samplerDesc(), transformationMatrix, OverlayMotion.opacity(),
					this.font.getPad(), effectClip(), effectPasses(), projection, camera, enableDepthTest);
			return;
		}
		UiText.instance().draw(this.vertices, this.font.getTexture(), this.font.samplerDesc(), transformationMatrix, OverlayMotion.opacity(), projection,
				camera, enableDepthTest);
	}

	@Override
	public void flush() {
		super.flush();
		// the streams of the vertices, sent at the next update of the resources
		this.vertices.set(UiVertices.POSITIONS, VertexFloats.positions(this.pointPositions));
		this.vertices.set(UiVertices.TEXTURE_COORDINATES, VertexFloats.coordinates(this.texturePositions));
		this.vertices.set(UiVertices.COLORS, VertexFloats.colors(this.colors));
		this.vertices.setCount(this.pointPositions.size());
		this.vertices.flush();
	}

	/**
	 * The UI scale changed since the font was loaded: load it again at the new size (the size of a font is in logical
	 * pixels, its glyphs in pixels of the screen). It only swaps the font: this runs in the middle of a measure or of a
	 * print, whose position, colour, clipping and measure bounds must stay as they are.
	 */
	private void followUiScale() {
		if (this.loadedScale != Ewol.getUiScale() && this.currentFontSize != -2) {
			reloadFont(this.currentFontName, this.currentFontSize, false);
		}
	}

	@Override
	public GlyphProperty getGlyphPointer(final Character charcode) {
		followUiScale();
		if (this.font == null) {
			LOGGER.warn("no font...");
			return null;
		}
		return this.font.getGlyph(shownChar(charcode), this.mode);
	}

	/** The letter drawn for a letter of the text: in the case of {@link #setTextTransform}. */
	private Character shownChar(final Character charcode) {
		if (this.letterCase == 0 || charcode == null) {
			return charcode;
		}
		return this.letterCase > 0 ? Character.toUpperCase(charcode) : Character.toLowerCase(charcode);
	}

	/**
	 * Revision of everything the measure of a text depends on in the font: it changes when the font is replaced
	 * and when glyphs are added to it. Two measures of the same text with the same revision give the same size.
	 * @return the revision
	 */
	public long getMetricsRevision() {
		final int glyphCount = this.font == null ? 0 : this.font.getGlyphCount();
		return ((long) this.fontChangeCount << 32) | glyphCount;
	}

	@Override
	public float getHeight() {
		followUiScale();
		if (this.font == null) {
			LOGGER.warn("no font...");
			return 10.0f;
		}
		return this.font.getHeight(this.mode);
	}

	/**
	 * How far the accents of the capitals rise above the top of a line, in pixels: the ring of Å, the highest
	 * capital of Latin-1, in the regular and the bold font. A widget keeps this room above its first line, or
	 * the accents are clipped by its box.
	 * @return the rise, 0 when the accents stay in the line
	 */
	public float calculateAccentRise() {
		followUiScale();
		if (this.font == null) {
			return 0.0f;
		}
		float rise = 0.0f;
		for (final FontMode mode : new FontMode[] { FontMode.REGULAR, FontMode.BOLD }) {
			rise = Math.max(rise, this.font.getGlyph('Å', mode).inkTop - this.font.getHeight(mode));
		}
		return rise;
	}

	@Override
	public float getSize() {
		followUiScale();
		if (this.font == null) {
			LOGGER.warn("no font...");
			return 1.0f;
		}
		return this.font.getFontSize();
	}

	/**
	 * Turn what is printed next by an angle around a point: the positions of the glyph quads are turned as they are
	 * added (the matrix of the compositing is one for the whole draw, so it cannot turn one text differently from the
	 * next). Call {@link #clearRotation()} after the print (in a {@code finally}); a compositing that never calls this is
	 * untouched, and {@link #clear()} and {@link #reset()} clear it. The glyphs of a fill gradient are not turned, and the
	 * clipping of the compositing is not applied to a turned text (neither the cut of a glyph nor the skip of one that is
	 * outside): keep a turned text inside its area.
	 * @param angle the angle in radians, counter-clockwise (y up)
	 * @param originX the x of the point the text turns around
	 * @param originY the y of the point the text turns around
	 */
	public void setRotation(final float angle, final float originX, final float originY) {
		this.rotated = true;
		this.rotationCos = (float) Math.cos(angle);
		this.rotationSin = (float) Math.sin(angle);
		this.rotationOriginX = originX;
		this.rotationOriginY = originY;
	}

	/** Print straight again (the default). */
	public void clearRotation() {
		this.rotated = false;
	}

	private Vector3f turned(final float x, final float y) {
		if (!this.rotated) {
			return new Vector3f(x, y, 0);
		}
		final float dx = x - this.rotationOriginX;
		final float dy = y - this.rotationOriginY;
		return new Vector3f(this.rotationOriginX + this.rotationCos * dx - this.rotationSin * dy,
				this.rotationOriginY + this.rotationSin * dx + this.rotationCos * dy, 0);
	}

	@Override
	public void printChar(final Character charcode) {
		final GlyphProperty myGlyphProperty = getGlyphPointer(charcode);
		if (myGlyphProperty == null) {
			LOGGER.error(" font does not really existed ...");
			return;
		}
		float kerningOffset = 0F;
		if (this.kerning) {
			kerningOffset = myGlyphProperty.kerningGet(this.previousCharcode);
		}
		// 0x01 == 0x20 == ' ';
		if (charcode != 0x01) {
			/*
			 * Bitmap position xA xB yC *------* | | | | yD *------*
			 */
			float dxA = this.position.x() + myGlyphProperty.getTextureRenderOffset().x() + kerningOffset;
			float dxB = dxA + myGlyphProperty.sizeTexture.x();
			// the em box of the glyph fills the line [position.y, position.y + getHeight()]
			float dyC = this.position.y() + myGlyphProperty.getTextureRenderOffset().y();
			float dyD = dyC - myGlyphProperty.sizeTexture.y();

			float tuA = myGlyphProperty.texturePosStart.x();
			float tuB = tuA + myGlyphProperty.texturePosSize.x();
			float tvC = myGlyphProperty.texturePosStart.y();
			float tvD = tvC + myGlyphProperty.texturePosSize.y();
			// the size of the quad, the glyph and the room of the effects around it (a font loaded for them)
			float quadWidth = myGlyphProperty.sizeTexture.x();
			float quadHeight = myGlyphProperty.sizeTexture.y();
			final int pad = this.effects.isEmpty() || this.font == null ? 0 : this.font.getPad();
			if (pad > 0 && quadWidth > 0 && quadHeight > 0) {
				final float padU = myGlyphProperty.texturePosSize.x() * pad / quadWidth;
				final float padV = myGlyphProperty.texturePosSize.y() * pad / quadHeight;
				dxA -= pad;
				dxB += pad;
				dyC += pad;
				dyD -= pad;
				tuA -= padU;
				tuB += padU;
				tvC -= padV;
				tvD += padV;
				quadWidth += 2 * pad;
				quadHeight += 2 * pad;
			}

			// Clipping and drawing area: a text with effects is clipped by the shader (its shadows are moved there), a
			// glyph is only left out when even its farthest shadow is out
			final boolean clipOnGpu = pad > 0;
			final float reach = clipOnGpu ? getShadowShift() : 0.0f;
			if (clipOnGpu) {
				this.effectClipEnabled = this.clippingEnable;
				this.effectClipStart = this.clippingPosStart;
				this.effectClipStop = this.clippingPosStop;
			}
			// the CPU clipping and the cull work on the upright quad: a turned text (setRotation) is not clipped by them
			final boolean clipHere = this.clippingEnable && !this.rotated;
			if (clipHere && (dxB + reach < this.clippingPosStart.x() || dxA - reach > this.clippingPosStop.x()
					|| dyC + reach < this.clippingPosStart.y() || dyD - reach > this.clippingPosStop.y())) {
				// Nothing to display ...
			} else {
				if (clipHere && !clipOnGpu) {
					// generate a positions...
					final float texSizeX = tuB - tuA;
					if (dxA < this.clippingPosStart.x()) {
						// clip display
						final float drawSize = this.clippingPosStart.x() - dxA;
						// update element start display
						dxA = this.clippingPosStart.x();
						final float addElement = texSizeX * drawSize / quadWidth;
						// update texture start X Pos
						tuA += addElement;
					}
					if (dxB > this.clippingPosStop.x()) {
						// clip display
						final float drawSize = dxB - this.clippingPosStop.x();
						// update element start display
						dxB = this.clippingPosStop.x();
						final float addElement = texSizeX * drawSize / quadWidth;
						// update texture start X Pos
						tuB -= addElement;
					}
					final float texSizeY = tvC - tvD;
					if (dyC > this.clippingPosStop.y()) {
						// clip display
						final float drawSize = dyC - this.clippingPosStop.y();
						// update element start display
						dyC = this.clippingPosStop.y();
						final float addElement = texSizeY * drawSize / quadHeight;
						// update texture start X Pos
						tvC -= addElement;
					}
					if (dyD < this.clippingPosStart.y()) {
						// clip display
						final float drawSize = this.clippingPosStart.y() - dyD;
						// update element start display
						dyD = this.clippingPosStart.y();
						final float addElement = texSizeY * drawSize / quadHeight;
						// update texture start X Pos
						tvD += addElement;
					}
				}
				if (dxB <= dxA || dyD >= dyC) {
					// nothing to do ...
				} else if (this.needDisplay && this.fillGradient != null && this.color.equals(this.defaultColorFg)) {
					addGradientQuad((int) dxA, (int) dxB, (int) dyC, (int) dyD, tuA + this.mode.getValue(),
							tuB + this.mode.getValue(), tvC, tvD);
				} else if (this.needDisplay) {
					/*
					 * Bitmap position 0------1 | | | | 3------2
					 */
					final Vector3f drawPosition0 = turned((int) dxA, (int) dyC);
					final Vector3f drawPosition1 = turned((int) dxB, (int) dyC);
					final Vector3f drawPosition2 = turned((int) dxB, (int) dyD);
					final Vector3f drawPosition3 = turned((int) dxA, (int) dyD);
					/*
					 * texture Position : 0------1 | | | | 3------2
					 */
					final Vector2f texturePos0 = new Vector2f(tuA + this.mode.getValue(), tvC);
					final Vector2f texturePos1 = new Vector2f(tuB + this.mode.getValue(), tvC);
					final Vector2f texturePos2 = new Vector2f(tuB + this.mode.getValue(), tvD);
					final Vector2f texturePos3 = new Vector2f(tuA + this.mode.getValue(), tvD);

					// NOTE : Android does not support the Quads elements ...
					/*
					 * Step 1 : ******** ****** **** **
					 *
					 */
					// set texture coordinates :
					this.texturePositions.add(texturePos0);
					this.texturePositions.add(texturePos1);
					this.texturePositions.add(texturePos2);
					// set display positions :
					this.pointPositions.add(drawPosition0);
					this.pointPositions.add(drawPosition1);
					this.pointPositions.add(drawPosition2);
					// set the color
					this.colors.add(this.color);
					this.colors.add(this.color);
					this.colors.add(this.color);
					/*
					 * Step 2 :
					 *
					 * ** **** ****** ********
					 */
					// set texture coordinates :
					this.texturePositions.add(texturePos0);
					this.texturePositions.add(texturePos2);
					this.texturePositions.add(texturePos3);
					// set display positions :
					this.pointPositions.add(drawPosition0);
					this.pointPositions.add(drawPosition2);
					this.pointPositions.add(drawPosition3);
					// set the color
					this.colors.add(this.color);
					this.colors.add(this.color);
					this.colors.add(this.color);
				}
			}
		}
		// Track the visual right edge of this glyph (may exceed advance width)
		final float visualRight = this.position.x() + myGlyphProperty.getTextureRenderOffset().x()
				+ kerningOffset + myGlyphProperty.sizeTexture.x();
		// move the position :
		this.position = this.position
				.withX(this.position.x() + myGlyphProperty.getAdvanceX() + kerningOffset + getLetterSpacingPixels());
		// Ensure sizeDisplayStop includes the full visual extent of this glyph,
		// not just the advance width (important for the last character in a line)
		if (visualRight > this.position.x()) {
			this.sizeDisplayStop = this.sizeDisplayStop.withX(
					Math.max(this.sizeDisplayStop.x(), visualRight));
		}
		// Register the previous character
		this.previousCharcode = shownChar(charcode);
	}

	/**
	 * A glyph in the colors of the fill gradient. A linear gradient is cut along the lines of its stops (whatever its
	 * angle): each band between two stops is a polygon whose corners take the color of their place, so the colors bend
	 * where the stops say. A radial gradient is interpolated from the corners of the glyph.
	 */
	private void addGradientQuad(final int xA, final int xB, final int yC, final int yD, final float tuA, final float tuB,
			final float tvC, final float tvD) {
		final Gradient gradient = this.fillGradient;
		if (gradient.getKind() != Gradient.Kind.LINEAR || gradient.isLinearOnly()) {
			addColoredQuad(xA, xB, yC, yD, tuA, tuB, tvC, tvD);
			return;
		}
		// the corners: x, y, u, v (u and v follow x and y, a cut keeps them right)
		final List<float[]> quad = List.of(new float[] { xA, yC, tuA, tvC }, new float[] { xB, yC, tuB, tvC },
				new float[] { xB, yD, tuB, tvD }, new float[] { xA, yD, tuA, tvD });
		float low = Float.MAX_VALUE;
		float high = -Float.MAX_VALUE;
		for (final float[] corner : quad) {
			final float position = gradientPosition(corner[0], corner[1]);
			low = Math.min(low, position);
			high = Math.max(high, position);
		}
		final List<Float> edges = new ArrayList<>();
		edges.add(low);
		for (final Gradient.Stop stop : gradient.getPaintStops()) {
			if (stop.position() > low && stop.position() < high) {
				edges.add(stop.position());
			}
		}
		edges.add(high);
		edges.sort(null);
		for (int iii = 1; iii < edges.size(); iii++) {
			final float from = edges.get(iii - 1);
			final float to = edges.get(iii);
			if (to <= from) {
				continue;
			}
			final List<float[]> band = clipAlongGradient(clipAlongGradient(quad, from, true), to, false);
			if (band.size() < 3) {
				continue;
			}
			// the side of a hard stop the band is on: the middle of the band
			final float near = (from + to) * 0.5f;
			final float[] first = band.get(0);
			for (int jjj = 1; jjj + 1 < band.size(); jjj++) {
				addGradientVertex(first, near);
				addGradientVertex(band.get(jjj), near);
				addGradientVertex(band.get(jjj + 1), near);
			}
		}
	}

	/**
	 * The part of a convex polygon on one side of a line of the gradient (Sutherland-Hodgman): its points of a position
	 * of at least (or at most) a value.
	 * @param polygon the points: x, y, u, v
	 * @param limit the position of the line
	 * @param above true to keep the positions of at least the limit, false of at most
	 * @return the points of the part, empty when none is on that side
	 */
	private List<float[]> clipAlongGradient(final List<float[]> polygon, final float limit, final boolean above) {
		final List<float[]> out = new ArrayList<>(polygon.size() + 2);
		for (int iii = 0; iii < polygon.size(); iii++) {
			final float[] current = polygon.get(iii);
			final float[] next = polygon.get((iii + 1) % polygon.size());
			final float side = (gradientPosition(current[0], current[1]) - limit) * (above ? 1.0f : -1.0f);
			final float nextSide = (gradientPosition(next[0], next[1]) - limit) * (above ? 1.0f : -1.0f);
			if (side >= 0.0f) {
				out.add(current);
			}
			if (side >= 0.0f != nextSide >= 0.0f) {
				final float ratio = side / (side - nextSide);
				final float[] cut = new float[4];
				for (int jjj = 0; jjj < 4; jjj++) {
					cut[jjj] = current[jjj] + (next[jjj] - current[jjj]) * ratio;
				}
				out.add(cut);
			}
		}
		return out;
	}

	/** A vertex of a glyph in the color of the gradient at its place. */
	private void addGradientVertex(final float[] point, final float near) {
		this.pointPositions.add(new Vector3f(point[0], point[1], 0));
		this.texturePositions.add(new Vector2f(point[2], point[3]));
		this.colors.add(this.fillGradient.colorAt(gradientPosition(point[0], point[1]), near));
	}

	/** A quad of a glyph, each corner in the color of the gradient at its place (its piece's side of a hard stop). */
	private void addColoredQuad(final float xA, final float xB, final float yC, final float yD, final float tuA,
			final float tuB, final float tvC, final float tvD) {
		final float near = gradientPosition((xA + xB) * 0.5f, (yC + yD) * 0.5f);
		final Color color0 = this.fillGradient.colorAt(gradientPosition(xA, yC), near);
		final Color color1 = this.fillGradient.colorAt(gradientPosition(xB, yC), near);
		final Color color2 = this.fillGradient.colorAt(gradientPosition(xB, yD), near);
		final Color color3 = this.fillGradient.colorAt(gradientPosition(xA, yD), near);
		final Vector3f position0 = new Vector3f(xA, yC, 0);
		final Vector3f position1 = new Vector3f(xB, yC, 0);
		final Vector3f position2 = new Vector3f(xB, yD, 0);
		final Vector3f position3 = new Vector3f(xA, yD, 0);
		final Vector2f texture0 = new Vector2f(tuA, tvC);
		final Vector2f texture1 = new Vector2f(tuB, tvC);
		final Vector2f texture2 = new Vector2f(tuB, tvD);
		final Vector2f texture3 = new Vector2f(tuA, tvD);
		this.texturePositions.add(texture0);
		this.texturePositions.add(texture1);
		this.texturePositions.add(texture2);
		this.pointPositions.add(position0);
		this.pointPositions.add(position1);
		this.pointPositions.add(position2);
		this.colors.add(color0);
		this.colors.add(color1);
		this.colors.add(color2);
		this.texturePositions.add(texture0);
		this.texturePositions.add(texture2);
		this.texturePositions.add(texture3);
		this.pointPositions.add(position0);
		this.pointPositions.add(position2);
		this.pointPositions.add(position3);
		this.colors.add(color0);
		this.colors.add(color2);
		this.colors.add(color3);
	}

	/** Where a point stands along the fill gradient, in its box. */
	private float gradientPosition(final float xxx, final float yyy) {
		return this.fillGradient.positionAt(xxx, yyy, this.gradientX0, this.gradientY0, this.gradientX1, this.gradientY1);
	}

	/** Whether the next draw goes through the passes of the effects (a font with room around its glyphs is loaded). */
	private boolean drawsEffects() {
		return !this.effects.isEmpty() && this.font != null && this.font.getPad() > 0;
	}

	/** The clipping of the passes of the effects (x0, y0, x1, y1), null when the text is not clipped by the shader. */
	private float[] effectClip() {
		if (!this.effectClipEnabled) {
			return null;
		}
		return new float[] { this.effectClipStart.x(), this.effectClipStart.y(), this.effectClipStop.x(), this.effectClipStop.y() };
	}

	/** The passes of the effects: the shadows (the last one first: CSS puts the first on top), the outline, then the text, from one set of vertices. */
	/** The colour of a shadow or of an outline: the colour of the text when the style gives none ({@code text-shadow: 0 0 2px}). */
	private Color colorOrText(final Color color) {
		return color != null ? color : this.defaultColorFg;
	}

	private List<UiText.EffectPass> effectPasses() {
		final float scale = this.loadedScale;
		final int pad = this.font.getPad();
		final List<UiText.EffectPass> passes = new ArrayList<>();
		final TextEffects.Stroke stroke = this.effects.getStroke();
		// no wider than the room of the atlas: past it, the outline would read the next glyph
		final float strokeWidth = this.effects.hasStroke() ? Math.min(stroke.width() * scale, pad - 1.0f) : 0.0f;
		final List<TextEffects.Shadow> shadows = this.effects.getShadows();
		for (int iii = shadows.size() - 1; iii >= 0; iii--) {
			final TextEffects.Shadow shadow = shadows.get(iii);
			// whole pixels: the glyphs stay on the texels of the atlas; y goes down in CSS, up here
			passes.add(new UiText.EffectPass(UiText.EffectPass.SHADOW, Math.round(shadow.offsetX() * scale), -Math.round(shadow.offsetY() * scale),
					strokeWidth, shadow.blur() * 0.5f * scale, colorOrText(shadow.color())));
		}
		if (strokeWidth > 0.0f) {
			passes.add(new UiText.EffectPass(UiText.EffectPass.OUTLINE, 0.0f, 0.0f, strokeWidth, 0.0f, colorOrText(stroke.color())));
		}
		passes.add(new UiText.EffectPass(UiText.EffectPass.TEXT, 0.0f, 0.0f, 0.0f, 0.0f, this.defaultColorFg));
		return passes;
	}

	/** How far a shadow moves the text, in pixels of the screen (its largest offset, rounded up). */
	private float getShadowShift() {
		float shift = 0.0f;
		for (final TextEffects.Shadow shadow : this.effects.getShadows()) {
			shift = Math.max(shift, Math.max(Math.abs(shadow.offsetX()), Math.abs(shadow.offsetY())));
		}
		return (float) Math.ceil(shift * this.loadedScale) + 1.0f;
	}

	/** The room of the atlas the effects ask: the one of the effects drawn or of the largest ones kept for. */
	private int getWantedPad(final float scale) {
		return Math.max(this.effects.getAtlasPad(scale), this.effectRoom.getAtlasPad(scale));
	}

	/**
	 * Draw shadows and an outline under the text ({@code text-shadow}, {@code -webkit-text-stroke} of a theme). The
	 * font is loaded again with room around its glyphs, and the text is drawn once per effect then once itself; a text
	 * without effects keeps its single pass. Set it before printing (the glyphs printed before keep the old font).
	 * @param effects the effects, {@link TextEffects#NONE} or null for none
	 */
	public void setTextEffects(final TextEffects effects) {
		setTextEffects(effects, this.effectRoom);
	}

	/**
	 * Draw effects under the text, the atlas keeping room for larger ones: a text whose effects change with the state
	 * of its widget (a glow on hover) keeps one atlas for all of them, nothing is loaded at the change.
	 * @param effects the effects drawn, null for none
	 * @param room the largest effects the atlas keeps room for, null for the ones drawn only
	 */
	public void setTextEffects(final TextEffects effects, final TextEffects room) {
		storeEffects(effects, room);
		if (this.currentFontSize != -2 && getWantedPad(Ewol.getUiScale()) != this.loadedPad) {
			reloadFont(this.currentFontName, this.currentFontSize, false);
		}
	}

	/** Keep the effects, the font is not loaded. */
	private void storeEffects(final TextEffects effects, final TextEffects room) {
		this.effects = effects == null ? TextEffects.NONE : effects;
		this.effectRoom = room == null ? TextEffects.NONE : room;
	}

	/**
	 * Use a font and draw effects under the text, in one load of the font (setting them one after the other may load
	 * it twice: the effects choose its atlas).
	 * @param fontName the name of the font, empty for the one of the configuration
	 * @param fontSize the size in logical pixels, 0 for the one of the configuration
	 * @param effects the effects drawn, null for none
	 * @param room the largest effects the atlas keeps room for, null for the ones drawn only
	 */
	public void setFont(final String fontName, final int fontSize, final TextEffects effects, final TextEffects room) {
		storeEffects(effects, room);
		final boolean sameFont = fontName.equals(this.currentFontName) && fontSize == this.currentFontSize;
		if (sameFont && this.loadedScale == Ewol.getUiScale() && getWantedPad(this.loadedScale) == this.loadedPad) {
			return;
		}
		reloadFont(fontName, fontSize, !sameFont);
	}

	/**
	 * The loads of a font this text made (each one builds or takes an atlas): a test checks that a change of state
	 * loads none.
	 * @return the count
	 */
	public int getFontLoadCount() {
		return this.fontLoadCount;
	}

	/** @return the effects drawn under the text, {@link TextEffects#NONE} for none */
	public TextEffects getTextEffects() {
		return this.effects;
	}

	/**
	 * The passes a draw makes: 1 for a text, one more per shadow and for the outline.
	 * @return the count
	 */
	public int getDrawPassCount() {
		return 1 + this.effects.getEffectPassCount();
	}

	/**
	 * The room added after each letter ({@code letter-spacing} of CSS, after the last one too), in logical pixels: the
	 * measures count it.
	 * @param spacing the room, 0 for none (may be negative)
	 */
	public void setLetterSpacing(final float spacing) {
		if (spacing != this.letterSpacing) {
			this.letterSpacing = spacing;
			this.fontChangeCount++;
		}
	}

	/** @return the room added after each letter, in logical pixels */
	public float getLetterSpacing() {
		return this.letterSpacing;
	}

	private float getLetterSpacingPixels() {
		return this.letterSpacing == 0.0f ? 0.0f : this.letterSpacing * Ewol.getUiScale();
	}

	/**
	 * The case the letters are drawn and measured in ({@code text-transform} of CSS); the text itself is kept.
	 * @param transform {@code uppercase}, {@code lowercase}, or {@code none} (null too)
	 */
	public void setTextTransform(final String transform) {
		final int value = "uppercase".equals(transform) ? 1 : "lowercase".equals(transform) ? -1 : 0;
		if (value != this.letterCase) {
			this.letterCase = value;
			this.fontChangeCount++;
		}
	}

	/**
	 * Draw the text printed in the default color ({@link #setDefaultColorFg}) in a gradient over a box (a color of the
	 * markup keeps its color). Set it before printing.
	 * @param gradient the gradient, null for the plain color
	 * @param origin the bottom left of the box (y up), in the coordinates of the text
	 * @param size the size of the box
	 */
	public void setFillGradient(final Gradient gradient, final Vector2f origin, final Vector2f size) {
		this.fillGradient = gradient;
		if (gradient != null) {
			this.gradientX0 = origin.x();
			this.gradientY0 = origin.y();
			this.gradientX1 = origin.x() + size.x();
			this.gradientY1 = origin.y() + size.y();
		}
	}

	/**
	 * Use a font. Its size is in logical pixels, like every size of ewol: the glyphs are made at that size times the UI
	 * scale ({@code Ewol.setUiScale}), so that the text stays sharp at any scale.
	 * @param inputFontName the name of the font, empty for the one of the configuration
	 * @param inputFontSize the size in logical pixels, 0 for the one of the configuration
	 */
	@Override
	public void setFont(final String inputFontName, final int inputFontSize) {
		setFont(inputFontName, inputFontSize, this.effects, this.effectRoom);
	}

	/**
	 * Load the font at its size times the UI scale.
	 * @param inputFontName the name of the font, empty for the one of the configuration
	 * @param inputFontSize the size in logical pixels, 0 for the one of the configuration
	 * @param clearFirst true to clear what was printed and the state of the text (a new font asked by the widget),
	 * false to only swap the font (the UI scale changed)
	 */
	private void reloadFont(final String inputFontName, final int inputFontSize, final boolean clearFirst) {
		String fontName = inputFontName;
		int fontSize = inputFontSize;
		// remove old one
		final ResourceTexturedFont previousFont = this.font;
		if (fontSize <= 0) {
			fontSize = Configs.getConfigFonts().getSize();
		}
		if (fontName.isEmpty()) {
			fontName = Configs.getConfigFonts().getName();
		}

		if (clearFirst) {
			clear();
		}
		final float scale = Ewol.getUiScale();
		this.loadedScale = scale;
		// a text with effects reads around its glyphs: its atlas keeps room there (another atlas than the plain one)
		final int pad = getWantedPad(scale);
		this.loadedPad = pad;
		// the name is kept even when no font loads: asking the same again does not try (and log) again
		this.currentFontName = inputFontName;
		this.currentFontSize = inputFontSize;
		final ConfigFont fonts = Configs.getConfigFonts();
		ResourceTexturedFont loaded = null;
		if (fonts.has(fontName)) {
			loaded = createFont(fonts.getFontUri(fontName), fontSize, scale, pad);
		} else if (UNKNOWN_FONTS.add(fontName)) {
			LOGGER.warn("The font '{}' is not registered (Configs.getConfigFonts().add), the font of the configuration "
					+ "'{}' is used", fontName, fonts.getName());
		}
		if (loaded == null && !fontName.equals(fonts.getName()) && fonts.has(fonts.getName())) {
			// an unknown name (a font of a theme that is not registered) or a font refused: the font of the configuration
			loaded = createFont(fonts.getFontUri(fonts.getName()), fontSize, scale, pad);
		}
		if (loaded == null) {
			if (!this.noFontLogged) {
				this.noFontLogged = true;
				LOGGER.error("Can not load the font '{}' nor the font of the configuration '{}'", fontName, fonts.getName());
			}
			return;
		}
		this.font = own(loaded);
		releaseOwned(previousFont);
		this.fontChangeCount++;
		this.fontLoadCount++;
	}

	/** The textured font of a file at a size and with a room around its glyphs, null when it can not be used. */
	private static ResourceTexturedFont createFont(final Uri file, final int fontSize, final float scale, final int pad) {
		final Uri fontUri = file.clone();
		fontUri.setProperty("size", Integer.toString(Math.max(1, Math.round(fontSize * scale))));
		if (pad > 0) {
			fontUri.setProperty("pad", Integer.toString(pad));
		}
		LOGGER.trace("font={} fontSize={}", file, fontSize);
		return ResourceTexturedFont.create(fontUri);
	}

	@Override
	public void setFontMode(final FontMode mode) {
		if (this.font != null) {
			this.mode = this.font.getWrappingMode(mode);
		}
	}

	@Override
	public void setFontName(final String fontName) {
		setFont(fontName, this.currentFontSize);
	}

	@Override
	public void setFontSize(final int fontSize) {
		setFont(this.currentFontName, fontSize);
	}

}
