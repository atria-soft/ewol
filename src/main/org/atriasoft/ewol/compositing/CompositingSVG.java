/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.render.UiImages;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.resource.ResourceTexture2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An SVG rasterised into a texture and drawn as a quad, or a part of it, tinted by a colour. Drawn through gale's render API by
 * {@link UiImages} (the native program {@code textured3DNative}, lot R4.2d of gale/doc/RENDER_R4_EWOL.md), from the vertices kept by the
 * compositing ({@link UiVertices}).
 */
public class CompositingSVG extends Compositing {
	private static final Logger LOGGER = LoggerFactory.getLogger(CompositingSVG.class);
	public static final int NB_VBO = 3;
	public static final int SIZE_AUTO = 0;
	public static final int VBO_ID_COLOR = 2;
	// VBO table property:
	public static final int VBO_ID_COORD = 0;
	public static final int VBO_ID_COORD_TEX = 1;
	private float angle = 0; //!< Angle to set at the axes
	private Color color = new Color(1, 1, 1); //!< The text foreground color
	private String svgData;
	private Vector3f position = Vector3f.ZERO; //!< The current position to draw
	private Vector2i requestSize = new Vector2i(2, 2);
	
	private ResourceTexture2 resource = null; //!< texture resources
	private final UiVertices vertices = own(UiVertices.create("[VBO] of " + getClass().getCanonicalName()));
	
	private Color[] vboDataColors = null;
	private Vector3f[] vboDataCoords = null;
	private Vector2f[] vboDataCoordsTex = null;
	
	/**
	 * Without a picture: nothing is drawn, and no texture is made, until {@link #setSource} gives one.
	 */
	public CompositingSVG() {
	}
	
	public CompositingSVG(final String data, final int size) {
		this.svgData = data;
		setSource(this.svgData, size);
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
		if (isReleased() || this.resource == null || this.vertices.count() <= 0) {
			return;
		}
		UiImages.instance().draw(this.vertices, this.resource.getTexture(), this.resource.samplerDesc(), this.matrixApply, OverlayMotion.opacity());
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
		if (this.resource == null) {
			return Vector2i.ZERO;
		}
		return this.resource.getUsableSize();
	}
	
	/**
	 * Sometimes the user declare an image but not allocate the resources all the time, this is to know it ..
	 * @return the validity of the resources.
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
		if (this.resource == null) {
			return;
		}
		final Vector2f openGLSize = new Vector2f(this.resource.getOpenGlSize().x(), this.resource.getOpenGlSize().y());
		final Vector2i usefulSize = this.resource.getUsableSize();
		final Vector2f ratio = new Vector2f(usefulSize.x() / openGLSize.x(), usefulSize.y() / openGLSize.y());
		final Vector2f sourcePosStart = sourcePosStartIn.multiply(ratio);
		final Vector2f sourcePosStop = sourcePosStopIn.multiply(ratio);
		LOGGER.trace("openGLSize={} usableSize={} start={} stop={}", openGLSize, usefulSize, sourcePosStart, sourcePosStop);
		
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
	
	public void setPos(final Vector2i pos) {
		setPos(new Vector3f(pos.x(), pos.y(), 0));
	}
	
	/**
	 * set position for the next text written
	 * @param pos Position of the text (in 3D)
	 */
	public void setPos(final Vector3f pos) {
		this.position = pos;
	}
	
	public void setRelPos(final Vector2f pos) {
		setRelPos(new Vector3f(pos.x(), pos.y(), 0));
	}
	
	/**
	 * set relative position for the next text written
	 * @param pos offset apply of the text (in 3D)
	 */
	public void setRelPos(final Vector3f pos) {
		this.position = this.position.add(pos);
	}
	
	public void setSource(final BufferedImage image) {
		clear();
		this.svgData = null;
		this.requestSize = new Vector2i(image.getWidth(), image.getHeight());
		if (this.resource == null) {
			this.resource = own(new ResourceTexture2());
		}
		this.resource.set(image);
	}
	
	public void setSource(final String data) {
		setSource(data, 32);
	}
	
	public void setSource(final String data, final int size) {
		setSource(data, new Vector2i(size, size));
	}
	
