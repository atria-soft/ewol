/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.render.UiImages;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.resource.ResourceTexture2;
import org.atriasoft.gale.resource.ResourceTextureFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An image (a file, a picture of the program) drawn as a quad, or a part of it. Drawn through gale's render API by {@link UiImages}
 * (the native program {@code textured3DNative}, lot R4.2d of gale/doc/RENDER_R4_EWOL.md), from the vertices kept by the compositing
 * ({@link UiVertices}); the texture is the one of the resource, sampled as the resource describes.
 */
public class CompositingImage extends Compositing {
	private static final Logger LOGGER = LoggerFactory.getLogger(CompositingImage.class);
	public static final int NB_VBO = 3;
	public static final int SIZE_AUTO = 0;
	public static final int VBO_ID_COLOR = 2;
	// VBO table property:
	public static final int VBO_ID_COORD = 0;
	public static final int VBO_ID_COORD_TEX = 1;
	private float angle = 0; //!< Angle to set at the axes
	private Color color = new Color(1, 1, 1); //!< The text foreground color
	private Uri filename;
	private Vector3f position = Vector3f.ZERO; //!< The current position to draw
	private Vector2i requestSize = new Vector2i(2, 2);

	private ResourceTextureFile resource = null; //!< texture resources
	private ResourceTexture2 resourceImage = null; //!< texture resources
	private final UiVertices vertices = own(UiVertices.create("[VBO] of ewol::compositing::Image"));

	private Color[] vboDataColors = null;
	private Vector3f[] vboDataCoords = null;
	private Vector2f[] vboDataCoordsTex = null;

	public CompositingImage() {
		this(new Uri("DATA", ""), CompositingImage.SIZE_AUTO);
	}

	/**
	 * generic ructor
	 * @param uri URI of the file that might be loaded
	 * @param size for the image when Verctorial image loading is requested
	 */
	public CompositingImage(final Uri uri, final int size) {
		this.filename = uri;
		setSource(uri, size);
	}

	/**
	 * clear alll tre registered element in the current element
	 */
	@Override
	public void clear() {
		// call upper class
		super.clear();
		// reset Buffer :
		this.vertices.clear();
		// reset temporal variables :
		this.position = Vector3f.ZERO;
		this.color = Color.WHITE;
		this.angle = 0;
	}

	/**
	 * draw the registered quad in the pass of the window (or of the off-screen target of the veil): nothing before the texture is sent
	 * @param disableDepthTest not used: ewol never draws with depth
	 */
	@Override
	public void draw(final boolean disableDepthTest) {
		final ResourceTexture2 texture = textureToDraw();
		if (texture != null) {
			UiImages.instance().draw(this.vertices, texture.getTexture(), texture.samplerDesc(), this.matrixApply, OverlayMotion.opacity());
		}
	}

	/** The texture of the quad, null when there is nothing to draw: released, no quad registered, or no image (a normal case). */
	private ResourceTexture2 textureToDraw() {
		if (isReleased() || this.vertices.count() <= 0) {
			return null;
		}
		return this.resourceImage != null ? this.resourceImage : this.resource;
	}

	@Override
	public void flush() {
		if (this.vboDataCoords == null) {
			return;
		}
		this.vertices.set(UiVertices.POSITIONS, VertexFloats.positions(List.of(this.vboDataCoords)));
		this.vertices.set(UiVertices.TEXTURE_COORDINATES, VertexFloats.coordinates(List.of(this.vboDataCoordsTex)));
		this.vertices.set(UiVertices.COLORS, VertexFloats.colors(List.of(this.vboDataColors)));
		this.vertices.setCount(this.vboDataCoords.length);
		this.vertices.flush();
	}

	/**
	 * get the current display position (sometime needed in the gui control)
	 * @return the current position.
	 */
	public Vector3f getPos() {
		return this.position;
	}

	/**
	 * get the source image registered size in the file (<0 when multiple size image)
	 * @return tre image registered size
	 */
	public Vector2i getRealSize() {
		if (this.resource == null && this.resourceImage == null) {
			return Vector2i.ZERO;
		}
		if (this.resource != null) {
			return this.resource.getRealSize();
		}
		return this.resourceImage.getUsableSize();
	}

	/**
	 * Sometimes the user declare an image but not allocate the ressources all the time, this is to know it ..
	 * @return the validity od the resources.
	 */
	public boolean hasSources() {
		return this.resource != null;
	}

