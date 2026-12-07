/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.render.ColorAttachment;
import org.atriasoft.gale.render.Filter;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.LoadOp;
import org.atriasoft.gale.render.PixelData;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.render.ReadbackTicket;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.RenderPassDesc;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.TextureView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What makes the blurred image under a pop-up with a veil: the window drawn once under the pop-up, made small, then
 * blurred. Null is the plain veil: no device frame to draw off screen in, or a capture that failed.
 */
interface BackdropRenderer {
	/** How much smaller than the window the image is, on each side. */
	int DOWNSAMPLE = 4;
	/**
	 * How many frames a readback may wait before it is given up: the device reads it back at the end of the frame that made it (two frames
	 * in flight at most), so one that is not ready after this many was dropped (a frame that was never submitted) and never will be.
	 */
	int LATE_POLLS = 16;

	/**
	 * Make the blurred image of what lies under a pop-up.
	 * @param width the width of the window, in pixels of the screen
	 * @param height the height of the window
	 * @param sigma the spread of the blur, in pixels of the screen
	 * @param clear the background of the window
	 * @param drawUnder draws what lies under the pop-up, as the window draws it
	 * @return the image, top row first, the size of the window divided by {@link #DOWNSAMPLE}; null for the plain veil, or when the pixels
	 *         are not there yet (the render device reads them back at the end of the frame, Vulkan): {@link #isPending()} then tells, and
	 *         {@link #poll()} gives the image in a later frame
	 */
	BufferedImage capture(int width, int height, float sigma, Color clear, Runnable drawUnder);

	/**
	 * Tell if the last capture is waiting for its pixels (the render device gives them back at the end of the frame).
	 * @return true when {@link #poll()} may give the image in a later frame
	 */
	default boolean isPending() {
		return false;
	}

	/**
	 * The image of the last capture, once its pixels are back.
	 * @return the image, or null while the pixels are not there (or when no capture waits)
	 */
	default BufferedImage poll() {
		return null;
	}

	/**
	 * Tell if the last capture gave no image because a widget under the pop-up threw while it was drawn: its bug, not the renderer's,
	 * which will throw again at the next capture of the same window.
	 * @return true when the last capture was lost to a widget that threw
	 */
	default boolean widgetFailed() {
		return false;
	}

	/** Give back what the renderer keeps on the graphic card (no pop-up with a blur is left). */
	void release();

	/** No blur: the plain veil (no backend, the tests). */
	BackdropRenderer PLAIN = new BackdropRenderer() {
		@Override
		public BufferedImage capture(final int width, final int height, final float sigma, final Color clear,
				final Runnable drawUnder) {
			return null;
		}

		@Override
		public void release() {}
	};

	/** The renderer of the window: the render API of gale, on every backend. */
	static BackdropRenderer gpu() {
		return new Gpu();
	}

	/**
	 * Through the render API of gale: the window drawn into a texture of its size, blitted to a quarter, read back and
	 * blurred on the processor (the image is small and made once per opening). On every backend since lot R4.2f: the widgets under
	 * the pop-up draw into the pass of the off-screen target through the render API ({@link UiFrame#into}). The pixels of the readback
	 * are there at once under OpenGL; under Vulkan only at the end of the frame, so the image comes in the frame after ({@link #poll()}).
	 */
	final class Gpu implements BackdropRenderer {
		private static final Logger LOGGER = LoggerFactory.getLogger(BackdropRenderer.class);

		private RenderDevice device = null;
		private GpuTexture full = null;
		private GpuTexture half = null;
		private GpuTexture small = null;
		/** The depth the 3D views use under the pop-up: the pass of ewol has none (its pipelines do not test the depth), a view's pass has. */
		private GpuTexture depth = null;
		/** The render API failed once (a widget under the pop-up opens a pass of its own: a 3D view): the plain veil from then on. */
		private boolean refused = false;
		/** The readback of the last capture when its pixels were not there at once, with the blur it asks for; null for none. */
		private ReadbackTicket pending = null;
		private float pendingSigma = 0.0f;
		/** How many frames the pending readback has waited. */
		private int pendingPolls = 0;
		/** The readback that was given up was told already. */
		private boolean gaveUp = false;
		/** The last capture was lost to a widget under the pop-up that threw. */
		private boolean widgetFailed = false;
		/** The stack of a widget that threw was written already: the following ones are one line. */
		private boolean stackWritten = false;