	//	public void setSource(final Uri data, final Vector2i size) {
	//		data
	//		setSource
	//	}
	
	public void setSource(final String data, final Vector2i size) {
		if (data == null) {
			LOGGER.error("try to set NULL data in svg");
			return;
		}
		if (this.svgData != null && this.svgData.equals(data) && this.requestSize.x() == size.x()
				&& this.requestSize.y() == size.y()) {
			// Nothing to do ...
			return;
		}
		clear();
		LOGGER.trace("render size = {}", size);
		// the picture is shared with whoever draws the same SVG: this texture only reads it
		final BufferedImage tmp = SvgRenders.get(data, size);
		if (tmp == null) {
			return;
		}
		if (this.resource == null) {
			this.resource = own(new ResourceTexture2());
		}
		this.resource.set(tmp);
		this.svgData = data;
		this.requestSize = size;
	}

	/**
	 * Draw an SVG into an image (batik, through javax.imageio), or copy the one made before of the same text at the same size.
	 * It may be called from any thread: what a worker drew this way costs nothing to the widget that shows it next.
	 * @param data the SVG text
	 * @param size the size of the image, the SVG's own size when 0
	 * @return the image, the caller's own; null when the SVG cannot be read
	 */
	public static BufferedImage render(final String data, final Vector2i size) {
		final BufferedImage shared = SvgRenders.get(data, size);
		if (shared == null) {
			return null;
		}
		return new BufferedImage(shared.getColorModel(), shared.copyData(null), shared.isAlphaPremultiplied(), null);
	}

	/**
	 * Draw an SVG into an image, whatever was drawn before ({@link SvgRenders}).
	 * @param data the SVG text
	 * @param size the size of the image, the SVG's own size when 0
	 * @return the image, null when the SVG cannot be read
	 */
	static BufferedImage rasterize(final String data, final Vector2i size) {
		final BufferedImage tmp;
		// Inject SVG namespace if missing — Batik's SAXSVGDocumentFactory
		// requires xmlns="http://www.w3.org/2000/svg" on the root <svg> element.
		final String fixedData = ensureSvgNamespace(data);
		final byte[] svgBytes = fixedData.getBytes(StandardCharsets.UTF_8);
		try (final ByteArrayInputStream bais = new ByteArrayInputStream(svgBytes)) {
			final Iterator<ImageReader> readers = ImageIO.getImageReadersBySuffix("svg");
			if (!readers.hasNext()) {
				LOGGER.error("No ImageReader found for SVG format. Is imageio-batik on classpath?");
				return null;
			}
			final ImageReader reader = readers.next();
			try (final ImageInputStream iis = ImageIO.createImageInputStream(bais)) {
				reader.setInput(iis);
				final ImageReadParam param = reader.getDefaultReadParam();
				if (size.x() > 0 && size.y() > 0) {
					param.setSourceRenderSize(new Dimension(size.x(), size.y()));
				}
				tmp = reader.read(0, param);
			} finally {
				reader.dispose();
			}
		} catch (final IOException ex) {
			LOGGER.error("Can not load the Raw SVG", ex);
			return null;
		}
		if (tmp == null) {
			LOGGER.error("Can not load the Raw SVG ... ");
		}
		return tmp;
	}

	/**
	 * Ensure the SVG data contains the required xmlns declaration on the root &lt;svg&gt; element.
	 * Batik's SAXSVGDocumentFactory rejects SVG without {@code xmlns="http://www.w3.org/2000/svg"}.
	 */
	private static String ensureSvgNamespace(final String svgData) {
		if (svgData.contains("xmlns=\"http://www.w3.org/2000/svg\"")
				|| svgData.contains("xmlns='http://www.w3.org/2000/svg'")) {
			return svgData;
		}
		final int svgTagStart = svgData.indexOf("<svg");
		if (svgTagStart < 0) {
			return svgData;
		}
		final int insertPos = svgTagStart + 4; // right after "<svg"
		return svgData.substring(0, insertPos)
				+ " xmlns=\"http://www.w3.org/2000/svg\""
				+ svgData.substring(insertPos);
	}
}
