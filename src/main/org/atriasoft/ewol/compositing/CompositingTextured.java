/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.resource.ResourceThemeImage;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.render.Wrap;
import org.atriasoft.gale.resource.ResourceProgram;
import org.atriasoft.gale.resource.ResourceVirtualArrayObject;

/**
 * Triangles drawn with an image (one per layer): the fill of a box (its rectangle with round corners or its shape,
 * the anti-aliased fringe included) with texture coordinates computed from where a tile of the image lies, and the
 * quads of a frame cut in nine ({@link NineSlice}). The color of a vertex multiplies the image: white, its alpha the
 * fringe's. Drawn with ewol's {@code textured3D} program.
 */
public class CompositingTextured extends CompositingGC {
	/** The most images a layer keeps (one per state of a style is a handful); past it, all but the current go. */
	private static final int MAX_KEPT_IMAGES = 8;
	private final List<Vector2f> outCoordinates = new ArrayList<>();
	/**
	 * The images this layer showed, by uri and sampling, kept (owned) for its life: a style that changes its image on
	 * hover switches between textures already read, without reading the file again.
	 */
	private final Map<String, ResourceThemeImage> keptImages = new HashMap<>();
	private ResourceThemeImage image = null;
	/**
	 * The program and the vertex array of the images, drawn through the facade until lot R4.2d: the shapes of the base class draw
	 * through the render API ({@code UiVertices}), this layer only has the image to draw with, so the base class's vertices go
	 * unused here and these stay as they were.
	 */
	private final ResourceProgram oGLprogram;
	private int oGLMatrixProjection = -1; //!< openGL id on the element (Projection matrix)
	private int oGLMatrixTransformation = -1; //!< openGL id on the element (transformation matrix)
	private int oGLMatrixView = -1; //!< openGL id on the element (view matrix)
	private final ResourceVirtualArrayObject vbo;

	/** A layer with no image yet ({@link #setImage}). */
	public CompositingTextured() {
		this.oGLprogram = own(ResourceProgram.create(new Uri("DATA", "textured3D.vert", "ewol"),
				new Uri("DATA", "textured3D.frag", "ewol")));
		if (this.oGLprogram != null) {
			this.oGLMatrixTransformation = this.oGLprogram.getUniform("in_matrixTransformation");
			this.oGLMatrixProjection = this.oGLprogram.getUniform("in_matrixProjection");
			this.oGLMatrixView = this.oGLprogram.getUniform("in_matrixView");
		}
		this.vbo = own(ResourceVirtualArrayObject.createDynamic());
		this.vbo.setName("[VBO] of ewol::compositing::Textured");
	}

	/**
	 * The image drawn. Every image the layer showed stays kept until the layer is released (at most
	 * {@value #MAX_KEPT_IMAGES}), so going back to one costs nothing.
	 * @param uri the image, null for none
	 * @param nearest true to sample the nearest texel
	 * @param wrapU the wrap along x
	 * @param wrapV the wrap along y
	 * @return the image, null when there is none or it can not be read
	 */
	public ResourceThemeImage setImage(final Uri uri, final boolean nearest, final Wrap wrapU, final Wrap wrapV) {
		if (uri == null) {
			this.image = null;
			return null;
		}
		final String key = uri + "#" + nearest + "," + wrapU + "," + wrapV;
		ResourceThemeImage next = this.keptImages.get(key);
		if (next == null) {
			next = own(ResourceThemeImage.create(uri, nearest, wrapU, wrapV));
			if (this.keptImages.size() >= MAX_KEPT_IMAGES) {
				for (final ResourceThemeImage old : this.keptImages.values()) {
					if (old != this.image) {
						releaseOwned(old);
					}
				}
				this.keptImages.values().removeIf(old -> old != this.image);
			}
			this.keptImages.put(key, next);
		}
		this.image = next;
		return next.isValid() ? next : null;
	}

	/**
	 * Whether the layer has something to draw with an image that is not on the graphic card yet: it draws nothing
	 * until then, and the box asks for one more frame.
	 */
	public boolean isWaitingForImage() {
		return !isReleased() && this.image != null && this.image.isValid() && !this.image.isLoaded()
				&& this.vbo.getVertexCount() > 0;
	}

	/** The image drawn, null for none. */
	public ResourceThemeImage getImage() {
		return this.image;
	}

	@Override
	public void clear() {
		super.clear();
		this.vbo.clear();
		this.outCoordinates.clear();
	}

	/** The texture coordinates of the triangles made since the last ones: from where the tile lies. */
	private void mapNewVertices(final float[] tile) {
		for (int iii = this.outCoordinates.size(); iii < this.outTriangles.size(); iii++) {
			final Vector3f point = this.outTriangles.get(iii);
			this.outCoordinates.add(new Vector2f((point.x() - tile[0]) / tile[2], (tile[1] - point.y()) / tile[3]));
		}
	}

