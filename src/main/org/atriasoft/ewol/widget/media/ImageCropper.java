package org.atriasoft.ewol.widget.media;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * An image with a crop frame: the user moves and resizes the frame, zooms and pans the image, rotates and flips it,
 * then the application reads the result.
 * <pre>{@code
 * final ImageCropper cropper = ImageCropper.create(ImageIO.read(file)).aspectRatio(16.0 / 9.0)
 *         .onCropChange(rect -> System.out.println("crop " + rect));
 * final BufferedImage result = cropper.crop();
 * }</pre>
 *
 * <p><b>The frame</b> has eight handles (the corners and the middle of the sides): a drag on a handle resizes it, a
 * drag inside moves it, and what is outside is dimmed. It stays inside the image and never gets under
 * {@link #setMinCropSize(int)} (16 pixels of the image by default). The ratio is free, or fixed
 * ({@link #setAspectRatio(double)}: width over height, 0 for free): the handles then keep it. {@link #getCrop()} is
 * the frame in pixels of the image as shown, that is after the rotations and the flips; {@link #crop()} is the
 * picture inside it.</p>
 *
 * <p><b>The view.</b> The wheel (over the image, it is not left to a scroll view around) and the keys {@code +}
 * and {@code -} zoom, {@link #zoomIn()} and {@link #zoomOut()} are for buttons of the application; once zoomed, a drag
 * outside the frame, a drag with the middle or right button, or Alt with the arrows pan. {@link #rotateRight()},
 * {@link #rotateLeft()}, {@link #flipHorizontal()} and {@link #flipVertical()} turn the image under the frame: the
 * frame stays on the same content.</p>
 *
 * <p><b>Keyboard</b> (the cropper is a tab stop): the arrows move the frame, Shift with the arrows resizes it
 * (the bottom right corner), {@code +} and {@code -} zoom, {@code 0} shows the whole image, {@code r} rotates
 * to the right and {@code R} to the left, {@code h} and {@code v} flip.</p>
 *
 * <p>{@link #CROP_CHANGE} ({@link #onCropChange}) is the user's: a drag or a key that changed the frame. The setters
 * and the methods that act on the image ({@link #setCrop}, {@link #rotateRight()}...) emit nothing. A disabled
 * cropper shows the image, dimmed, and takes no input. The colors and the sizes are the theme's: the
 * {@code ImageCropper} style. The images are read and written by {@code javax.imageio}, the application does it.</p>
 */
public final class ImageCropper extends AbstractBox {
	/** The user changed the frame (a drag or a key): the frame in pixels of the image, as {@link #getCrop()}. */
	public static final WidgetEvent<Rectangle> CROP_CHANGE = WidgetEvent.of(ImageCropper.class, "CROP_CHANGE");

	/** The step of the zoom of a button, a key or a notch of the wheel. */
	private static final double ZOOM_STEP = 1.25;
	/** The pixels of the screen a key moves the frame by. */
	private static final float KEY_STEP_PX = 8.0f;

	/** What a drag grabbed: a handle (the signs tell the side: -1 left or top, +1 right or bottom), the frame, the view. */
	private enum Handle {
		NW(-1, -1), N(0, -1), NE(1, -1), E(1, 0), SE(1, 1), S(0, 1), SW(-1, 1), W(-1, 0), MOVE(0, 0), PAN(0, 0);

		private final int sx;
		private final int sy;

		Handle(final int sx, final int sy) {
			this.sx = sx;
			this.sy = sy;
		}
	}

	/** The handles that are drawn and grabbed, the corners first (they win when the frame is small). */
	private static final Handle[] HANDLES = { Handle.NW, Handle.NE, Handle.SE, Handle.SW, Handle.N, Handle.E, Handle.S, Handle.W };

	/** Where the image is on the screen: the view (inside the margins), the scale and the center of the view. */
	private record Geometry(float left, float bottom, float width, float height, float scale, float half) {
		float centerX() {
			return this.left + this.width * 0.5f;
		}

		float centerY() {
			return this.bottom + this.height * 0.5f;
		}
	}

	private final CompositingImage picture = new CompositingImage();
	private final CompositingGC shade = new CompositingGC();
	private final CompositingGC marks = new CompositingGC();
	private final CompositingText message = new CompositingText();
	/** The image as shown (rotated and flipped), null for none. */
	private BufferedImage image = null;
	/** The frame, in pixels of the image (y downward). */
	private double cropX = 0.0;
	private double cropY = 0.0;
	private double cropW = 0.0;
	private double cropH = 0.0;
	/** The ratio (width over height) of the frame, 0 for free. */
	private double aspectRatio = 0.0;
	private int minCropSize = 16;
	/** The zoom (1: the whole image fits) and the point of the image at the center of the view. */
	private double zoom = 1.0;
	private double centerX = 0.0;
	private double centerY = 0.0;
	private boolean imageDirty = false;
	// the drag
	private Handle dragged = null;
	private int dragButton = 0;
	private Vector2f dragStartPointer = Vector2f.ZERO;
	private double[] dragStartCrop = new double[4];
	private double dragStartCenterX = 0.0;
	private double dragStartCenterY = 0.0;
	private double dragOffsetX = 0.0;
	private double dragOffsetY = 0.0;

	/** An empty cropper: it shows a message until an image is set. */
	public ImageCropper() {
		setFocusable(true);
		setTabStop(true);
		setMaxClickCount(1);
	}

	/**
	 * Create an empty cropper.
	 * @return a new cropper
	 */
	public static ImageCropper create() {
		return new ImageCropper();
	}

	/**
	 * Create a cropper that shows an image, the frame on all of it.
	 * @param image the image (null: none)
	 * @return a new cropper
	 */
	public static ImageCropper create(final BufferedImage image) {
		final ImageCropper cropper = new ImageCropper();
		cropper.setImage(image);
		return cropper;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the image as shown (after the rotations and the flips the application asked for), null for none */
	public BufferedImage getImage() {
		return this.image;
	}

	/**
	 * Show another image: the frame covers all of it (as far as the ratio allows), the view shows all of it.
	 * @param image the image (null: none)
	 */
	public void setImage(final BufferedImage image) {
		endDrag();
		this.image = image;
		this.imageDirty = true;
		this.zoom = 1.0;
		if (image == null) {
			this.cropX = 0.0;
			this.cropY = 0.0;
			this.cropW = 0.0;
			this.cropH = 0.0;
			this.centerX = 0.0;
			this.centerY = 0.0;
		} else {
			this.cropX = 0.0;
			this.cropY = 0.0;
			this.cropW = image.getWidth();
			this.cropH = image.getHeight();
			this.centerX = image.getWidth() * 0.5;
			this.centerY = image.getHeight() * 0.5;
			fitRatio();
		}
		requestRedraw();
	}

	/**
	 * The frame, in pixels of the image as shown (after the rotations and the flips), rounded, inside the image.
	 * @return the frame (empty without an image)
	 */
	public Rectangle getCrop() {
		if (this.image == null) {
			return new Rectangle();
		}
		final int imageW = this.image.getWidth();
		final int imageH = this.image.getHeight();
		final int x = (int) Math.max(0, Math.min(imageW - 1, Math.round(this.cropX)));
		final int y = (int) Math.max(0, Math.min(imageH - 1, Math.round(this.cropY)));
		final int right = (int) Math.max(x + 1, Math.min(imageW, Math.round(this.cropX + this.cropW)));
		final int bottom = (int) Math.max(y + 1, Math.min(imageH, Math.round(this.cropY + this.cropH)));
		return new Rectangle(x, y, right - x, bottom - y);
	}

	/**
	 * Place the frame, in pixels of the image as shown: it is brought inside the image, to the minimum size, and to the
	 * ratio (around its center). It emits nothing.
	 * @param x the left edge
	 * @param y the top edge
	 * @param width the width
	 * @param height the height
	 */
	public void setCrop(final int x, final int y, final int width, final int height) {
		if (this.image == null) {
			return;
		}
		this.cropX = x;
		this.cropY = y;
		this.cropW = width;
		this.cropH = height;
		fitRatio();
		requestRedraw();
	}

	/**
	 * Place the frame.
	 * @param crop the frame, see {@link #setCrop(int, int, int, int)}
	 */
	public void setCrop(final Rectangle crop) {
		setCrop(crop.x, crop.y, crop.width, crop.height);
	}

	/** @return the ratio (width over height) of the frame, 0 when it is free */
	public double getAspectRatio() {
		return this.aspectRatio;
	}

	/**
	 * Fix the ratio of the frame, or free it. The frame is cut to it now, around its center, and keeps it when the user
	 * resizes it and when the image turns. It emits nothing.
	 * @param ratio width over height (16.0 / 9.0), 0 or less for a free frame
	 */
	public void setAspectRatio(final double ratio) {
		this.aspectRatio = ratio > 0.0 && Double.isFinite(ratio) ? ratio : 0.0;
		fitRatio();
		requestRedraw();
	}

	/** @return the least width and height of the frame, in pixels of the image */
	public int getMinCropSize() {
		return this.minCropSize;
	}

	/**
	 * Set the least width and height of the frame (the image's own size when it is smaller).
	 * @param pixels pixels of the image, at least 1
	 */
	public void setMinCropSize(final int pixels) {
		this.minCropSize = Math.max(1, pixels);
		fitRatio();
		requestRedraw();
	}

	/** @return the zoom: 1 shows the whole image, 2 shows half of it */
	public double getViewZoom() {
		return this.zoom;
	}

	/**
	 * Zoom the view, around its center (the zoom goes from 1 to the {@code max-zoom} of the theme). It emits nothing.
	 * @param zoom the zoom
	 */
	public void setViewZoom(final double zoom) {
		this.zoom = Math.max(1.0, Math.min(maxZoom(), zoom));
		requestRedraw();
	}

	/** Zoom in by a step, around the center of the view. It emits nothing. */
	public void zoomIn() {
		setViewZoom(this.zoom * ZOOM_STEP);
	}

	/** Zoom out by a step, around the center of the view. It emits nothing. */
	public void zoomOut() {
		setViewZoom(this.zoom / ZOOM_STEP);
	}

	/** Show the whole image again (zoom 1, centered). It emits nothing. */
	public void resetView() {
		this.zoom = 1.0;
		if (this.image != null) {
			this.centerX = this.image.getWidth() * 0.5;
			this.centerY = this.image.getHeight() * 0.5;
		}
		requestRedraw();
	}

	/** Turn the image a quarter to the right; the frame follows its content. It emits nothing. */
	public void rotateRight() {
		if (this.image == null) {
			return;
		}
		final double imageH = this.image.getHeight();
		final AffineTransform transform = new AffineTransform();
		transform.translate(imageH, 0.0);
		transform.rotate(Math.PI * 0.5);
		replaceImage(transformed(this.image, transform, this.image.getHeight(), this.image.getWidth()));
		final double x = this.cropX;
		this.cropX = imageH - this.cropY - this.cropH;
		this.cropY = x;
		final double w = this.cropW;
		this.cropW = this.cropH;
		this.cropH = w;
		final double cx = this.centerX;
		this.centerX = imageH - this.centerY;
		this.centerY = cx;
		fitRatio();
	}

	/** Turn the image a quarter to the left; the frame follows its content. It emits nothing. */
	public void rotateLeft() {
		if (this.image == null) {
			return;
		}
		final double imageW = this.image.getWidth();
		final AffineTransform transform = new AffineTransform();
		transform.translate(0.0, imageW);
		transform.rotate(-Math.PI * 0.5);
		replaceImage(transformed(this.image, transform, this.image.getHeight(), this.image.getWidth()));
		final double x = this.cropX;
		this.cropX = this.cropY;
		this.cropY = imageW - x - this.cropW;
		final double w = this.cropW;
		this.cropW = this.cropH;
		this.cropH = w;
		final double cx = this.centerX;
		this.centerX = this.centerY;
		this.centerY = imageW - cx;
		fitRatio();
	}

	/** Mirror the image, left to right; the frame follows its content. It emits nothing. */
	public void flipHorizontal() {
		if (this.image == null) {
			return;
		}
		final double imageW = this.image.getWidth();
		replaceImage(transformed(this.image, new AffineTransform(-1.0, 0.0, 0.0, 1.0, imageW, 0.0), this.image.getWidth(),
				this.image.getHeight()));
		this.cropX = imageW - this.cropX - this.cropW;
		this.centerX = imageW - this.centerX;
	}

	/** Mirror the image, top to bottom; the frame follows its content. It emits nothing. */
	public void flipVertical() {
		if (this.image == null) {
			return;
		}
		final double imageH = this.image.getHeight();
		replaceImage(transformed(this.image, new AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, imageH), this.image.getWidth(),
				this.image.getHeight()));
		this.cropY = imageH - this.cropY - this.cropH;
		this.centerY = imageH - this.centerY;
	}

	/**
	 * The picture inside the frame, a copy of its own.
	 * @return the cropped image, null without an image
	 */
	public BufferedImage crop() {
		if (this.image == null) {
			return null;
		}
		final Rectangle area = getCrop();
		final BufferedImage out = new BufferedImage(area.width, area.height, typeOf(this.image));
		final Graphics2D graphics = out.createGraphics();
		try {
			graphics.drawImage(this.image.getSubimage(area.x, area.y, area.width, area.height), 0, 0, null);
		} finally {
			graphics.dispose();
		}
		return out;
	}

	private static int typeOf(final BufferedImage source) {
		return source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
	}

	private static BufferedImage transformed(final BufferedImage source, final AffineTransform transform, final int width,
			final int height) {
		final BufferedImage out = new BufferedImage(width, height, typeOf(source));
		final Graphics2D graphics = out.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			graphics.drawImage(source, transform, null);
		} finally {
			graphics.dispose();
		}
		return out;
	}

	private void replaceImage(final BufferedImage next) {
		this.image = next;
		this.imageDirty = true;
		requestRedraw();
	}

	private float maxZoom() {
		return Math.max(1.0f, getStyle().number("max-zoom", getStyleState(), 16.0f));
	}

	// ========================================================================
	// The frame
	// ========================================================================

	/** The least width and the least height of the frame, in pixels of the image, with the ratio. */
	private double[] least() {
		double minW = Math.min(this.minCropSize, this.image.getWidth());
		double minH = Math.min(this.minCropSize, this.image.getHeight());
		if (this.aspectRatio > 0.0) {
			minW = Math.max(minW, minH * this.aspectRatio);
			minH = minW / this.aspectRatio;
		}
		return new double[] { minW, minH };
	}

	/** The frame inside the image, at least the minimum size, cut to the ratio around its center. */
	private void fitRatio() {
		if (this.image == null) {
			return;
		}
		final double imageW = this.image.getWidth();
		final double imageH = this.image.getHeight();
		final double centerFrameX = this.cropX + this.cropW * 0.5;
		final double centerFrameY = this.cropY + this.cropH * 0.5;
		double width = Math.max(1.0, Math.min(imageW, this.cropW));
		double height = Math.max(1.0, Math.min(imageH, this.cropH));
		if (this.aspectRatio > 0.0) {
			if (width / height > this.aspectRatio) {
				width = height * this.aspectRatio;
			} else {
				height = width / this.aspectRatio;
			}
			// the whole frame must fit in the image: the ratio decides the other side
			if (width > imageW) {
				width = imageW;
				height = width / this.aspectRatio;
			}
			if (height > imageH) {
				height = imageH;
				width = height * this.aspectRatio;
			}
		}
		final double[] least = least();
		if (width < least[0] || height < least[1]) {
			width = Math.min(imageW, least[0]);
			height = Math.min(imageH, least[1]);
			if (this.aspectRatio > 0.0) {
				if (width / height > this.aspectRatio) {
					width = height * this.aspectRatio;
				} else {
					height = width / this.aspectRatio;
				}
			}
		}
		this.cropW = width;
		this.cropH = height;
		this.cropX = Math.max(0.0, Math.min(imageW - width, centerFrameX - width * 0.5));
		this.cropY = Math.max(0.0, Math.min(imageH - height, centerFrameY - height * 0.5));
	}

	private double[] snapshot() {
		return new double[] { this.cropX, this.cropY, this.cropW, this.cropH };
	}

	/** Emit {@link #CROP_CHANGE} when the frame is not the one of the snapshot (the user changed it). */
	private void emitIfChanged(final double[] before) {
		if (!Arrays.equals(before, snapshot())) {
			requestRedraw();
			emit(CROP_CHANGE, getCrop());
		}
	}

	/**
	 * Move a side or a corner of a frame to a point; the frame stays in the image, over the minimum, and keeps the ratio.
	 * @param handle the handle
	 * @param base the frame the move starts from (x, y, width, height)
	 * @param targetX the point where the handle goes, in pixels of the image
	 * @param targetY idem
	 */
	private void resize(final Handle handle, final double[] base, final double targetX, final double targetY) {
		final double imageW = this.image.getWidth();
		final double imageH = this.image.getHeight();
		final double left = base[0];
		final double top = base[1];
		final double right = base[0] + base[2];
		final double bottom = base[1] + base[3];
		final double[] least = least();
		final double minW = least[0];
		final double minH = least[1];
		double newLeft = left;
		double newRight = right;
		double newTop = top;
		double newBottom = bottom;
		if (this.aspectRatio <= 0.0) {
			if (handle.sx < 0) {
				newLeft = Math.max(0.0, Math.min(right - minW, targetX));
			} else if (handle.sx > 0) {
				newRight = Math.min(imageW, Math.max(left + minW, targetX));
			}
			if (handle.sy < 0) {
				newTop = Math.max(0.0, Math.min(bottom - minH, targetY));
			} else if (handle.sy > 0) {
				newBottom = Math.min(imageH, Math.max(top + minH, targetY));
			}
		} else {
			final double ratio = this.aspectRatio;
			final double anchorX = handle.sx < 0 ? right : left;
			final double anchorY = handle.sy < 0 ? bottom : top;
			double width;
			if (handle.sx != 0 && handle.sy != 0) {
				final double wanted = Math.max(0.0, (targetX - anchorX) * handle.sx);
				final double wantedH = Math.max(0.0, (targetY - anchorY) * handle.sy);
				final double room = Math.min(handle.sx > 0 ? imageW - anchorX : anchorX,
						(handle.sy > 0 ? imageH - anchorY : anchorY) * ratio);
				width = Math.max(Math.min(minW, room), Math.min(room, Math.max(wanted, wantedH * ratio)));
				final double height = width / ratio;
				newLeft = handle.sx > 0 ? anchorX : anchorX - width;
				newRight = handle.sx > 0 ? anchorX + width : anchorX;
				newTop = handle.sy > 0 ? anchorY : anchorY - height;
				newBottom = handle.sy > 0 ? anchorY + height : anchorY;
			} else if (handle.sx != 0) {
				final double wanted = Math.max(0.0, (targetX - anchorX) * handle.sx);
				final double room = Math.min(handle.sx > 0 ? imageW - anchorX : anchorX, imageH * ratio);
				width = Math.max(Math.min(minW, room), Math.min(room, wanted));
				final double height = width / ratio;
				final double middle = (top + bottom) * 0.5;
				newTop = Math.max(0.0, Math.min(imageH - height, middle - height * 0.5));
				newBottom = newTop + height;
				newLeft = handle.sx > 0 ? anchorX : anchorX - width;
				newRight = handle.sx > 0 ? anchorX + width : anchorX;
			} else {
				final double wanted = Math.max(0.0, (targetY - anchorY) * handle.sy);
				final double room = Math.min(handle.sy > 0 ? imageH - anchorY : anchorY, imageW / ratio);
				final double height = Math.max(Math.min(minH, room), Math.min(room, wanted));
				width = height * ratio;
				final double middle = (left + right) * 0.5;
				newLeft = Math.max(0.0, Math.min(imageW - width, middle - width * 0.5));
				newRight = newLeft + width;
				newTop = handle.sy > 0 ? anchorY : anchorY - height;
				newBottom = handle.sy > 0 ? anchorY + height : anchorY;
			}
		}
		this.cropX = newLeft;
		this.cropY = newTop;
		this.cropW = newRight - newLeft;
		this.cropH = newBottom - newTop;
	}

	/** Position of a handle of a frame, in pixels of the image. */
	private static double handleX(final Handle handle, final double[] frame) {
		return frame[0] + frame[2] * (handle.sx + 1) * 0.5;
	}

	private static double handleY(final Handle handle, final double[] frame) {
		return frame[1] + frame[3] * (handle.sy + 1) * 0.5;
	}

	// ========================================================================
	// Geometry of the view
	// ========================================================================

	/** Where the image is now; the center of the view is brought back inside the image on the way. */
	private Geometry geometry() {
		final Insets margin = getMarginPx();
		final Insets inside = getBorderInsideAggregation();
		final float left = margin.getOrigin().x() + inside.getOrigin().x();
		final float bottom = margin.getOrigin().y() + inside.getOrigin().y();
		final float right = Math.max(left, this.size.x() - margin.getEnd().x() - inside.getEnd().x());
		final float top = Math.max(bottom, this.size.y() - margin.getEnd().y() - inside.getEnd().y());
		final Style style = getStyle();
		final float half = px(style.number("handle-size", getStyleState(), 10.0f)) * 0.5f;
		final float width = right - left;
		final float height = top - bottom;
		if (this.image == null) {
			return new Geometry(left, bottom, width, height, 1.0f, half);
		}
		final float fit = Math.max(1e-4f,
				Math.min((width - 2.0f * half) / this.image.getWidth(), (height - 2.0f * half) / this.image.getHeight()));
		this.zoom = Math.max(1.0, Math.min(maxZoom(), this.zoom));
		final float scale = (float) (fit * this.zoom);
		this.centerX = clampCenter(this.centerX, this.image.getWidth(), width, scale, half);
		this.centerY = clampCenter(this.centerY, this.image.getHeight(), height, scale, half);
		return new Geometry(left, bottom, width, height, scale, half);
	}

	/** The center of the view along an axis: the middle of the image when it is all visible, else inside it. */
	private static double clampCenter(final double center, final double imageSize, final float viewSize, final float scale,
			final float pad) {
		final double visible = viewSize / scale;
		if (imageSize * scale <= viewSize - 2.0 * pad) {
			return imageSize * 0.5;
		}
		final double margin = Math.min(pad / scale, visible * 0.5);
		final double low = visible * 0.5 - margin;
		final double high = imageSize - visible * 0.5 + margin;
		return high < low ? imageSize * 0.5 : Math.max(low, Math.min(high, center));
	}

	private float toScreenX(final Geometry geometry, final double imageX) {
		return (float) (geometry.centerX() + (imageX - this.centerX) * geometry.scale());
	}

	private float toScreenY(final Geometry geometry, final double imageY) {
		return (float) (geometry.centerY() - (imageY - this.centerY) * geometry.scale());
	}

	private double toImageX(final Geometry geometry, final float screenX) {
		return this.centerX + (screenX - geometry.centerX()) / geometry.scale();
	}

	private double toImageY(final Geometry geometry, final float screenY) {
		return this.centerY - (screenY - geometry.centerY()) / geometry.scale();
	}

	/** Whether a handle is drawn and grabbed: its place is in the view, and a side handle has room beside the corners. */
	private boolean isHandleVisible(final Geometry geometry, final Handle handle) {
		final double[] frame = snapshot();
		final float x = toScreenX(geometry, handleX(handle, frame));
		final float y = toScreenY(geometry, handleY(handle, frame));
		if (x < geometry.left() || x > geometry.left() + geometry.width() || y < geometry.bottom()
				|| y > geometry.bottom() + geometry.height()) {
			return false;
		}
		final float room = geometry.half() * 6.0f;
		if (handle.sx == 0) {
			return this.cropW * geometry.scale() >= room;
		}
		if (handle.sy == 0) {
			return this.cropH * geometry.scale() >= room;
		}
		return true;
	}

	/** What is under a point: a handle, the frame, else the image or nothing. */
	private Handle handleAt(final Geometry geometry, final float x, final float y) {
		if (this.image == null) {
			return null;
		}
		final Style style = getStyle();
		final float hit = Math.max(px(style.number("handle-hit", getStyleState(), 18.0f)), geometry.half() * 2.0f) * 0.5f;
		final double[] frame = snapshot();
		Handle best = null;
		float bestDistance = Float.MAX_VALUE;
		for (final Handle handle : HANDLES) {
			if (!isHandleVisible(geometry, handle)) {
				continue;
			}
			final float dx = x - toScreenX(geometry, handleX(handle, frame));
			final float dy = y - toScreenY(geometry, handleY(handle, frame));
			if (Math.abs(dx) <= hit && Math.abs(dy) <= hit) {
				final float distance = dx * dx + dy * dy;
				if (distance < bestDistance) {
					bestDistance = distance;
					best = handle;
				}
			}
		}
		if (best != null) {
			return best;
		}
		final double imageX = toImageX(geometry, x);
		final double imageY = toImageY(geometry, y);
		if (imageX >= this.cropX && imageX <= this.cropX + this.cropW && imageY >= this.cropY
				&& imageY <= this.cropY + this.cropH) {
			return Handle.MOVE;
		}
		return null;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void measure() {
		final Style style = getStyle();
		final int state = getStyleState();
		measure(new Vector2f(px(style.number("min-width", state, 240.0f)), px(style.number("min-height", state, 180.0f))));
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.picture.draw(true);
		this.shade.draw(true);
		this.marks.draw(true);
		this.message.draw(true);
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		regenerateDisplay();
	}

	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		final Style style = getStyle();
		final int state = getStyleState();
		this.picture.clear();
		this.shade.clear();
		this.marks.clear();
		this.message.clear();
		final Geometry geometry = geometry();
		if (this.image == null) {
			this.message.setFontSize(Math.max(0, Math.round(style.number("font-size", state, 14.0f))));
			final String text = ETranslate.tr("ewol.imagecropper.empty");
			final Vector2f measured = this.message.calculateSize(text);
			this.message.setColor(style.color("text-color", state, Color.GRAY));
			this.message.setPos(new Vector2f(geometry.centerX() - measured.x() * 0.5f, geometry.centerY() - measured.y() * 0.5f));
			this.message.print(text);
		} else {
			buildPicture(geometry);
			buildFrame(geometry, style, state);
		}
		this.picture.flush();
		this.shade.flush();
		this.marks.flush();
		this.message.flush();
	}

	private void buildPicture(final Geometry geometry) {
		if (this.imageDirty) {
			this.picture.setSource(this.image);
			this.imageDirty = false;
		}
		final double imageW = this.image.getWidth();
		final double imageH = this.image.getHeight();
		final double halfW = geometry.width() * 0.5 / geometry.scale();
		final double halfH = geometry.height() * 0.5 / geometry.scale();
		final double x0 = Math.max(0.0, this.centerX - halfW);
		final double x1 = Math.min(imageW, this.centerX + halfW);
		final double y0 = Math.max(0.0, this.centerY - halfH);
		final double y1 = Math.min(imageH, this.centerY + halfH);
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		// the tint of the picture: white shows it as it is, a disabled cropper dims it
		this.picture.setColor(getStyle().color("image-tint", getStyleState(), Color.WHITE));
		this.picture.setPos(new Vector2f(toScreenX(geometry, x0), toScreenY(geometry, y1)));
		this.picture.printPart(new Vector2f((float) ((x1 - x0) * geometry.scale()), (float) ((y1 - y0) * geometry.scale())),
				new Vector2f((float) (x0 / imageW), (float) (y0 / imageH)),
				new Vector2f((float) (x1 / imageW), (float) (y1 / imageH)));
	}

	private void fillRect(final CompositingGC target, final Color color, final float xa, final float ya, final float xb,
			final float yb) {
		if (xb <= xa || yb <= ya || color.a() <= 0.0f) {
			return;
		}
		target.setColor(color);
		target.setPos(xa, ya);
		target.rectangle(new Vector2f(xb, yb));
	}

	private void buildFrame(final Geometry geometry, final Style style, final int state) {
		final float viewLeft = geometry.left();
		final float viewRight = geometry.left() + geometry.width();
		final float viewBottom = geometry.bottom();
		final float viewTop = geometry.bottom() + geometry.height();
		// the visible part of the image, and the frame in it
		final float imageLeft = Math.max(viewLeft, toScreenX(geometry, 0.0));
		final float imageRight = Math.min(viewRight, toScreenX(geometry, this.image.getWidth()));
		final float imageTop = Math.min(viewTop, toScreenY(geometry, 0.0));
		final float imageBottom = Math.max(viewBottom, toScreenY(geometry, this.image.getHeight()));
		final float frameLeft = toScreenX(geometry, this.cropX);
		final float frameRight = toScreenX(geometry, this.cropX + this.cropW);
		final float frameTop = toScreenY(geometry, this.cropY);
		final float frameBottom = toScreenY(geometry, this.cropY + this.cropH);
		final float cutLeft = Math.max(imageLeft, Math.min(imageRight, frameLeft));
		final float cutRight = Math.max(imageLeft, Math.min(imageRight, frameRight));
		final float cutTop = Math.max(imageBottom, Math.min(imageTop, frameTop));
		final float cutBottom = Math.max(imageBottom, Math.min(imageTop, frameBottom));
		final Color shadeColor = style.color("shade-color", state, new Color(0.0f, 0.0f, 0.0f, 0.55f));
		// outside the frame: the band above, the band below, then the two sides between them
		fillRect(this.shade, shadeColor, imageLeft, cutTop, imageRight, imageTop);
		fillRect(this.shade, shadeColor, imageLeft, imageBottom, imageRight, cutBottom);
		fillRect(this.shade, shadeColor, imageLeft, cutBottom, cutLeft, cutTop);
		fillRect(this.shade, shadeColor, cutRight, cutBottom, imageRight, cutTop);
		final float one = Math.max(1.0f, px(1.0f));
		final float line = Math.max(one, px(style.number("frame-width", state, 2.0f)));
		final Color frameColor = style.color("frame-color", state, Color.WHITE);
		// the frame: four bars along its edges, those that are in the view
		final float barLeft = Math.max(viewLeft, frameLeft);
		final float barRight = Math.min(viewRight, frameRight);
		final float barBottom = Math.max(viewBottom, frameBottom);
		final float barTop = Math.min(viewTop, frameTop);
		if (frameTop >= viewBottom && frameTop <= viewTop) {
			fillRect(this.marks, frameColor, barLeft, frameTop - line * 0.5f, barRight, frameTop + line * 0.5f);
		}
		if (frameBottom >= viewBottom && frameBottom <= viewTop) {
			fillRect(this.marks, frameColor, barLeft, frameBottom - line * 0.5f, barRight, frameBottom + line * 0.5f);
		}
		if (frameLeft >= viewLeft && frameLeft <= viewRight) {
			fillRect(this.marks, frameColor, frameLeft - line * 0.5f, barBottom, frameLeft + line * 0.5f, barTop);
		}
		if (frameRight >= viewLeft && frameRight <= viewRight) {
			fillRect(this.marks, frameColor, frameRight - line * 0.5f, barBottom, frameRight + line * 0.5f, barTop);
		}
		// the thirds, while the frame is dragged
		if (this.dragged != null && this.dragged != Handle.PAN) {
			final Color grid = style.color("grid-color", state, new Color(1.0f, 1.0f, 1.0f, 0.5f));
			for (int iii = 1; iii <= 2; iii++) {
				final float x = frameLeft + (frameRight - frameLeft) * iii / 3.0f;
				final float y = frameBottom + (frameTop - frameBottom) * iii / 3.0f;
				if (x >= viewLeft && x <= viewRight) {
					fillRect(this.marks, grid, x - one * 0.5f, barBottom, x + one * 0.5f, barTop);
				}
				if (y >= viewBottom && y <= viewTop) {
					fillRect(this.marks, grid, barLeft, y - one * 0.5f, barRight, y + one * 0.5f);
				}
			}
		}
		// the handles: a square with a dark edge, so that it shows on any picture
		final Color handleColor = style.color("handle-color", state, Color.WHITE);
		final Color handleEdge = style.color("handle-border-color", state, new Color(0.0f, 0.0f, 0.0f, 0.65f));
		final double[] frame = snapshot();
		for (final Handle handle : HANDLES) {
			if (!isHandleVisible(geometry, handle)) {
				continue;
			}
			final float x = toScreenX(geometry, handleX(handle, frame));
			final float y = toScreenY(geometry, handleY(handle, frame));
			final float half = geometry.half();
			fillRect(this.marks, handleEdge, x - half - one, y - half - one, x + half + one, y + half + one);
			fillRect(this.marks, handleColor, x - half, y - half, x + half, y + half);
		}
	}

	// ========================================================================
	// Input
	// ========================================================================

	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (!isDisabled() && this.image != null) {
			Handle over = this.dragged;
			if (over == null) {
				final Vector2f local = relativePosition(pos);
				over = handleAt(geometry(), local.x(), local.y());
				if (over == null && this.zoom > 1.0) {
					over = Handle.PAN;
				}
			}
			if (over != null) {
				return cursorOf(over);
			}
		}
		return super.getCursorAt(pos);
	}

	private static Cursor cursorOf(final Handle handle) {
		return switch (handle) {
			case MOVE -> Cursor.move;
			case PAN -> Cursor.grab;
			case N, S -> Cursor.resizeRow;
			case E, W -> Cursor.resizeColumn;
			case NW, SE -> Cursor.resizeNwSe;
			case NE, SW -> Cursor.resizeNeSw;
		};
	}

	@Override
	public void setDisabled(final boolean disabled) {
		if (disabled) {
			endDrag();
		}
		super.setDisabled(disabled);
	}

	@Override
	protected void onDispose() {
		endDrag();
		super.onDispose();
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (this.dragged != null && isDisabled()) {
			// a widget around it was disabled during the drag: the grab does not outlive the input
			endDrag();
		}
		if (input.type() == KeyType.mouse && (input.inputId() == 4 || input.inputId() == 5)
				&& (input.status() == KeyStatus.down || input.status() == KeyStatus.up) && !isDisabled()
				&& this.image != null && isInside(relativePosition(input.pos()))) {
			// the wheel is used up, but does not zoom while a drag goes on: it keeps its start state
			if (input.status() == KeyStatus.down && this.dragged == null) {
				// the notch up (5) zooms in, around the point under the pointer
				zoomAt(relativePosition(input.pos()), input.inputId() == 5 ? ZOOM_STEP : 1.0 / ZOOM_STEP);
			}
			return true;
		}
		return super.systemEventInput(event);
	}

	/** Zoom by a factor and keep the point of the image under a point of the view where it is. */
	private void zoomAt(final Vector2f local, final double factor) {
		final Geometry before = geometry();
		final double imageX = toImageX(before, local.x());
		final double imageY = toImageY(before, local.y());
		this.zoom = Math.max(1.0, Math.min(maxZoom(), this.zoom * factor));
		final Geometry after = geometry();
		this.centerX = imageX - (local.x() - after.centerX()) / after.scale();
		this.centerY = imageY + (local.y() - after.centerY()) / after.scale();
		geometry();
		requestRedraw();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (isDisabled() || this.image == null) {
			// the grab goes with the input
			endDrag();
			return false;
		}
		final KeyStatus status = event.status();
		if (this.dragged != null) {
			if (event.inputId() == this.dragButton && status == KeyStatus.move) {
				dragTo(relativePosition(event.pos()));
				return true;
			}
			if (event.inputId() == this.dragButton && (status == KeyStatus.up || status == KeyStatus.upAfter)) {
				endDrag();
				return true;
			}
			if (status == KeyStatus.abort) {
				endDrag();
			}
			return false;
		}
		if (status == KeyStatus.down && (event.inputId() >= 1 && event.inputId() <= 3)) {
			final Vector2f local = relativePosition(event.pos());
			final Geometry geometry = geometry();
			requestFocus(FocusCause.POINTER);
			Handle handle = event.inputId() == 1 ? handleAt(geometry, local.x(), local.y()) : Handle.PAN;
			if (handle == null && this.zoom > 1.0) {
				handle = Handle.PAN;
			}
			if (handle == null) {
				return true;
			}
			beginDrag(handle, event.inputId(), local, geometry);
			return true;
		}
		return status == KeyStatus.up || status == KeyStatus.pressSingle && isInside(relativePosition(event.pos()));
	}

	private void beginDrag(final Handle handle, final int button, final Vector2f local, final Geometry geometry) {
		this.dragged = handle;
		this.dragButton = button;
		this.dragStartPointer = local;
		this.dragStartCrop = snapshot();
		this.dragStartCenterX = this.centerX;
		this.dragStartCenterY = this.centerY;
		if (handle != Handle.MOVE && handle != Handle.PAN) {
			// keep the distance between the grab point and the handle: the frame does not jump under the pointer
			this.dragOffsetX = toImageX(geometry, local.x()) - handleX(handle, this.dragStartCrop);
			this.dragOffsetY = toImageY(geometry, local.y()) - handleY(handle, this.dragStartCrop);
		}
		grabEvents();
		requestRedraw();
	}

	private void endDrag() {
		if (this.dragged == null) {
			return;
		}
		this.dragged = null;
		unGrabEvents();
		requestRedraw();
	}

	private void dragTo(final Vector2f local) {
		final Geometry geometry = geometry();
		final double[] before = snapshot();
		final double dx = (local.x() - this.dragStartPointer.x()) / geometry.scale();
		final double dy = -(local.y() - this.dragStartPointer.y()) / geometry.scale();
		if (this.dragged == Handle.PAN) {
			this.centerX = this.dragStartCenterX - dx;
			this.centerY = this.dragStartCenterY - dy;
			geometry();
			requestRedraw();
		} else if (this.dragged == Handle.MOVE) {
			final double[] start = this.dragStartCrop;
			this.cropX = Math.max(0.0, Math.min(this.image.getWidth() - start[2], start[0] + dx));
			this.cropY = Math.max(0.0, Math.min(this.image.getHeight() - start[3], start[1] + dy));
		} else {
			resize(this.dragged, this.dragStartCrop, toImageX(geometry, local.x()) - this.dragOffsetX,
					toImageY(geometry, local.y()) - this.dragOffsetY);
		}
		emitIfChanged(before);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		// a drag keeps its start state: the keys wait for its end
		if (isDisabled() || this.image == null || this.dragged != null) {
			return false;
		}
		if (event.status() != KeyStatus.down && event.status() != KeyStatus.downRepeat) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getMeta())) {
			return false;
		}
		final boolean shift = special != null && special.getShift();
		final boolean alt = special != null && special.getAlt();
		final KeyKeyboard key = event.type();
		final double[] before = snapshot();
		boolean imageChanged = false;
		final double step = Math.max(1.0, Math.round(KEY_STEP_PX / geometry().scale()));
		if (key == KeyKeyboard.LEFT || key == KeyKeyboard.RIGHT || key == KeyKeyboard.UP || key == KeyKeyboard.DOWN) {
			final double dx = key == KeyKeyboard.LEFT ? -step : key == KeyKeyboard.RIGHT ? step : 0.0;
			final double dy = key == KeyKeyboard.UP ? -step : key == KeyKeyboard.DOWN ? step : 0.0;
			if (alt) {
				this.centerX += dx;
				this.centerY += dy;
				geometry();
				requestRedraw();
			} else if (shift) {
				final double[] frame = snapshot();
				double targetX = handleX(Handle.SE, frame) + dx;
				double targetY = handleY(Handle.SE, frame) + dy;
				if (this.aspectRatio > 0.0) {
					// the corner takes the larger of both axes: the axis that did not move must not hold the frame back
					if (dx != 0.0) {
						targetY = frame[1] + (targetX - frame[0]) / this.aspectRatio;
					} else {
						targetX = frame[0] + (targetY - frame[1]) * this.aspectRatio;
					}
				}
				resize(Handle.SE, frame, targetX, targetY);
			} else {
				this.cropX = Math.max(0.0, Math.min(this.image.getWidth() - this.cropW, this.cropX + dx));
				this.cropY = Math.max(0.0, Math.min(this.image.getHeight() - this.cropH, this.cropY + dy));
			}
		} else if (key == KeyKeyboard.CHARACTER && event.getChar() != null && !alt) {
			switch (event.getChar()) {
			case '+', '=' -> zoomAt(new Vector2f(geometry().centerX(), geometry().centerY()), ZOOM_STEP);
			case '-', '_' -> zoomAt(new Vector2f(geometry().centerX(), geometry().centerY()), 1.0 / ZOOM_STEP);
			case '0' -> resetView();
			case 'r' -> {
				rotateRight();
				imageChanged = true;
			}
			case 'R' -> {
				rotateLeft();
				imageChanged = true;
			}
			case 'h', 'H' -> {
				flipHorizontal();
				imageChanged = true;
			}
			case 'v', 'V' -> {
				flipVertical();
				imageChanged = true;
			}
			default -> {
				return false;
			}
			}
		} else {
			return false;
		}
		if (imageChanged) {
			// the picture under the frame changed, even when the numbers of the frame did not (a flip of a centered frame)
			requestRedraw();
			emit(CROP_CHANGE, getCrop());
		} else {
			emitIfChanged(before);
		}
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		endDrag();
		requestRedraw();
	}

	// ========================================================================
	// Fluent API
	// ========================================================================

	/**
	 * Fluent {@link #setImage(BufferedImage)}.
	 * @param image the image
	 * @return this cropper
	 */
	public ImageCropper image(final BufferedImage image) {
		setImage(image);
		return this;
	}

	/**
	 * Fluent {@link #setAspectRatio(double)}.
	 * @param ratio width over height, 0 for free
	 * @return this cropper
	 */
	public ImageCropper aspectRatio(final double ratio) {
		setAspectRatio(ratio);
		return this;
	}

	/**
	 * Fluent {@link #setMinCropSize(int)}.
	 * @param pixels the least size, in pixels of the image
	 * @return this cropper
	 */
	public ImageCropper minCropSize(final int pixels) {
		setMinCropSize(pixels);
		return this;
	}

	/**
	 * Fluent {@link #setCrop(Rectangle)}.
	 * @param crop the frame, in pixels of the image
	 * @return this cropper
	 */
	public ImageCropper frame(final Rectangle crop) {
		setCrop(crop);
		return this;
	}

	/**
	 * Fluent {@link #setViewZoom(double)}.
	 * @param zoom the zoom
	 * @return this cropper
	 */
	public ImageCropper viewZoom(final double zoom) {
		setViewZoom(zoom);
		return this;
	}

	/**
	 * Add a listener of {@link #CROP_CHANGE}, called at each step of the user (a drag, a key) that changed the frame.
	 * @param listener the listener, with the frame as {@link #getCrop()} gives it
	 * @return this cropper
	 */
	public ImageCropper onCropChange(final Consumer<Rectangle> listener) {
		subscribe(CROP_CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public ImageCropper borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public ImageCropper borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public ImageCropper background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public ImageCropper transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public ImageCropper border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public ImageCropper cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public ImageCropper padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public ImageCropper padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public ImageCropper padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public ImageCropper margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public ImageCropper margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public ImageCropper margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public ImageCropper onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ImageCropper onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ImageCropper id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ImageCropper tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ImageCropper tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ImageCropper shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ImageCropper visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ImageCropper grow() {
		super.grow();
		return this;
	}

	@Override
	public ImageCropper grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ImageCropper stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ImageCropper stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ImageCropper align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ImageCropper minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ImageCropper minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ImageCropper minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ImageCropper maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ImageCropper maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ImageCropper maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ImageCropper width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ImageCropper height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ImageCropper widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ImageCropper heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ImageCropper clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ImageCropper clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ImageCropper focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ImageCropper tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ImageCropper style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ImageCropper disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ImageCropper cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
