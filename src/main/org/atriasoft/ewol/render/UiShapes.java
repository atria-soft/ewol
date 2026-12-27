/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.render;

import java.util.List;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.render.BlendFactor;
import org.atriasoft.gale.render.BlendOp;
import org.atriasoft.gale.render.BlendState;
import org.atriasoft.gale.render.ColorMask;
import org.atriasoft.gale.render.DepthState;
import org.atriasoft.gale.render.PassFormats;
import org.atriasoft.gale.render.Pipeline;
import org.atriasoft.gale.render.PipelineState;
import org.atriasoft.gale.render.RasterState;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.RenderException;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.SetLayout;
import org.atriasoft.gale.render.ShaderProgram;
import org.atriasoft.gale.render.Topology;
import org.atriasoft.gale.render.UniformData;
import org.atriasoft.gale.render.UniformRef;
import org.atriasoft.gale.render.VertexAttribute;
import org.atriasoft.gale.render.VertexBinding;
import org.atriasoft.gale.render.VertexFormat;
import org.atriasoft.gale.render.VertexLayout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The shapes of ewol through gale's render API (lot R4.2c of gale/doc/RENDER_R4_EWOL.md): the triangles of a
 * {@link org.atriasoft.ewol.compositing.CompositingDrawing} (every box, gradient, nine-slice, stroke and the background of a text),
 * which the facade's {@code color3} program drew until then. The program is its native twin ({@code color3Native}: the projection and the
 * view in the Draw block of set 2, the transformation and the opacity as push constants), the vertices are the retained buffers of
 * the compositing ({@link UiVertices}), and there are two pipelines, made at the first draw that asks for them:
 * <ul>
 * <li>{@code ewol.shape}: triangles, no culling, no depth test, blended {@code SRC_ALPHA, ONE_MINUS_SRC_ALPHA} on the colour and
 * {@code ONE, ONE_MINUS_SRC_ALPHA} on the alpha, for the window (decision Q-R4-17: the alpha of a window that has one, under Vulkan,
 * stays what the background made it);</li>
 * <li>{@code ewol.shape.offscreen}: the same with {@code ALPHA} on the alpha too, for an off-screen target (the blurred veil), which
 * keeps the blend the facade always gave it.</li>
 * </ul>
 * The projection is converted once to the depth range [0, 1] ({@link ClipSpace}), the view is the camera of the scope: both are written
 * into the Draw block, which the draws that follow find written as long as the scope does not change (a block that is set to what it
 * has leaves its version alone, so the ring of the frame holds one copy). The draw goes into the pass that {@link UiFrame#drawPass()}
 * gives, which reopens the window segment an interruption ended. Nothing is drawn, with one warning, when the device cannot make the
 * program (a build without the native shaders: ewol makes them itself, this does not happen with a build of ewol). There is no
 * fallback to the facade: its drawer is gone with the {@code color3} program. Render thread only.
 */
public final class UiShapes {
	private static final Logger LOGGER = LoggerFactory.getLogger(UiShapes.class);
	private static final Uri VERTEX = new Uri("DATA", "color3Native.vert", "ewol");
	private static final Uri FRAGMENT = new Uri("DATA", "color3Native.frag", "ewol");
	/** The blend of what is drawn into the window: the colour as {@code ALPHA}, the alpha of the window kept by {@code ONE, ONE_MINUS_SRC_ALPHA}. */
	public static final BlendState WINDOW_BLEND = new BlendState(true, BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendOp.ADD,
			BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendOp.ADD, ColorMask.ALL);
	/** The positions (location 0, binding 0) and the colours (location 3, binding 3) of {@link UiVertices}: the streams the program reads. */
	static final VertexLayout LAYOUT = new VertexLayout(
			List.of(new VertexBinding(UiVertices.POSITIONS, 3 * Float.BYTES, false), new VertexBinding(UiVertices.COLORS, 4 * Float.BYTES, false)),
			List.of(new VertexAttribute(0, UiVertices.POSITIONS, VertexFormat.FLOAT3, 0),
					new VertexAttribute(3, UiVertices.COLORS, VertexFormat.FLOAT4, 0)));
	private static final UiShapes INSTANCE = new UiShapes();

	/** The device the objects below belong to, null before the first draw. */
	private RenderDevice device = null;
	/** The program cannot be drawn on {@link #device} (reported once). */
	private boolean unusable = false;
	private ShaderProgram program = null;
	private UniformData draw = null;
	private UniformData push = null;
	private UniformRef projectionRef = null;
	private UniformRef viewRef = null;
	private UniformRef transformRef = null;
	private UniformRef opacityRef = null;
	private Pipeline windowPipeline = null;
	private Pipeline offscreenPipeline = null;
	private int drawn = 0;

	private UiShapes() {
	}

	/**
	 * The drawer of the process (one device at a time: it follows the device of the frame).
	 * @return the drawer
	 */
	public static UiShapes instance() {
		return UiShapes.INSTANCE;
	}

	/**
	 * Draw the triangles of a compositing into the pass of the current frame of ewol.
	 * @param vertices the vertices of the compositing: positions and colours, as the last update sent them
	 * @param transform the transformation of the compositing (its place in the widget)
	 * @param opacity the opacity of what is drawn (an overlay that fades in or out, 1 otherwise)
	 * @return true when the draw was recorded
	 */
	public boolean draw(final UiVertices vertices, final Matrix4f transform, final float opacity) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || vertices.count() <= 0) {
			return false;
		}
		return record(ui, ui.drawPass(), vertices, transform, opacity, ui.clipProjection(), ui.camera());
	}

	/**
	 * Draw the triangles of a compositing with a projection and a camera of its own, not the scope's: the background of a text drawn
	 * under a perspective ({@code CompositingText.drawMatrix}, the 3D editors). It goes into the pass of another owner when one is
	 * open that nothing can interrupt (the pass of the 3D view that is drawing, {@link UiFrame#anyPass()}), else into the pass of the
	 * frame.
	 * @param vertices the vertices of the compositing
	 * @param transform the transformation of the compositing
	 * @param opacity the opacity of what is drawn
	 * @param projection the projection, in [-1, 1] as the facade's (converted here to the depth range [0, 1])
	 * @param camera the camera matrix
	 * @return true when the draw was recorded
	 */
	public boolean draw(final UiVertices vertices, final Matrix4f transform, final float opacity, final Matrix4f projection, final Matrix4f camera) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || vertices.count() <= 0) {
			return false;
		}
		return record(ui, ui.anyPass(), vertices, transform, opacity, ClipSpace.zeroToOne(projection), camera);
	}

	private boolean record(final UiFrame ui, final RenderPassEncoder pass, final UiVertices vertices, final Matrix4f transform, final float opacity,
			final Matrix4f clipProjection, final Matrix4f camera) {
		if (pass == null || !ready(ui.device())) {
			return false;
		}
		final Pipeline pipeline = pipeline(ui.isWindowTarget());
		if (!vertices.bind(pass, UiVertices.POSITIONS, UiVertices.COLORS)) {
			// nothing sent yet (the data was set but not flushed, or the update did not run): nothing to draw
			return false;
		}
		// the block of the scope: the same until the scope changes, a set to the same values costs nothing
		this.draw.set(this.projectionRef, clipProjection);
		this.draw.set(this.viewRef, camera);
		this.push.set(this.transformRef, transform);
		this.push.set(this.opacityRef, opacity);
		pass.setPipeline(pipeline);
		pass.setDrawUniforms(this.draw);
		pass.pushConstants(this.push);
		pass.draw(vertices.sentCount(), 0);
		this.drawn++;
		return true;
	}

	/**
	 * How many draws were recorded, for the tests and the probes.
	 * @return the count
	 */
	public int drawCount() {
		return this.drawn;
	}

	/**
	 * The program, for the tests.
	 * @return the program, null before the first draw or when it cannot be drawn
	 */
	public ShaderProgram program() {
		return this.program;
	}

	/**
	 * The push constants as the last draw wrote them (the transformation and the opacity), for the tests.
	 * @return the values, null before the first draw
	 */
	public UniformData pushData() {
		return this.push;
	}

	/**
	 * The Draw block as the last draw left it (the projection in [0, 1] and the view), for the tests.
	 * @return the block, null before the first draw
	 */
	public UniformData drawData() {
		return this.draw;
	}

	/**
	 * The state of the pipeline of the window or of an off-screen target, for the tests.
	 * @param window true for the window, false for an off-screen target
	 * @return the state, null when no such pipeline was made
	 */
	public PipelineState pipelineState(final boolean window) {
		final Pipeline found = window ? this.windowPipeline : this.offscreenPipeline;
		return found == null ? null : found.state();
	}

	/** Have the pipeline of the window made by another thread, when it is not there: see {@link UiFrame#preparePipelines()}. */
	void prepare(final RenderDevice current, final PassFormats window) {
		if (ready(current) && this.windowPipeline == null) {
			current.prepare(pipeline(true), window);
		}
	}

	private Pipeline pipeline(final boolean window) {
		Pipeline found = window ? this.windowPipeline : this.offscreenPipeline;
		if (found == null) {
			final BlendState blend = window ? UiShapes.WINDOW_BLEND : BlendState.ALPHA;
			found = this.device.pipeline(new PipelineState(this.program, UiShapes.LAYOUT, Topology.TRIANGLES, RasterState.DEFAULT,
					DepthState.OFF, blend), window ? "ewol.shape" : "ewol.shape.offscreen");
			if (window) {
				this.windowPipeline = found;
			} else {
				this.offscreenPipeline = found;
			}
		}
		return found;
	}

	/** The objects on {@code current}, made again when the device changed; false when the program cannot be drawn there. */
	private boolean ready(final RenderDevice current) {
		if (current == null) {
			return false;
		}
		if (this.device == current && (this.unusable || this.program != null && !this.program.isDestroyed())) {
			return !this.unusable;
		}
		release();
		try {
			this.program = current.loadProgram(UiShapes.VERTEX, UiShapes.FRAGMENT);
			final SetLayout drawSet = this.program.reflection().set(2);
			if (drawSet == null || !drawSet.hasRingBlock() || this.program.reflection().pushConstants() == null) {
				throw new RenderException(this.program.label(), "no Draw block (set 2) or no push constants: the program reads the matrices and the opacity there",
						"");
			}
			this.draw = UniformData.forBinding(2, drawSet.binding(0));
			this.push = UniformData.forPushConstants(this.program.reflection().pushConstants());
			this.projectionRef = this.program.uniform("in_matrixProjection");
			this.viewRef = this.program.uniform("in_matrixView");
			this.transformRef = this.program.uniform("in_matrixTransformation");
			this.opacityRef = this.program.uniform("in_opacity");
			this.device = current;
			this.unusable = false;
			UiShapes.LOGGER.info("{}: the shapes of ewol are drawn through the render API", this.program.label());
			return true;
		} catch (final RuntimeException e) {
			UiShapes.LOGGER.error("The shapes of ewol cannot be drawn through the render API (a build without the native shaders?), they are not drawn: {}",
					e.getMessage());
			final ShaderProgram made = this.program;
			release();
			if (made != null && !made.isDestroyed()) {
				current.destroyLater(made);
			}
			this.device = current;
			this.unusable = true;
			return false;
		}
	}

	/** Give the program (and its pipelines) back to its device, and forget the objects. */
	public void release() {
		if (this.device != null && this.program != null && !this.program.isDestroyed()) {
			this.device.destroyLater(this.program);
		}
		this.device = null;
		this.program = null;
		this.draw = null;
		this.push = null;
		this.projectionRef = null;
		this.viewRef = null;
		this.transformRef = null;
		this.opacityRef = null;
		this.windowPipeline = null;
		this.offscreenPipeline = null;
		this.unusable = false;
	}
}