	/**
	 * The fill of a box with the image: a rectangle with a radius per corner, or a contour; under a border that hides
	 * the edge of the fill ({@code hardEdge}) it stops in the middle of the border, as
	 * {@link #addFill(Vector2f, Vector2f, Insets, BorderRadius, float[], boolean)}, else its edge fades over one pixel.
	 * @param position the bottom left of the box
	 * @param size the size of the box
	 * @param thickness the border of the box
	 * @param radius the radius of the corners (for a rectangle)
	 * @param outline the contour of the shape ({@link BoxShape#outline}), null for a rectangle
	 * @param hardEdge true when an opaque border hides the edge of the fill
	 * @param tile where a tile of the image lies: left, top, width, height ({@link BackgroundImage#tile})
	 * @param opacity the alpha the image is multiplied by
	 */
	public void addImageFill(final Vector2f position, final Vector2f size, final Insets thickness, final BorderRadius radius,
			final float[] outline, final boolean hardEdge, final float[] tile, final float opacity) {
		setPaintFillColor(new Color(1.0f, 1.0f, 1.0f, opacity));
		addFill(position, size, thickness, radius, outline, hardEdge);
		mapNewVertices(tile);
	}

	/**
	 * A quad of the image (a piece of a frame cut in nine).
	 * @param quad where it lies and the part of the image it shows
	 * @param opacity the alpha the image is multiplied by
	 */
	public void addQuad(final NineSlice.Quad quad, final float opacity) {
		final Color white = new Color(1.0f, 1.0f, 1.0f, opacity);
		final Vector3f bottomLeft = new Vector3f(quad.x0(), quad.y0(), 0);
		final Vector3f bottomRight = new Vector3f(quad.x1(), quad.y0(), 0);
		final Vector3f topRight = new Vector3f(quad.x1(), quad.y1(), 0);
		final Vector3f topLeft = new Vector3f(quad.x0(), quad.y1(), 0);
		final Vector2f uvBottomLeft = new Vector2f(quad.uLeft(), quad.vBottom());
		final Vector2f uvBottomRight = new Vector2f(quad.uRight(), quad.vBottom());
		final Vector2f uvTopRight = new Vector2f(quad.uRight(), quad.vTop());
		final Vector2f uvTopLeft = new Vector2f(quad.uLeft(), quad.vTop());
		addVertex(bottomLeft, uvBottomLeft, white);
		addVertex(bottomRight, uvBottomRight, white);
		addVertex(topRight, uvTopRight, white);
		addVertex(bottomLeft, uvBottomLeft, white);
		addVertex(topRight, uvTopRight, white);
		addVertex(topLeft, uvTopLeft, white);
	}

	private void addVertex(final Vector3f point, final Vector2f coordinate, final Color color) {
		this.outTriangles.add(point);
		this.outColors.add(color);
		this.outCoordinates.add(coordinate);
	}

	/** The texture coordinates of each vertex, for the tests. */
	public List<Vector2f> getCoordinates() {
		return this.outCoordinates;
	}

	/** The vertices (three per triangle), for the tests. */
	public List<Vector3f> getVertices() {
		return this.outTriangles;
	}

	@Override
	public void flush() {
		// a vertex made by a drawing call of the colors has no coordinate: the corner of the image
		while (this.outCoordinates.size() < this.outTriangles.size()) {
			this.outCoordinates.add(Vector2f.ZERO);
		}
		this.vbo.setTextureCoordinate(this.outCoordinates.toArray(Vector2f[]::new));
		this.vbo.setPosition(this.outTriangles.toArray(Vector3f[]::new));
		this.vbo.setColors(this.outColors.toArray(Color[]::new));
		this.vbo.setVertexCount(this.outTriangles.size());
		// the image draws these vertices, the base class's are not drawn: they are not sent
		this.vbo.flush();
	}

	@Override
	public void draw(final boolean disableDepthTest) {
		if (isReleased() || this.vbo.getVertexCount() <= 0 || this.oGLprogram == null || this.image == null
				|| !this.image.isValid() || !this.image.isLoaded()) {
			return;
		}
		final boolean wasBlending = OpenGL.isEnabled(OpenGL.Flag.flag_blend);
		OpenGL.enable(OpenGL.Flag.flag_blend);
		OpenGL.blendFuncAuto();
		final Matrix4f projMatrix = OpenGL.getMatrix();
		final Matrix4f camMatrix = OpenGL.getCameraMatrix();
		this.oGLprogram.use();
		applyOpacity(this.oGLprogram);
		this.vbo.bindForRendering();
		this.oGLprogram.uniformMatrix(this.oGLMatrixProjection, projMatrix);
		this.oGLprogram.uniformMatrix(this.oGLMatrixTransformation, this.matrixApply);
		this.oGLprogram.uniformMatrix(this.oGLMatrixView, camMatrix);
		this.image.bindForRendering(0);
		this.vbo.renderArrays(OpenGL.RenderMode.TRIANGLE);
		this.image.unBindForRendering();
		this.vbo.unBindForRendering();
		this.oGLprogram.unUse();
		if (!wasBlending) {
			OpenGL.disable(OpenGL.Flag.flag_blend);
		}
	}
}