	public void print(final Vector2f size) {
		printPart(size, Vector2f.ZERO, Vector2f.ONE);
	}

	/**
	 * add a compleate of the image to display with the requested size
	 * @param size size of the output image
	 */
	public void print(final Vector2i size) {
		print(new Vector2f(size.x(), size.y()));
	}

	/**
	 * add a part of the image to display with the requested size
	 * @param size size of the output image
	 * @param sourcePosStart Start position in the image [0..1] (can be bigger but this repeat the image).
	 * @param sourcePosStop Stop position in the image [0..1] (can be bigger but this repeat the image).
	 */
	public void printPart(final Vector2f size, final Vector2f sourcePosStartIn, final Vector2f sourcePosStopIn) {
		if (this.resource == null && this.resourceImage == null) {
			return;
		}
		final Vector2f openGLSize;
		final Vector2i usefulSize;
		if (this.resource != null) {
			openGLSize = new Vector2f(this.resource.getOpenGlSize().x(), this.resource.getOpenGlSize().y());
			usefulSize = this.resource.getUsableSize();
		} else {
			openGLSize = new Vector2f(this.resourceImage.getOpenGlSize().x(), this.resourceImage.getOpenGlSize().y());
			usefulSize = this.resourceImage.getUsableSize();
		}
		final Vector2f ratio = new Vector2f(usefulSize.x() / openGLSize.x(), usefulSize.y() / openGLSize.y());
		final Vector2f sourcePosStart = sourcePosStartIn.multiply(ratio);
		final Vector2f sourcePosStop = sourcePosStopIn.multiply(ratio);
		LOGGER.trace("     openGLSize={} usableSize={} start={} stop={}", openGLSize, usefulSize, sourcePosStart, sourcePosStop);
		
		this.vboDataColors = new Color[6];
		this.vboDataCoords = new Vector3f[6];
		this.vboDataCoordsTex = new Vector2f[6];

		if (this.angle == 0.0f) {
			Vector3f point = this.position;
			int indexElem = 0;

			Vector2f tex = new Vector2f(sourcePosStart.x(), sourcePosStop.y());
			this.vboDataCoords[indexElem] = point;
			this.vboDataCoordsTex[indexElem] = tex;
			this.vboDataColors[indexElem] = this.color;
			indexElem++;

			tex = new Vector2f(sourcePosStop.x(), sourcePosStop.y());
			point = new Vector3f(this.position.x() + size.x(), this.position.y(), 0);
			this.vboDataCoords[indexElem] = point;
			this.vboDataCoordsTex[indexElem] = tex;
			this.vboDataColors[indexElem] = this.color;
			indexElem++;

			tex = new Vector2f(sourcePosStop.x(), sourcePosStart.y());
			point = new Vector3f(this.position.x() + size.x(), this.position.y() + size.y(), 0);
			this.vboDataCoords[indexElem] = point;
			this.vboDataCoordsTex[indexElem] = tex;
			this.vboDataColors[indexElem] = this.color;
			indexElem++;

			this.vboDataCoords[indexElem] = point;
			this.vboDataCoordsTex[indexElem] = tex;
			this.vboDataColors[indexElem] = this.color;
			indexElem++;

			tex = new Vector2f(sourcePosStart.x(), sourcePosStart.y());
			point = new Vector3f(this.position.x(), this.position.y() + size.y(), 0);
			this.vboDataCoords[indexElem] = point;
			this.vboDataCoordsTex[indexElem] = tex;
			this.vboDataColors[indexElem] = this.color;
			indexElem++;

			tex = new Vector2f(sourcePosStart.x(), sourcePosStop.y());
			point = new Vector3f(this.position.x(), this.position.y(), 0);
			this.vboDataCoords[indexElem] = point;
			this.vboDataCoordsTex[indexElem] = tex;
			this.vboDataColors[indexElem] = this.color;

			return;
		}

		final Vector3f center = this.position.add(new Vector3f(size.x(), size.y(), 0)).divide(2.0f);

		final Vector3f limitedSize = new Vector3f(size.x() * 0.5f, size.y() * 0.5f, 0.0f);

		Vector3f point = Vector3f.ZERO;

		Vector2f tex = new Vector2f(sourcePosStart.x(), sourcePosStop.y());

		int indexElem = 0;

		point = new Vector3f(-limitedSize.x(), -limitedSize.y(), 0);
		point = point.rotateNew(new Vector3f(0, 0, 1), this.angle).add(center);
		this.vboDataCoords[indexElem] = point;
		this.vboDataCoordsTex[indexElem] = tex;
		this.vboDataColors[indexElem] = this.color;
		indexElem++;

		tex = new Vector2f(sourcePosStop.x(), sourcePosStop.y());
		point = new Vector3f(limitedSize.x(), -limitedSize.y(), 0);
		point = point.rotateNew(new Vector3f(0, 0, 1), this.angle).add(center);
		this.vboDataCoords[indexElem] = point;
		this.vboDataCoordsTex[indexElem] = tex;
		this.vboDataColors[indexElem] = this.color;
		indexElem++;

		tex = new Vector2f(sourcePosStop.x(), sourcePosStart.y());
		point = new Vector3f(limitedSize.x(), limitedSize.y(), 0);
		point = point.rotateNew(new Vector3f(0, 0, 1), this.angle).add(center);
		this.vboDataCoords[indexElem] = point;
		this.vboDataCoordsTex[indexElem] = tex;
		this.vboDataColors[indexElem] = this.color;
		indexElem++;

		this.vboDataCoords[indexElem] = point;
		this.vboDataCoordsTex[indexElem] = tex;
		this.vboDataColors[indexElem] = this.color;
		indexElem++;

		tex = new Vector2f(sourcePosStart.x(), sourcePosStart.y());
		point = new Vector3f(-limitedSize.x(), limitedSize.y(), 0);
		point = point.rotateNew(new Vector3f(0, 0, 1), this.angle).add(center);
		this.vboDataCoords[indexElem] = point;
		this.vboDataCoordsTex[indexElem] = tex;
		this.vboDataColors[indexElem] = this.color;
		indexElem++;

		tex = new Vector2f(sourcePosStart.x(), sourcePosStop.y());
		point = new Vector3f(-limitedSize.x(), -limitedSize.y(), 0);
		point = point.rotateNew(new Vector3f(0, 0, 1), this.angle).add(center);
		this.vboDataCoords[indexElem] = point;
		this.vboDataCoordsTex[indexElem] = tex;
		this.vboDataColors[indexElem] = this.color;

	}

