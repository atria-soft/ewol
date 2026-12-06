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
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.backend3d.OpenGL.RenderMode;
import org.atriasoft.gale.resource.ResourceProgram;
import org.atriasoft.gale.resource.ResourceTexture2;
import org.atriasoft.gale.resource.ResourceVirtualArrayObject;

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
 */
public class CompositingIcons extends Compositing {
	private final ResourceVirtualArrayObject vbo;
	private final ResourceProgram program;
	private int uniformProjection = -1;
	private int uniformTransformation = -1;
	private int uniformView = -1;
	private ResourceTexture2 texture = null;
	private IconAtlas atlas = null;
	private final List<Vector3f> coords = new ArrayList<>();
	private final List<Vector2f> textureCoords = new ArrayList<>();
	private final List<Color> colors = new ArrayList<>();

	public CompositingIcons() {
		this.vbo = own(ResourceVirtualArrayObject.createDynamic());
		this.vbo.setName("[VBO] of " + getClass().getCanonicalName());
		this.program = own(ResourceProgram.create(new Uri("DATA", "textured3D.vert", "ewol"),
				new Uri("DATA", "textured3D.frag", "ewol")));
		if (this.program != null) {
			this.uniformTransformation = this.program.getUniform("in_matrixTransformation");
			this.uniformProjection = this.program.getUniform("in_matrixProjection");
			this.uniformView = this.program.getUniform("in_matrixView");
		}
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
		this.vbo.setPosition(this.coords.toArray(new Vector3f[0]));
		this.vbo.setTextureCoordinate(this.textureCoords.toArray(new Vector2f[0]));
		this.vbo.setColors(this.colors.toArray(new Color[0]));
		this.vbo.setVertexCount(this.coords.size());
		this.vbo.flush();
	}

	@Override
	public void draw(final boolean disableDepthTest) {
		if (isReleased() || this.texture == null || this.program == null || this.coords.isEmpty()) {
			return;
		}
		if (disableDepthTest) {
			OpenGL.disable(OpenGL.Flag.flag_depthTest);
		} else {
			OpenGL.enable(OpenGL.Flag.flag_depthTest);
		}
		final Matrix4f projection = OpenGL.getMatrix();
		final Matrix4f camera = OpenGL.getCameraMatrix();
		this.program.use();
		applyOpacity(this.program);
		OpenGL.enable(OpenGL.Flag.flag_blend);
		this.vbo.bindForRendering();
		this.program.uniformMatrix(this.uniformProjection, projection);
		this.program.uniformMatrix(this.uniformTransformation, this.matrixApply);
		this.program.uniformMatrix(this.uniformView, camera);
		this.texture.bindForRendering(0);
		if (this.vbo.getVertexCount() > 0) {
			this.vbo.renderArrays(RenderMode.TRIANGLE);
		}
		this.vbo.unBindForRendering();
		this.program.unUse();
		OpenGL.disable(OpenGL.Flag.flag_blend);
	}
}