		@Override
		public BufferedImage capture(final int width, final int height, final float sigma, final Color clear,
				final Runnable drawUnder) {
			// a readback still waiting belongs to a capture that is replaced (or to a pop-up that closed): never given to this one, whatever
			// way this call ends
			this.pending = null;
			this.widgetFailed = false;
			if (this.refused || width < DOWNSAMPLE || height < DOWNSAMPLE) {
				return null;
			}
			final GaleContext context = Gale.getContext();
			final RenderDevice current = context == null ? null : context.getRenderDevice();
			final Frame frame = context == null ? null : context.getFrame();
			if (current == null || frame == null) {
				return null;
			}
			try {
				return draw(current, frame, width, height, sigma, clear, drawUnder);
			} catch (final Throwable ex) {
				this.refused = true;
				LOGGER.warn("The backdrop of a pop-up is not blurred: the window could not be drawn off screen ({}); the plain "
						+ "veil is drawn from now on", ex.toString());
				return null;
			}
		}

		private BufferedImage draw(final RenderDevice current, final Frame frame, final int width, final int height,
				final float sigma, final Color clear, final Runnable drawUnder) {
			final int smallWidth = width / DOWNSAMPLE;
			final int smallHeight = height / DOWNSAMPLE;
			prepare(current, width, height, smallWidth, smallHeight);
			final TextureView fullView = TextureView.of(this.full);
			final TextureView smallView = TextureView.of(this.small);
			boolean widgetFailed = false;
			try {
				// the widgets under the pop-up draw into the target: the compositings of the render API record there, not in the window's;
				// the frame opens its pass, which a 3D view interrupts when it opens its own on the same target (and reopens with load)
				final UiFrame ui = UiFrame.current();
				if (ui == null) {
					drawWithoutUi(frame, fullView, clear, width, height, drawUnder);
				} else {
					ui.into(new UiFrame.Offscreen("ewol.backdrop", fullView, TextureView.of(this.depth), width, height, clear), drawUnder);
				}
			} catch (final Throwable ex) {
				// a widget under the pop-up threw: its bug, not the renderer's; no image this time
				widgetFailed = true;
				this.widgetFailed = true;
				failure(ex);
			}
			if (widgetFailed) {
				return null;
			}
			// two steps of 2x: a box of 4x4 pixels (one LINEAR blit would read 2x2 of them and alias)
			final PixelRect halfRect = new PixelRect(0, 0, width / 2, height / 2);
			final TextureView halfView = TextureView.of(this.half);
			frame.encoder().blit(fullView, new PixelRect(0, 0, width, height), halfView, halfRect, Filter.LINEAR);
			frame.encoder().blit(halfView, halfRect, smallView, new PixelRect(0, 0, smallWidth, smallHeight), Filter.LINEAR);
			final ReadbackTicket ticket = frame.encoder().readback(smallView, new PixelRect(0, 0, smallWidth, smallHeight));
			if (!ticket.isReady()) {
				// the pixels are there at the end of the frame (Vulkan): poll() gives the image in a later one
				watch(ticket, sigma);
				return null;
			}
			return blur(ticket, sigma);
		}

		@Override
		public boolean widgetFailed() {
			return this.widgetFailed;
		}

		/** A widget under the pop-up threw: the whole trace the first time, the cause alone after (the window asks no more for this pop-up). */
		private void failure(final Throwable ex) {
			final String message = "A widget under a pop-up threw while the window was drawn off screen for its blurred backdrop: the veil "
					+ "of this pop-up stays plain";
			if (this.stackWritten) {
				LOGGER.warn("{} ({})", message, ex.toString());
			} else {
				this.stackWritten = true;
				LOGGER.warn(message, ex);
			}
		}

		/** A frame of ewol is not current (a test): the pass of the target is this renderer's, nothing interrupts it. */
		private static void drawWithoutUi(final Frame frame, final TextureView color, final Color clear, final int width, final int height,
				final Runnable drawUnder) {
			final RenderPassDesc desc = new RenderPassDesc("ewol.backdrop", List.of(new ColorAttachment(color, LoadOp.CLEAR, StoreOp.STORE, clear, null)),
					null, new PixelRect(0, 0, width, height));
			try (RenderPassEncoder pass = frame.encoder().beginPass(desc)) {
				drawUnder.run();
			}
		}