	/**
	 * Add a convex polygon of the image to display, replacing what was printed before (one print per flush, as
	 * {@link #printPart}): the points are on the screen, the sources are the points of the image in [0..1]. It draws a
	 * turned picture clipped by the caller, which {@link #printPart} with its single quad cannot.
	 * @param points the corners on the screen (at least 3, convex, any winding)
	 * @param sources the matching points in the image, in [0..1] of its width and height (y downward)
	 */
	public void printPolygon(final Vector2f[] points, final Vector2f[] sources) {
		final Color[] colors = new Color[points.length];
		for (int iii = 0; iii < colors.length; iii++) {
			colors[iii] = this.color;
		}
		printPolygons(Collections.singletonList(points), Collections.singletonList(sources), Collections.singletonList(colors));
	}

	/**
	 * Add several convex polygons of the image to display, replacing what was printed before, each corner with its own
	 * colour: a corner of alpha 0 beside a corner of alpha 1 is an edge that fades out, which the quad of the image
	 * cannot give (the antialiased edge of a turned picture).
	 * @param pointsList the corners on the screen of each polygon (at least 3, convex, any winding)
	 * @param sourcesList the matching points in the image of each polygon, in [0..1] of its width and height (y downward)
	 * @param colorsList the colour of each corner of each polygon
	 */
	public void printPolygons(final List<Vector2f[]> pointsList, final List<Vector2f[]> sourcesList, final List<Color[]> colorsList) {
		if (this.resource == null && this.resourceImage == null || pointsList.size() != sourcesList.size() || pointsList.size() != colorsList.size()) {
			return;
		}
		final Vector2f openGLSize;
		final Vector2i usefulSize;
		if (this.resource != null) {
			openGLSize = new Vector2f(this.resource.getOpenGlSize().x(), this.resource.getOpenGlSize().y());
			usefulSize = this.resource.getUsableSize();
		} else {
			openGLSize = new Vector2f(this.resourceImage.getOpenGlSize().x(), this.resourceImage.getOpenGlSize().y());
			usefulSize = this.resourceImage.getUsableSize();
		}
		final Vector2f ratio = new Vector2f(usefulSize.x() / openGLSize.x(), usefulSize.y() / openGLSize.y());
		int count = 0;
		for (int polygon = 0; polygon < pointsList.size(); polygon++) {
			final Vector2f[] points = pointsList.get(polygon);
			if (points.length < 3 || points.length != sourcesList.get(polygon).length || points.length != colorsList.get(polygon).length) {
				return;
			}
			count += (points.length - 2) * 3;
		}
		this.vboDataColors = new Color[count];
		this.vboDataCoords = new Vector3f[count];
		this.vboDataCoordsTex = new Vector2f[count];
		int index = 0;
		for (int polygon = 0; polygon < pointsList.size(); polygon++) {
			final Vector2f[] points = pointsList.get(polygon);
			final Vector2f[] sources = sourcesList.get(polygon);
			final Color[] colors = colorsList.get(polygon);
			double area = 0.0;
			for (int iii = 0; iii < points.length; iii++) {
				final Vector2f a = points[iii];
				final Vector2f b = points[(iii + 1) % points.length];
				area += a.x() * b.y() - b.x() * a.y();
			}
			final boolean reverse = area < 0.0;
			for (int iii = 1; iii < points.length - 1; iii++) {
				final int[] corner = reverse ? new int[] { 0, iii + 1, iii } : new int[] { 0, iii, iii + 1 };
				for (final int pick : corner) {
					this.vboDataCoords[index] = new Vector3f(points[pick].x(), points[pick].y(), 0);
					this.vboDataCoordsTex[index] = sources[pick].multiply(ratio);
					this.vboDataColors[index] = colors[pick];
					index++;
				}
			}
		}
	}

