/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.render;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.render.ColorAttachment;
import org.atriasoft.gale.render.DepthAttachment;
import org.atriasoft.gale.render.DepthResolve;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.LoadOp;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.RenderPassDesc;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.WindowTarget;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What ewol draws a frame with (lot R4.2, doc RENDER_R4_EWOL.md section 2): the window pass of gale in segments, and the scope of the
 * widget being drawn.
 * <ul>
 * <li><b>The window pass in segments.</b> {@link #clearWindow} opens the first segment, which clears the window (the background
 * colour, the depth to 1) where the window is cleared. A pass of another owner (a 3D view, thumbnails, a lab), or a copy, interrupts
 * the segment by itself (the interruptible pass of gale); the next scope reopens it, loading what the segments before it stored, with the
 * viewport and the scissor of the scope. The window is never resolved by ewol, so a segment may always be suspended.</li>
 * <li><b>The scope</b> of a widget: its viewport (its clip, truncated to whole pixels as the facade always did), the scissor that
 * keeps the viewport inside the area of the pass (gale requires it; a viewport that leaves the window, or an animated overlay that
 * shrinks to nothing, never reaches gale as an empty or outside rectangle), its projection and its camera. The matrices are computed
 * where they always were; this class takes them.</li>
 * <li><b>The bridge.</b> As long as a compositing draws through the deprecated facade, the scope is copied into it (viewport,
 * matrix stack), and its draws land in the pass that is open (allowed under OpenGL). The bridge leaves with the last compositing
 * (lot R4.2f).</li>
 * </ul>
 * One frame is current at a time ({@link #current()}), on the render thread only; the static entry points copy the scope into the
 * facade even when there is no current frame (a widget drawn alone, a test).
 */
public final class UiFrame {
	private static final Logger LOGGER = LoggerFactory.getLogger(UiFrame.class);
	/** The warnings given already, each once. */
	private static final Set<String> warned = ConcurrentHashMap.newKeySet();
	private static UiFrame current = null;
	/** The number of the frame being drawn: one more at each {@link #begin}. */
	private static long frameNumber = 0;
	/** The draws of a widget's scope skipped because a pass of another owner was open, for the whole process ({@link #skippedDrawCount()}). */
	private static final AtomicLong SKIPPED = new AtomicLong();

	private final Frame frame;
	private final RenderDevice device;
	private final PixelRect area;
	private final Deque<Matrix4f> projections = new ArrayDeque<>();
	private Matrix4f projection = Matrix4f.IDENTITY;
	private Matrix4f camera = Matrix4f.IDENTITY;
	private PixelRect viewport = null;
	private PixelRect scissor = null;
	/** The projection of the scope converted to the depth range [0, 1] of the render API, null until it is asked for. */
	private Matrix4f clipProjection = null;
	/** The pass of an off-screen target the widgets draw into for a while (the blurred veil), null for the window; see {@link #into}. */
	private RenderPassEncoder foreign = null;
	private PixelRect foreignArea = null;
	/** The viewport and the scissor the open segment has (what was posed on it last), null when no segment is open. */
	private PixelRect passViewport = null;
	private PixelRect passScissor = null;
	private Color background = null;
	private boolean started = false;
	private RenderPassEncoder pass = null;
	private int segments = 0;
	private int interruptions = 0;

	private UiFrame(final Frame frame, final RenderDevice device) {
		this.frame = frame;
		this.device = device;
		if (frame == null) {
			this.area = null;
		} else {
			final WindowTarget window = frame.window();
			this.area = new PixelRect(0, 0, window.width(), window.height());
		}
	}

	/**
	 * Start the drawing of a frame: it becomes the current one. Ends the frame that was not ended (an exception on its way).
	 * @param frame the frame of the render device (its window is drawn into), null when there is none (nothing is recorded, the bridge
	 *        still copies the scope into the facade)
	 * @return the new current frame
	 */
	public static UiFrame begin(final Frame frame) {
		return UiFrame.begin(frame, null);
	}

	/**
	 * Start the drawing of a frame, with the device its compositings make their pipelines on (lot R4.2c): it becomes the current one.
	 * Ends the frame that was not ended (an exception on its way).
	 * @param frame the frame of the render device (its window is drawn into), null when there is none
	 * @param device the render device of the frame, null for none: the compositings ported to the render API then draw nothing
	 * @return the new current frame
	 */
	public static UiFrame begin(final Frame frame, final RenderDevice device) {
		final UiFrame old = UiFrame.current;
		if (old != null) {
			old.end();
		}
		final UiFrame made = new UiFrame(frame, device);
		UiFrame.frameNumber++;
		UiFrame.current = made;
		return made;
	}

	/**
	 * The frame being drawn.
	 * @return the frame, null between two frames (render thread only)
	 */
	public static UiFrame current() {
		return UiFrame.current;
	}

	/**
	 * The number of the frame being drawn (or drawn last): one more each time a frame begins. The caches of ewol that live from one frame to
	 * the next stamp their entries with it ({@link UiTextureSets}).
	 * @return the number, 0 before the first frame
	 */
	public static long frameNumber() {
		return UiFrame.frameNumber;
	}

	/**
	 * How many draws were skipped, since the start of the process, because a pass of another owner that nothing can interrupt was open (a
	 * 3D view that is drawing) and the draw uses the scope of its widget, which is not the one of that view: the warning is given once,
	 * this counts every one, for the tests and the probes.
	 * @return the count
	 */
	public static long skippedDrawCount() {
		return UiFrame.SKIPPED.get();
	}

	/**
	 * The render device of the frame, where a compositing makes its program and its pipelines.
	 * @return the device, null when the frame was begun without one
	 */
	public RenderDevice device() {
		return this.device;
	}

	/**
	 * Tell if the frame records into a pass of the render device.
	 * @return false for a frame without a device frame
	 */
	public boolean isRecording() {
		return this.frame != null;
	}

	/** The facade of gale takes the scope too, where it can run (OpenGL, and the null backend where it only tracks). */
	private static boolean bridged() {
		return FacadeMode.isUsable();
	}

	// ----------------------------------------------------------------------------------------------------------------------
	// the window pass in segments
	// ----------------------------------------------------------------------------------------------------------------------

	/**
	 * Clear the window and start the first segment: colour to the background, depth to 1. The first segment always opens, even when a
	 * 3D view comes first, so that the window of Vulkan is never loaded without having been written.
	 * @param color the background colour of the window
	 */
	public static void clearWindow(final Color color) {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.clear(color);
		}
	}

	private void clear(final Color color) {
		this.background = color;
		this.started = true;
		if (this.frame == null) {
			return;
		}
		suspend();
		// the first segment starts on the whole window, whatever the widgets drawn before it (the veil) left in the scope
		this.viewport = this.area;
		this.scissor = this.area;
		openSegment(LoadOp.CLEAR);
	}

	private void openSegment(final LoadOp load) {
		final WindowTarget window = this.frame.window();
		final ColorAttachment colorAttachment = new ColorAttachment(window.color(), load, StoreOp.STORE, this.background, null);
		final DepthAttachment depthAttachment = window.depth() == null ? null
				: new DepthAttachment(window.depth(), load, StoreOp.STORE, 1.0f, null, DepthResolve.ANY);
		this.segments++;
		final RenderPassDesc desc = new RenderPassDesc("ewol.window #" + this.segments, List.of(colorAttachment), depthAttachment, null,
				this::interrupted);
		this.pass = this.frame.encoder().beginPass(desc);
		// a pass opens on its whole area, viewport and scissor
		this.passViewport = this.area;
		this.passScissor = this.area;
		posePassScope();
		// the opening of the pass leaves the facade the viewport of the area, then the one of the scope when the pass was given it: what
		// a compositing that still draws through the facade sees is always the scope's, an empty one included
		facadeViewport();
	}

	/** The owner of another pass (or a copy) ended the window pass: it is reopened by the next scope. */
	private void interrupted() {
		this.pass = null;
		this.passViewport = null;
		this.passScissor = null;
		this.interruptions++;
		// the pass gave the facade the viewport it had when the pass opened: it has the one of the scope, as it had through the
		// foreign pass the facade's draws used to make beside ewol's
		facadeViewport();
	}

	/** Give the facade the viewport of the scope (bridged only). */
	private void facadeViewport() {
		if (UiFrame.bridged() && this.viewport != null) {
			OpenGL.setViewPort(new Vector2i(this.viewport.x(), this.viewport.y()), new Vector2i(this.viewport.width(), this.viewport.height()));
		}
	}

	/**
	 * The viewport and the scissor of the scope, on the pass that has just been opened or when the scope changes. An empty viewport is
	 * refused by gale (a viewport of 0 is not valid in Vulkan), so the pass keeps the one it has and gets an empty scissor: nothing is
	 * drawn in it, as nothing was with the facade's empty viewport.
	 */
	private void posePassScope() {
		final RenderPassEncoder target = this.foreign != null ? this.foreign : this.pass;
		if (target == null || this.viewport == null) {
			return;
		}
		if (this.viewport.width() > 0 && this.viewport.height() > 0) {
			target.setViewport(this.viewport);
			if (this.foreign == null) {
				this.passViewport = this.viewport;
			}
		}
		target.setScissor(this.scissor);
		if (this.foreign == null) {
			this.passScissor = this.scissor;
		}
	}

	/**
	 * Open the segment that follows an interruption, when the window pass has started and none is open. Not while a pass of another
	 * owner that nothing can interrupt is open (a 3D view that is drawing): gale refuses a pass inside a pass, so the segment waits
	 * for the next scope after it.
	 */
	private void ensurePass() {
		if (this.started && this.frame != null && this.pass == null && !isForeignOpen()) {
			openSegment(LoadOp.LOAD);
		}
	}

	/** Whether a pass that is not ewol's is open: the window pass is not, so the pass open is another owner's. */
	private boolean isForeignOpen() {
		return this.foreign == null && this.pass == null && this.frame.encoder().openPass() != null;
	}

	/**
	 * The window pass, open: reopened with load, with the viewport and the scissor of the scope, when another pass or a copy
	 * interrupted it. For a widget that draws by the render API only. Never keep the encoder past the draw of the widget.
	 * @return the pass of the window, never null
	 * @throws IllegalStateException when the window pass has not started (before the window is cleared), there is no device frame, or a
	 *         pass of another owner that nothing can interrupt is open (a 3D view that is drawing: the window pass cannot be reopened
	 *         inside it, and the scope of a widget is not the one of the view)
	 */
	public RenderPassEncoder pass() {
		if (this.frame == null || !this.started) {
			throw new IllegalStateException("the window pass of ewol has not started: it starts when the window is cleared");
		}
		ensurePass();
		if (this.pass == null) {
			throw new IllegalStateException("the window pass of ewol cannot be reopened: a pass of another owner that nothing can interrupt is open");
		}
		return this.pass;
	}

	/**
	 * The pass the compositings ported to the render API draw into, ready: the pass of the off-screen target when one is stacked
	 * ({@link #into}), else the window pass, reopened with load, with the viewport and the scissor of the scope, when another pass or a
	 * copy interrupted it. Never keep it past the draw.
	 * @return the pass, null when there is nowhere to draw: no device frame (a widget drawn alone, a test), or the window has not been
	 *         cleared yet (a widget drawn before it, outside any off-screen target)
	 */
	public RenderPassEncoder drawPass() {
		if (this.foreign != null) {
			return this.foreign;
		}
		if (this.frame == null || !this.started) {
			return null;
		}
		if (isForeignOpen()) {
			// the scope of a widget is not the one of a 3D view: not drawn there (see anyPass for the draws that bring their matrices)
			UiFrame.SKIPPED.incrementAndGet();
			UiFrame.warnOnce("a compositing of ewol draws with the scope of its widget while a pass of another owner is open: skipped");
			return null;
		}
		ensurePass();
		return this.pass;
	}

	/**
	 * The pass a draw that brings its own projection and camera goes into (the text of a 3D view, {@code drawMatrix}): the pass of
	 * another owner when one is open and nothing can interrupt it (the pass of a 3D view that is drawing: the draw lands in it, with
	 * its viewport and its scissor, as the facade's draws did), else what {@link #drawPass()} gives. The draw is compatible with that pass
	 * (same layout, same pipeline); its blend is the one of the window ({@link UiShapes#WINDOW_BLEND}): the render API does not tell what a
	 * pass of another owner writes to, so an off-screen pass of another owner gets {@code ONE, ONE_MINUS_SRC_ALPHA} on the alpha where the
	 * facade gave {@code SRC_ALPHA, ONE_MINUS_SRC_ALPHA}: only the alpha differs, not the colour. The owner of the pass rebinds its own
	 * pipeline, sets and Draw block after a draw of ewol, and ewol never closes it.
	 * @return the pass, null when there is nowhere to draw
	 */
	public RenderPassEncoder anyPass() {
		if (this.foreign == null && this.frame != null && this.started && isForeignOpen()) {
			return this.frame.encoder().openPass();
		}
		return drawPass();
	}

	/**
	 * Warn, once, when a widget has set the projection or the camera of the deprecated facade itself ({@code OpenGL.setMatrix},
	 * {@code setCameraMatrix}) and draws compositings: they draw with the scope ({@link #projection(Matrix4f)}, {@link #camera(Matrix4f)}),
	 * not with the matrices of the facade, as the facade's compositings did (rule of the scope, lot R4.2c). Only where the facade runs and
	 * keeps the scope (the bridge).
	 */
	void checkFacadeMatrices() {
		if (UiFrame.bridged()) {
			final Matrix4f facadeProjection = OpenGL.getMatrix();
			final Matrix4f facadeCamera = OpenGL.getCameraMatrix();
			if (facadeProjection != this.projection && !facadeProjection.equals(this.projection)
					|| facadeCamera != this.camera && !facadeCamera.equals(this.camera)) {
				UiFrame.warnOnce("a widget set the matrices of the facade (OpenGL.setMatrix, setCameraMatrix) and draws compositings: they draw with the scope of "
						+ "UiFrame (UiFrame.projection, UiFrame.camera), not with the facade's matrices: the draw is not where the widget expects");
			}
		}
	}

	/** Give the warnings again, for the tests: each is given once for the life of the process otherwise. */
	public static void resetWarnings() {
		UiFrame.warned.clear();
	}

	private static void warnOnce(final String message) {
		if (UiFrame.warned.add(message)) {
			UiFrame.LOGGER.warn(message);
		}
	}

	/**
	 * Tell whether what is drawn now goes to the window, not to an off-screen target: the window has an alpha channel under Vulkan that
	 * what is blended into it keeps at the opacity of the background ({@code ONE, ONE_MINUS_SRC_ALPHA}), an off-screen target keeps
	 * the plain {@code ALPHA} (decision Q-R4-17 of gale/doc/RENDER_R4_EWOL.md).
	 * @return true for the window
	 */
	public boolean isWindowTarget() {
		return this.foreign == null;
	}

	/**
	 * Draw into an off-screen pass for the time of {@code work}: the widgets set their viewport and scissor on it (the scissor inside
	 * {@code area}) and the compositings ported to the render API record into it, not into the window pass, which is left as it is. The
	 * pass is the caller's: opened before, closed after. The scope (viewport, scissor) of the window is given back at the end.
	 * @param pass the open pass of the off-screen target
	 * @param area the rectangle of the pass (its whole area)
	 * @param work what is drawn
	 */
	public void into(final RenderPassEncoder pass, final PixelRect area, final Runnable work) {
		final RenderPassEncoder outerPass = this.foreign;
		final PixelRect outerArea = this.foreignArea;
		final PixelRect outerViewport = this.viewport;
		final PixelRect outerScissor = this.scissor;
		this.foreign = pass;
		this.foreignArea = area;
		this.viewport = area;
		this.scissor = area;
		try {
			work.run();
		} finally {
			this.foreign = outerPass;
			this.foreignArea = outerArea;
			this.viewport = outerViewport;
			this.scissor = outerScissor;
			if (this.foreign != null || this.pass != null) {
				posePassScope();
			}
		}
	}

	/** End the open segment by hand (a widget that is going to open a pass of its own may; it is not required). */
	public void suspend() {
		final RenderPassEncoder open = this.pass;
		if (open != null) {
			this.pass = null;
			this.passViewport = null;
			this.passScissor = null;
			open.close();
		}
	}

	/** End the frame: the open segment is closed, and the frame is no longer current. */
	public void end() {
		try {
			suspend();
		} finally {
			if (UiFrame.current == this) {
				UiFrame.current = null;
			}
		}
	}

	/**
	 * How many segments were opened.
	 * @return the count (1 for a frame no foreign pass interrupted, 0 before the window is cleared)
	 */
	public int segments() {
		return this.segments;
	}

	/**
	 * How many times another pass or a copy ended the window pass by itself.
	 * @return the count
	 */
	public int interruptions() {
		return this.interruptions;
	}

	/**
	 * The scissor the open segment has: the scope's, or an empty one when the scope's viewport is empty.
	 * @return the rectangle, null when no segment is open
	 */
	public PixelRect passScissor() {
		return this.passScissor;
	}

	/**
	 * The viewport the open segment has: the scope's, or the one it had before an empty one (gale refuses an empty viewport).
	 * @return the rectangle, null when no segment is open
	 */
	public PixelRect passViewport() {
		return this.passViewport;
	}

	/**
	 * Tell if a segment is open.
	 * @return true while the window pass is open
	 */
	public boolean isPassOpen() {
		return this.pass != null;
	}

	// ----------------------------------------------------------------------------------------------------------------------
	// the scope of a widget
	// ----------------------------------------------------------------------------------------------------------------------

	/**
	 * Set the viewport of what is drawn next, in pixels of the window (the origin at the bottom left): each value is truncated to whole
	 * pixels, as the facade always did. Reopens the window pass when it was interrupted.
	 * @param x left edge
	 * @param y bottom edge
	 * @param width width
	 * @param height height
	 */
	public static void viewport(final float x, final float y, final float width, final float height) {
		UiFrame.viewport((int) x, (int) y, (int) width, (int) height);
	}

	/**
	 * Set the viewport of what is drawn next, in whole pixels of the window (the origin at the bottom left).
	 * @param x left edge (may be negative: an overlay that slides out of the window)
	 * @param y bottom edge
	 * @param width width, 0 for an empty viewport that draws nothing
	 * @param height height
	 */
	public static void viewport(final int x, final int y, final int width, final int height) {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.setViewport(x, y, width, height);
		}
		if (UiFrame.bridged()) {
			OpenGL.setViewPort(new Vector2i(x, y), new Vector2i(width, height));
		}
	}

	private void setViewport(final int x, final int y, final int width, final int height) {
		this.viewport = new PixelRect(x, y, width, height);
		final PixelRect inside = this.foreign != null ? this.foreignArea : this.area;
		this.scissor = inside == null ? null : UiFrame.intersect(this.viewport, inside);
		if (this.foreign == null) {
			ensurePass();
		}
		posePassScope();
	}

	/** The part of a rectangle inside the area (empty, with a size of 0, when they do not meet). */
	static PixelRect intersect(final PixelRect rect, final PixelRect area) {
		final int left = Math.max(rect.x(), area.x());
		final int bottom = Math.max(rect.y(), area.y());
		final int right = Math.min(rect.x() + rect.width(), area.x() + area.width());
		final int top = Math.min(rect.y() + rect.height(), area.y() + area.height());
		if (right <= left || top <= bottom) {
			return new PixelRect(area.x(), area.y(), 0, 0);
		}
		return new PixelRect(left, bottom, right - left, top - bottom);
	}

	/**
	 * The scope's scissor: the viewport inside the area of the window pass.
	 * @return the rectangle, null before any viewport was set
	 */
	public PixelRect scissor() {
		return this.scissor;
	}

	/**
	 * The viewport of the scope.
	 * @return the rectangle, null before any was set
	 */
	public PixelRect viewport() {
		return this.viewport;
	}

	/**
	 * The projection of the scope.
	 * @return the matrix
	 */
	public Matrix4f projection() {
		return this.projection;
	}

	/**
	 * The camera of the scope.
	 * @return the matrix
	 */
	public Matrix4f camera() {
		return this.camera;
	}

	/**
	 * The projection of the scope for the render API: {@link ClipSpace#zeroToOne} of {@link #projection()}, made once for each projection.
	 * @return the matrix
	 */
	public Matrix4f clipProjection() {
		if (this.clipProjection == null) {
			this.clipProjection = ClipSpace.zeroToOne(this.projection);
		}
		return this.clipProjection;
	}

	/** Open a scope: what is set next ({@link #projection(Matrix4f)}) is given back by {@link #pop()}. */
	public static void push() {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.projections.push(ui.projection);
		}
		if (UiFrame.bridged()) {
			OpenGL.push();
		}
	}

	/** Close the scope opened by {@link #push()}: its projection is given back, the camera is reset (as the facade's stack does). */
	public static void pop() {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.projection = ui.projections.isEmpty() ? Matrix4f.IDENTITY : ui.projections.pop();
			ui.clipProjection = null;
			ui.camera = Matrix4f.IDENTITY;
		}
		if (UiFrame.bridged()) {
			OpenGL.pop();
		}
	}

	/**
	 * Set the projection of the scope.
	 * @param matrix the projection
	 */
	public static void projection(final Matrix4f matrix) {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.projection = matrix;
			ui.clipProjection = null;
		}
		if (UiFrame.bridged()) {
			OpenGL.setMatrix(matrix);
		}
	}

	/**
	 * Set the camera of the scope (its scroll and zoom).
	 * @param matrix the camera
	 */
	public static void camera(final Matrix4f matrix) {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.camera = matrix;
		}
		if (UiFrame.bridged()) {
			OpenGL.setCameraMatrix(matrix);
		}
	}

	/** Forget every scope: the matrix stack starts again from the identity (the start of a frame). */
	public static void resetMatrices() {
		final UiFrame ui = UiFrame.current;
		if (ui != null) {
			ui.projections.clear();
			ui.projection = Matrix4f.IDENTITY;
			ui.clipProjection = null;
			ui.camera = Matrix4f.IDENTITY;
		}
		if (UiFrame.bridged()) {
			OpenGL.setBasicMatrix(Matrix4f.IDENTITY);
		}
	}
}