		private static BufferedImage blur(final ReadbackTicket ticket, final float sigma) {
			final PixelData data = ticket.await();
			final int[] argb = toArgb(data);
			final int[] blurred = BackdropBlur.gaussian(argb, data.width(), data.height(), sigma / DOWNSAMPLE);
			final BufferedImage image = new BufferedImage(data.width(), data.height(), BufferedImage.TYPE_INT_ARGB);
			image.setRGB(0, 0, data.width(), data.height(), blurred, 0, data.width());
			return image;
		}

		/** Wait for the pixels of a readback that is not ready (the capture, the tests). */
		void watch(final ReadbackTicket ticket, final float sigma) {
			this.pending = ticket;
			this.pendingSigma = sigma;
			this.pendingPolls = 0;
		}

		@Override
		public boolean isPending() {
			return this.pending != null;
		}

		@Override
		public BufferedImage poll() {
			final ReadbackTicket ticket = this.pending;
			if (ticket == null) {
				return null;
			}
			if (!ticket.isReady()) {
				this.pendingPolls++;
				if (this.pendingPolls >= LATE_POLLS) {
					// the device dropped it (a frame that was not submitted never reads back): the pop-up keeps the image it has
					this.pending = null;
					if (!this.gaveUp) {
						this.gaveUp = true;
						LOGGER.warn("The backdrop of a pop-up keeps its last image: the pixels of a capture did not come back in {} frames",
								LATE_POLLS);
					}
				}
				return null;
			}
			this.pending = null;
			try {
				return blur(ticket, this.pendingSigma);
			} catch (final RuntimeException ex) {
				// the readback failed: the plain veil, as a capture that failed
				LOGGER.warn("The backdrop of a pop-up is not blurred: its pixels could not be read back ({})", ex.toString());
				return null;
			}
		}

		/** The textures of this size, made again when the size or the device changed. */
		private void prepare(final RenderDevice current, final int width, final int height, final int smallWidth,
				final int smallHeight) {
			if (this.device == current && this.full != null && this.full.desc().width() == width
					&& this.full.desc().height() == height) {
				return;
			}
			release();
			this.device = current;
			this.full = current.createTexture(new TextureDesc("ewol.backdrop.full", TextureKind.TEXTURE_2D,
					TextureFormat.RGBA8, width, height, 1, 1, 1, Set.of(TextureUsage.COLOR_TARGET, TextureUsage.TRANSFER_SRC)));
			this.half = current.createTexture(new TextureDesc("ewol.backdrop.half", TextureKind.TEXTURE_2D,
					TextureFormat.RGBA8, width / 2, height / 2, 1, 1, 1,
					Set.of(TextureUsage.TRANSFER_DST, TextureUsage.TRANSFER_SRC)));
			this.small = current.createTexture(new TextureDesc("ewol.backdrop.small", TextureKind.TEXTURE_2D,
					TextureFormat.RGBA8, smallWidth, smallHeight, 1, 1, 1,
					Set.of(TextureUsage.TRANSFER_DST, TextureUsage.TRANSFER_SRC)));
			this.depth = current.createTexture(new TextureDesc("ewol.backdrop.depth", TextureKind.TEXTURE_2D,
					TextureFormat.DEPTH24, width, height, 1, 1, 1, Set.of(TextureUsage.DEPTH_TARGET)));
		}

		/** The pixels read back (RGBA, top row first), as opaque ARGB. */
		private static int[] toArgb(final PixelData data) {
			final byte[] bytes = data.data();
			final int[] argb = new int[data.width() * data.height()];
			for (int i = 0; i < argb.length; i++) {
				final int at = i * 4;
				argb[i] = 0xFF000000 | (bytes[at] & 0xFF) << 16 | (bytes[at + 1] & 0xFF) << 8 | bytes[at + 2] & 0xFF;
			}
			return argb;
		}

		@Override
		public void release() {
			this.pending = null;
			if (this.device != null) {
				if (this.full != null) {
					this.device.destroyLater(this.full);
				}
				if (this.half != null) {
					this.device.destroyLater(this.half);
				}
				if (this.small != null) {
					this.device.destroyLater(this.small);
				}
				if (this.depth != null) {
					this.device.destroyLater(this.depth);
				}
			}
			this.full = null;
			this.half = null;
			this.small = null;
			this.depth = null;
			this.device = null;
		}
	}
}