	/**
	 * set a unique rotation of this element (not set in the rotate Generic system)
	 * @param angleRad Angle to set in radiant.
	 */
	public void setAngle(final float angleRad) {
		this.angle = angleRad;
	}

	/**
	 * set the Color of the current foreground font
	 * @param color Color to set on foreground (for next print)
	 */
	public void setColor(final Color color) {
		this.color = color;
	}

	public void setPos(final Vector2f pos) {
		setPos(new Vector3f(pos.x(), pos.y(), 0));
	}

	/**
	 * set position for the next text writen
	 * @param pos Position of the text (in 3D)
	 */
	public void setPos(final Vector3f pos) {
		this.position = pos;
	}

	public void setRelPos(final Vector2f pos) {
		setRelPos(new Vector3f(pos.x(), pos.y(), 0));
	}

	/**
	 * set relative position for the next text writen
	 * @param pos ofset apply of the text (in 3D)
	 */
	public void setRelPos(final Vector3f pos) {
		this.position = this.position.add(pos);
	}

	public void setSource(final BufferedImage image) {
		clear();
		this.filename = null;
		this.requestSize = new Vector2i(image.getWidth(), image.getHeight());
		if (this.resourceImage == null) {
			this.resourceImage = own(new ResourceTexture2());
		}
		this.resourceImage.set(image);
	}

	/**
	 * change the image Source  == > can not be done to display 2 images at the same time ...
	 * @param uri New file of the Image
	 */
	public void setSource(final Uri uri) {
		setSource(uri, 32);
	}

	public void setSource(final Uri uri, final int size) {
		setSource(uri, new Vector2i(size, size));
	}

	public void setSource(final Uri uri, final Vector2i size) {
		clear();
		if (this.filename == uri && this.requestSize.x() == size.x() && this.requestSize.y() == size.y()) {
			// Nothing to do ...
			return;
		}
		final ResourceTextureFile resource = this.resource;
		final ResourceTexture2 resourceTex = this.resourceImage;
		this.filename = uri;
		this.requestSize = size;
		this.resource = null;
		this.resourceImage = null;

		final Vector2i tmpSize = new Vector2i(size.x(), size.y());
		// note that no image can be loaded...
		if (!uri.isEmpty()) {
			// link to new one
			this.resource = own(ResourceTextureFile.create(this.filename, tmpSize));
			if (this.resource == null) {
				LOGGER.error("Can not get Image resource");
			}
		}
		if (this.resource == null && this.resourceImage == null) {
			if (resource != null) {
				LOGGER.warn("Retrive previous resource");
				this.resource = resource;
			}
			if (resourceTex != null) {
				LOGGER.warn("Retrive previous resource (image)");
				this.resourceImage = resourceTex;
			}
			return;
		}
		// The new texture replaces the previous ones.
		releaseOwned(resource);
		releaseOwned(resourceTex);
	}

}
