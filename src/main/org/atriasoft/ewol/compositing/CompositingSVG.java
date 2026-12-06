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

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.backend3d.OpenGL.RenderMode;
import org.atriasoft.gale.resource.ResourceProgram;
import org.atriasoft.gale.resource.ResourceTexture2;
import org.atriasoft.gale.resource.ResourceVirtualArrayObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
	protected int oGLMatrixProjection = -1; //!< openGL id on the element (Projection matrix)
	protected int oGLMatrixTransformation = -1; //!< openGL id on the element (transformation matrix)
	protected int oGLMatrixView = -1; //!< openGL id on the element (view matrix)
	private ResourceProgram oGLprogram = null; //!< pointer on the opengl display program
	private Vector3f position = Vector3f.ZERO; //!< The current position to draw
	private Vector2i requestSize = new Vector2i(2, 2);
	
	private ResourceTexture2 resource = null; //!< texture resources
	private ResourceVirtualArrayObject vbo = null;
	
	private Color[] vboDataColors = null;
	private Vector3f[] vboDataCoords = null;
	private Vector2f[] vboDataCoordsTex = null;
	
	public CompositingSVG() {
		this("""
				<svg width="10" height="10"></svg>
				""", CompositingSVG.SIZE_AUTO);
	}
	
	public CompositingSVG(final String data, final int size) {
		this.svgData = data;
		// Create the VBO:
		this.vbo = own(ResourceVirtualArrayObject.createDynamic());
		if (this.vbo == null) {
			LOGGER.error("can not instanciate VBO ...");
			return;
		}
		// TO facilitate some debugs we add a name of the VBO:
		this.vbo.setName("[VBO] of " + this.getClass().getCanonicalName());
		setSource(this.svgData, size);
		loadProgram();
	}
	
	/**
	 * clear alll tre registered element in the current element
	 */
	@Override
	public void clear() {
		// call upper class
		super.clear();
		// reset Buffer :
		this.vbo.clear();
		// reset temporal variables :
		this.position = Vector3f.ZERO;
		this.color = Color.WHITE;
		this.angle = 0;
	}
	
	/**
	 * draw All the registered text in the current element on openGL
	 * @param disableDepthTest disable the Depth test for display
	 */
	@Override
	public void draw(final boolean disableDepthTest) {
		if (isReleased()) {
			return;
		}
		/*
		if (this.VBO.bufferSize(this.vboIdCoord) <= 0) {
			//LOGGER.warn("Nothink to draw...");
			return;
		}
		*/
		if (this.resource == null) {
			return;
		}
		if (this.oGLprogram == null) {
			LOGGER.error("No shader ...");
			return;
		}
		//LOGGER.warn("Display image : " + this.VBO.bufferSize(this.vboIdCoord));
		if (disableDepthTest) {
			OpenGL.disable(OpenGL.Flag.flag_depthTest);
		} else {
			OpenGL.enable(OpenGL.Flag.flag_depthTest);
		}
		// set Matrix : translation/positionMatrix
		final Matrix4f projMatrix = OpenGL.getMatrix();
		final Matrix4f camMatrix = OpenGL.getCameraMatrix();
		this.oGLprogram.use();
		applyOpacity(this.oGLprogram);
		OpenGL.enable(OpenGL.Flag.flag_blend);
		this.vbo.bindForRendering();
		this.oGLprogram.uniformMatrix(this.oGLMatrixProjection, projMatrix);
		this.oGLprogram.uniformMatrix(this.oGLMatrixTransformation, this.matrixApply);
		this.oGLprogram.uniformMatrix(this.oGLMatrixView, camMatrix);
		// TextureID
		this.resource.bindForRendering(0);
		if (this.vbo.getVertexCount() > 0) {
			this.vbo.renderArrays(RenderMode.TRIANGLE);
		}
		this.vbo.unBindForRendering();
		this.oGLprogram.unUse();
		OpenGL.disable(OpenGL.Flag.flag_blend);
	}
	
	@Override
	public void flush() {
		if (this.vboDataCoords == null) {
			return;
		}
		this.vbo.setPosition(this.vboDataCoords);
		this.vbo.setTextureCoordinate(this.vboDataCoordsTex);
		this.vbo.setColors(this.vboDataColors);
		this.vbo.setVertexCount(this.vboDataCoords.length);
		this.vbo.flush();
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
	
	/**
	 * load the openGL program and get all the ID needed
	 */
	private void loadProgram() {
		// get the shader resource:
		this.oGLprogram = own(ResourceProgram.create(new Uri("DATA", "textured3D.vert", "ewol"),
				new Uri("DATA", "textured3D.frag", "ewol")));
		if (this.oGLprogram != null) {
			this.oGLMatrixTransformation = this.oGLprogram.getUniform("in_matrixTransformation");
			this.oGLMatrixProjection = this.oGLprogram.getUniform("in_matrixProjection");
			this.oGLMatrixView = this.oGLprogram.getUniform("in_matrixView");
		}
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
		final BufferedImage tmp = render(data, size);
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
	 * Draw an SVG into an image (batik, through javax.imageio).
	 * @param data the SVG text
	 * @param size the size of the image, the SVG's own size when 0
	 * @return the image, null when the SVG cannot be read
	 */
	public static BufferedImage render(final String data, final Vector2i size) {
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
