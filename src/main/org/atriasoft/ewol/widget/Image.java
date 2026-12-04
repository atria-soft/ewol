/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import java.awt.image.BufferedImage;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.resource.ResourceColorFile;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Image extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Image.class);
	protected int colorId = -1;
	protected ResourceColorFile colorProperty = null;
	protected CompositingImage compositing = new CompositingImage();
	protected Vector2f imageRenderSize = Vector2f.ZERO;

	/** The space around the image, in logical pixels. */
	protected float propertyBorder = 0.0f;
	/** The size the image is drawn at, in logical pixels (zero: the least size of the widget). */
	protected Vector2f propertyImageSize = Vector2f.ZERO;
	/** The size in pixels of the screen the source was made at (an SVG is drawn at that resolution). */
	private Vector2i loadedPixelSize = null;
	protected boolean propertyKeepRatio = true;
	protected Vector2f propertyPosStart = Vector2f.ZERO;
	protected Vector2f propertyPosStop = Vector2f.ONE;

	protected boolean propertySmooth = true;
	protected Uri propertySource = null;
	protected boolean propertyUseThemeColor = false;
	/** The user clicked the image. */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(Image.class, "CLICK");
	
	/**
	 *
	 */
	public Image() {}
	
	/** @return the size of the image in pixels of the screen (zero when none is set) */
	private Vector2i imagePixelSize() {
		return px(this.propertyImageSize).clipInteger().toVector2i();
	}

	/** Make the source again when the UI scale changed the size it is drawn at (an SVG stays sharp). */
	private void followPixelSize() {
		final Vector2i pixels = imagePixelSize();
		if (this.propertySource != null && !pixels.equals(this.loadedPixelSize)) {
			this.loadedPixelSize = pixels;
			this.compositing.setSource(this.propertySource, pixels);
		}
	}

	@Override
	public void calculateMinMaxSize() {
		followPixelSize();
		final float border = 2.0f * Math.round(px(this.propertyBorder));
		final Vector2f imageSize = px(this.propertyImageSize).clipInteger();
		if (!imageSize.isZero()) {
			this.minSize = imageSize.add(border, border);
			this.maxSize = this.minSize;
		} else {
			// no size set: the least size the application asks for, else the size of the picture itself; one side
			// asked alone gives the other one at the proportions of the picture. The picture is measured in pixels of
			// the bitmap, which are logical pixels here: the UI scale makes it larger like everything else.
			final Vector2f asked = getAskedMinSize();
			final Vector2i real = this.compositing.getRealSize();
			Vector2f natural = asked;
			if (real != null && real.x() > 0 && real.y() > 0) {
				if (asked.x() <= 0.0f && asked.y() <= 0.0f) {
					natural = new Vector2f(Math.round(px(real.x())), Math.round(px(real.y())));
				} else if (asked.y() <= 0.0f) {
					natural = new Vector2f(asked.x(), Math.round(asked.x() * real.y() / real.x()));
				} else if (asked.x() <= 0.0f) {
					natural = new Vector2f(Math.round(asked.y() * real.x() / real.y()), asked.y());
				}
			}
			this.minSize = natural.add(border, border);
			this.maxSize = Vector2f.MAX_VALUE;
		}
		this.imageRenderSize = this.minSize;
		LOGGER.debug("set widget min={} max={} img size={}", this.minSize, this.maxSize, this.propertyImageSize);
		markToRedraw();
	}
	
	@JsonProperty("image-border")
	@JacksonXmlProperty(isAttribute = true, localName = "image-border")
	public float getBorder() {
		return this.propertyBorder;
	}
	
	@JsonProperty("image-size")
	@JacksonXmlProperty(isAttribute = true, localName = "image-size")
	public Vector2f getImageSize() {
		return this.propertyImageSize;
	}
	
	@JsonProperty("part-start")
	@JacksonXmlProperty(isAttribute = true, localName = "part-start")
	public Vector2f getCropStart() {
		return this.propertyPosStart;
	}
	
	@JsonProperty("part-stop")
	@JacksonXmlProperty(isAttribute = true, localName = "part-stop")
	public Vector2f getCropEnd() {
		return this.propertyPosStop;
	}
	
	@JsonProperty("src")
	@JacksonXmlProperty(isAttribute = true, localName = "src")
	public Uri getSource() {
		return this.propertySource;
	}
	
	@JsonProperty("ratio")
	@JacksonXmlProperty(isAttribute = true, localName = "ratio")
	public boolean isKeepAspectRatio() {
		return this.propertyKeepRatio;
	}
	
	@JsonProperty("smooth")
	@JacksonXmlProperty(isAttribute = true, localName = "smooth")
	public boolean isSmooth() {
		return this.propertySmooth;
	}
	
	@JsonProperty("use-theme-color")
	@JacksonXmlProperty(isAttribute = true, localName = "use-theme-color")
	public boolean isUseThemeColor() {
		return this.propertyUseThemeColor;
	}
	
	@Override
	protected void onDraw() {
		this.compositing.draw();
	}
	
	@Override
	public boolean onEventInput(final EventInput event) {
		//LOGGER.debug("Event on BT ...");
		if (event.inputId() == 1) {
			if (KeyStatus.pressSingle == event.status()) {
				emit(CLICK);
				return true;
			}
		}
		return false;
	}
	
	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		// remove data of the previous composition :
		this.compositing.clear();
		if (this.propertyUseThemeColor && this.colorProperty != null) {
			this.compositing.setColor(this.colorProperty.get(this.colorId));
		}
		// Calculate the new position and size:
		final float borderPixels = Math.round(px(this.propertyBorder));
		Vector2f imageBorder = new Vector2f(borderPixels, borderPixels);
		Vector2f origin = new Vector2f(imageBorder.x(), imageBorder.y());
		imageBorder = imageBorder.multiply(2.0f);
		Vector2f imageRealSize = this.imageRenderSize.less(imageBorder);
		final Vector2f imageRealSizeMax = this.size.less(imageBorder.x(), imageBorder.y());
		
		final Vector2f ratioSizeDisplayRequested = this.propertyPosStop.less(this.propertyPosStart);
		//imageRealSizeMax *= ratioSizeDisplayRequested;
		
		// the image covers the size the layout gave (its natural size, unless it grows or stretches)
		imageRealSize = imageRealSizeMax;
		
		if (this.propertyKeepRatio) {
			final Vector2i tmpSize = this.compositing.getRealSize();
			//float ratio = tmpSize.x() / tmpSize.y();
			final float ratio = (tmpSize.x() * ratioSizeDisplayRequested.x())
					/ (tmpSize.y() * ratioSizeDisplayRequested.y());
			//float ratioCurrent = (imageRealSize.x()*ratioSizeDisplayRequested.x()) / (imageRealSize.y() * ratioSizeDisplayRequested.y());
			final float ratioCurrent = imageRealSize.x() / imageRealSize.y();
			if (ratio == ratioCurrent) {
				// nothing to do ...
			} else if (ratio < ratioCurrent) {
				final float oldX = imageRealSize.x();
				imageRealSize = imageRealSize.withX(imageRealSize.y() * ratio);
				origin = origin.add((oldX - imageRealSize.x()) * 0.5f, 0);
			} else {
				final float oldY = imageRealSize.y();
				imageRealSize = imageRealSize.withY(imageRealSize.x() / ratio);
				origin = origin.add(0, (oldY - imageRealSize.y()) * 0.5f);
			}
		}
		
		// set the somposition properties :
		if (this.propertySmooth) {
			this.compositing.setPos(origin);
		} else {
			this.compositing.setPos(Vector2f.clipInt(origin));
		}
		this.compositing.printPart(imageRealSize, this.propertyPosStart, this.propertyPosStop);
		LOGGER.trace("Paint Image at: {} size={}", origin, imageRealSize);
		LOGGER.trace("Paint Image: {} realsize={} origin={} size={}", this.propertySource,
				this.compositing.getRealSize(), origin, imageRealSize);
		LOGGER.trace("      start={} stop={}", this.propertyPosStart, this.propertyPosStop);
		this.compositing.flush();
	}
	
	/**
	 * set All the configuration of the current image
	 * @param uri URI of the new image
	 * @param border New border size to set
	 */
	public void set(final Uri uri, final float border) {
		LOGGER.trace("Set Image: {} border={}", uri, border);
		setBorder(border);
		setSource(uri);
	}
	
	/**
	 * Set an image with direct elements
	 * @param image Image to set in the display
	 */
	@JsonIgnore
	public void setSource(final BufferedImage image) {
		// TODO : Better interfacing of all element internal ==> this is a temporary prototype
		this.compositing.setSource(image);
		markToRedraw();
		requestUpdateSize();
	}
	
	/**
	 * Set the space around the image, in logical pixels.
	 * @param propertyBorder the space on the four sides
	 */
	public void setBorder(final float propertyBorder) {
		if (this.propertyBorder == propertyBorder) {
			return;
		}
		this.propertyBorder = propertyBorder;
		markToRedraw();
		requestUpdateSize();
	}
	
	/**
	 * Set the size the image is drawn at, in logical pixels.
	 * @param propertyImageSize the size, zero for the least size of the widget
	 */
	public void setImageSize(final Vector2f propertyImageSize) {
		if (this.propertyImageSize.equals(propertyImageSize)) {
			return;
		}
		this.propertyImageSize = propertyImageSize;
		markToRedraw();
		requestUpdateSize();
		LOGGER.trace("Set sources: {} size={}", this.propertySource, propertyImageSize);
		this.loadedPixelSize = imagePixelSize();
		this.compositing.setSource(this.propertySource, this.loadedPixelSize);
	}
	
	public void setKeepAspectRatio(final boolean propertyKeepRatio) {
		if (this.propertyKeepRatio == propertyKeepRatio) {
			return;
		}
		this.propertyKeepRatio = propertyKeepRatio;
		markToRedraw();
		requestUpdateSize();
	}
	
	public void setCropStart(final Vector2f propertyPosStart) {
		if (this.propertyPosStart.equals(propertyPosStart)) {
			return;
		}
		this.propertyPosStart = propertyPosStart;
		markToRedraw();
		requestUpdateSize();
	}
	
	public void setCropEnd(final Vector2f propertyPosStop) {
		if (this.propertyPosStop.equals(propertyPosStop)) {
			return;
		}
		this.propertyPosStop = propertyPosStop;
		markToRedraw();
		requestUpdateSize();
	}
	
	public void setSmooth(final boolean propertySmooth) {
		if (this.propertySmooth == propertySmooth) {
			return;
		}
		this.propertySmooth = propertySmooth;
		markToRedraw();
	}
	
	public void setSource(final Uri propertySource) {
		if (this.propertySource != null && this.propertySource.equals(propertySource)) {
			return;
		}
		this.propertySource = propertySource;
		markToRedraw();
		requestUpdateSize();
		LOGGER.trace("Set sources: {} size={}", propertySource, this.propertyImageSize);
		this.loadedPixelSize = imagePixelSize();
		this.compositing.setSource(propertySource, this.loadedPixelSize);
	}
	
	public void setUseThemeColor(final boolean propertyUseThemeColor) {
		if (this.propertyUseThemeColor == propertyUseThemeColor) {
			return;
		}
		this.propertyUseThemeColor = propertyUseThemeColor;
		markToRedraw();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Image.
	 * @return a new Image
	 */
	public static Image create() {
		return new Image();
	}

	/**
	 * Create a new Image with source.
	 * @param source the image source URI
	 * @return a new Image
	 */
	public static Image create(final Uri source) {
		final Image image = new Image();
		image.setSource(source);
		return image;
	}

	/**
	 * Fluent method to set image source.
	 * @param source the image source URI
	 * @return this image for chaining
	 */
	public Image source(final Uri source) {
		setSource(source);
		return this;
	}

	/**
	 * Fluent method to set the size the image is drawn at, in logical pixels.
	 * @param width the width
	 * @param height the height
	 * @return this image for chaining
	 */
	public Image imageSize(final float width, final float height) {
		setImageSize(new Vector2f(width, height));
		return this;
	}

	/**
	 * Fluent method to set the space around the image, in logical pixels.
	 * @param border the space on the four sides
	 * @return this image for chaining
	 */
	public Image border(final float border) {
		setBorder(border);
		return this;
	}

	/**
	 * Fluent method to set keep ratio.
	 * @param keepRatio true to keep aspect ratio
	 * @return this image for chaining
	 */
	public Image keepAspectRatio(final boolean keepRatio) {
		setKeepAspectRatio(keepRatio);
		return this;
	}

	/**
	 * Fluent method to set smooth display.
	 * @param smooth true for smooth display
	 * @return this image for chaining
	 */
	public Image smooth(final boolean smooth) {
		setSmooth(smooth);
		return this;
	}

	/**
	 * Add a listener of {@link #CLICK}, called for each click. It lives as long as the widget, with nothing
	 * to keep; {@code subscribe(CLICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Image onClick(final Runnable listener) {
		subscribe(CLICK, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Image onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Image onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Image tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Image tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Image shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Image visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Image grow() {
		super.grow();
		return this;
	}

	@Override
	public Image grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Image stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Image stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Image align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Image minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Image minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Image minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Image maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Image maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Image maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Image width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Image height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Image widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Image heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Image clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Image clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Image focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Image tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Image style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Image disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
