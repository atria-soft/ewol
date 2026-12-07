/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.render.UiImages;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.resource.ResourceTexture2;

/**
 * Many small icons in one layer: each {@link #print} adds a quad of an {@link IconAtlas}, tinted
 * with a color, and the whole layer draws in one call. A list draws the icons of all its rows so,
 * without one widget (nor one texture) per row.
 *
 * <pre>{@code
 * icons.setAtlas(IconAtlas.get(18, List.of("folder", "file")));
 * icons.clear();
 * icons.print("folder", new Vector2f(12, 40), folderColor);
 * icons.flush();
 * // in onDraw(): icons.draw();
 * }</pre>
 * Drawn through gale's render API by {@link UiImages} (the native program {@code textured3DNative}, lot R4.2d of
 * gale/doc/RENDER_R4_EWOL.md), from the vertices kept by the layer ({@link UiVertices}).
 */
public class CompositingIcons extends Compositing {
	private final UiVertices vertices;
	private ResourceTexture2 texture = null;
	private IconAtlas atlas = null;
	private final List<Vector3f> coords = new ArrayList<>();
	private final List<Vector2f> textureCoords = new ArrayList<>();
	private final List<Color> colors = new ArrayList<>();

	public CompositingIcons() {
		this.vertices = own(UiVertices.create("[VBO] of " + getClass().getCanonicalName()));
	}

	/**
	 * Choose the icons this layer draws (nothing is done when it is the same atlas).
	 * @param atlas the atlas
	 */
	public void setAtlas(final IconAtlas atlas) {
		if (this.atlas == atlas) {
			return;
		}
		this.atlas = atlas;
		if (this.texture == null) {
			this.texture = own(new ResourceTexture2());
		}
		this.texture.set(atlas.getImage());
	}

	/**
	 * @return the atlas drawn, null before {@link #setAtlas}
	 */
	public IconAtlas getAtlas() {
		return this.atlas;
	}

	/**
	 * Add an icon at the size of the atlas.
	 * @param name  the icon
	 * @param pos   its bottom left corner, in pixels (rounded so that it stays sharp)
	 * @param color its color
	 */
	public void print(final String name, final Vector2f pos, final Color color) {
		if (this.atlas == null) {
			return;
		}
		print(name, pos, this.atlas.getIconSize(), color);
	}

	/**
	 * Add an icon.
	 * @param name  the icon
	 * @param pos   its bottom left corner, in pixels
	 * @param size  its size, in pixels
	 * @param color its color
	 */
	public void print(final String name, final Vector2f pos, final float size, final Color color) {
		if (this.atlas == null) {
			return;
		}
		final float[] rect = this.atlas.textureRect(name);
		if (rect == null) {
			return;
		}
		final float x0 = Math.round(pos.x());
		final float y0 = Math.round(pos.y());
		final float x1 = x0 + size;
		final float y1 = y0 + size;
		// two triangles; v = 0 is the top of the image
		addVertex(x0, y0, rect[0], rect[3], color);
		addVertex(x1, y0, rect[2], rect[3], color);
		addVertex(x1, y1, rect[2], rect[1], color);
		addVertex(x1, y1, rect[2], rect[1], color);
		addVertex(x0, y1, rect[0], rect[1], color);
		addVertex(x0, y0, rect[0], rect[3], color);
	}

	private void addVertex(final float xxx, final float yyy, final float uuu, final float vvv, final Color color) {
		this.coords.add(new Vector3f(xxx, yyy, 0));
		this.textureCoords.add(new Vector2f(uuu, vvv));
		this.colors.add(color);
	}

	@Override
	public void clear() {
		super.clear();
		this.coords.clear();
		this.textureCoords.clear();
		this.colors.clear();
	}

	@Override
	public void flush() {
		this.vertices.set(UiVertices.POSITIONS, VertexFloats.positions(this.coords));
		this.vertices.set(UiVertices.TEXTURE_COORDINATES, VertexFloats.coordinates(this.textureCoords));
		this.vertices.set(UiVertices.COLORS, VertexFloats.colors(this.colors));
		this.vertices.setCount(this.coords.size());
		this.vertices.flush();
	}

	/**
	 * draw the registered icons in the pass of the window (or of the off-screen target of the veil): nothing before the atlas is sent
	 * @param disableDepthTest not used: ewol never draws with depth
	 */
	@Override
	public void draw(final boolean disableDepthTest) {
		if (isReleased() || this.texture == null || this.coords.isEmpty() || this.vertices.count() <= 0) {
			return;
		}
		UiImages.instance().draw(this.vertices, this.texture.getTexture(), this.texture.samplerDesc(), this.matrixApply, OverlayMotion.opacity());
	}
}
