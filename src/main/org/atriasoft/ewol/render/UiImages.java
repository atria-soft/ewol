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
import org.atriasoft.gale.render.BindingKind;
import org.atriasoft.gale.render.BindingLayout;
import org.atriasoft.gale.render.BlendState;
import org.atriasoft.gale.render.DepthState;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.PassFormats;
import org.atriasoft.gale.render.Pipeline;
import org.atriasoft.gale.render.PipelineState;
import org.atriasoft.gale.render.RasterState;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.RenderException;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.SamplerDesc;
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
 * The images of ewol through gale's render API (lot R4.2d of gale/doc/RENDER_R4_EWOL.md): the triangles of a texture, which the
 * facade's {@code textured3D} program drew until then: the images ({@code CompositingImage}), the SVG, the icons of an atlas and the
 * images of a theme (the fill of a box and its nine-slice frame). The program is its native twin ({@code textured3DNative}: the
 * projection and the view in the Draw block of set 2, the texture and its sampler in set 1, the transformation and the opacity as push
 * constants), the vertices are the retained buffers of the compositing ({@link UiVertices}: positions, texture coordinates, colours),
 * and there are two pipelines, made at the first draw that asks for them, as the shapes' ({@link UiShapes}):
 * <ul>
 * <li>{@code ewol.image}: triangles, no culling, no depth test, the blend of the window ({@link UiShapes#WINDOW_BLEND}: {@code ALPHA} on
 * the colour, {@code ONE, ONE_MINUS_SRC_ALPHA} on the alpha, decision Q-R4-17);</li>
 * <li>{@code ewol.image.offscreen}: the same with {@code ALPHA} on the alpha too, for an off-screen target (the blurred veil).</li>
 * </ul>
 * The set of a texture is made once for each (texture, sampler) ({@link UiTextureSets}), the sampler being the one the resource of
 * the texture describes ({@code samplerDesc()}: nearest or linear, clamped or repeated). The projection is converted once to the depth
 * range [0, 1] ({@link ClipSpace}), the view is the camera of the scope; both go into the Draw block, which the draws that follow find
 * written as long as the scope does not change. The draw goes into the pass that {@link UiFrame#drawPass()} gives. Nothing is drawn, with
 * one warning, when the device cannot make the program; there is no fallback to the facade (its program is gone). The depth test of
 * the old draws is gone with the facade's flags: ewol never draws with depth. Render thread only.
 */
public final class UiImages {
	private static final Logger LOGGER = LoggerFactory.getLogger(UiImages.class);
	private static final Uri VERTEX = new Uri("DATA", "textured3DNative.vert", "ewol");
	private static final Uri FRAGMENT = new Uri("DATA", "textured3DNative.frag", "ewol");
	/** The positions (location 0), the texture coordinates (location 1) and the colours (location 3) of {@link UiVertices}. */
	static final VertexLayout LAYOUT = new VertexLayout(
			List.of(new VertexBinding(UiVertices.POSITIONS, 3 * Float.BYTES, false),
					new VertexBinding(UiVertices.TEXTURE_COORDINATES, 2 * Float.BYTES, false),
					new VertexBinding(UiVertices.COLORS, 4 * Float.BYTES, false)),
			List.of(new VertexAttribute(0, UiVertices.POSITIONS, VertexFormat.FLOAT3, 0),
					new VertexAttribute(1, UiVertices.TEXTURE_COORDINATES, VertexFormat.FLOAT2, 0),
					new VertexAttribute(3, UiVertices.COLORS, VertexFormat.FLOAT4, 0)));
	private static final UiImages INSTANCE = new UiImages();

	/** The device the objects below belong to, null before the first draw. */
	private RenderDevice device = null;
	/** The program cannot be drawn on {@link #device} (reported once). */
	private boolean unusable = false;
	private ShaderProgram program = null;
	private SetLayout textureSet = null;
	private int textureBinding = 0;
	private UniformData draw = null;
	private UniformData push = null;
	private UniformRef projectionRef = null;
	private UniformRef viewRef = null;
	private UniformRef transformRef = null;
	private UniformRef opacityRef = null;
	private Pipeline windowPipeline = null;
	private Pipeline offscreenPipeline = null;
	private final UiTextureSets sets = new UiTextureSets();
	private int drawn = 0;

	private UiImages() {
	}

	/**
	 * The drawer of the process (one device at a time: it follows the device of the frame).
	 * @return the drawer
	 */
	public static UiImages instance() {
		return UiImages.INSTANCE;
	}

	/**
	 * Draw the triangles of a compositing with a texture into the pass of the current frame of ewol.
	 * @param vertices the vertices of the compositing: positions, texture coordinates and colours, as the last update sent them
	 * @param texture the texture of the image, as the resource sent it (null: not sent yet, nothing is drawn)
	 * @param sampler how the texture is sampled (the {@code samplerDesc()} of its resource)
	 * @param transform the transformation of the compositing (its place in the widget)
	 * @param opacity the opacity of what is drawn (an overlay that fades in or out, 1 otherwise)
	 * @return true when the draw was recorded
	 */
	public boolean draw(final UiVertices vertices, final GpuTexture texture, final SamplerDesc sampler, final Matrix4f transform,
			final float opacity) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || texture == null || texture.isDestroyed() || vertices.count() <= 0) {
			return false;
		}
		return record(ui, ui.drawPass(), vertices, texture, sampler, transform, opacity, ui.clipProjection(), ui.camera());
	}

	/**
	 * Draw the triangles of a compositing with a texture, with a projection and a camera of its own, not the scope's: the same rule as
	 * the shapes' ({@link UiShapes#draw(UiVertices, Matrix4f, float, Matrix4f, Matrix4f)}): into the pass of another owner when one is open
	 * that nothing can interrupt (a 3D view that is drawing), else into the pass of the frame.
	 * @param vertices the vertices of the compositing
	 * @param texture the texture of the image, as the resource sent it (null: not sent yet, nothing is drawn)
	 * @param sampler how the texture is sampled
	 * @param transform the transformation of the compositing
	 * @param opacity the opacity of what is drawn
	 * @param projection the projection, in [-1, 1] as the facade's (converted here to the depth range [0, 1])
	 * @param camera the camera matrix
	 * @return true when the draw was recorded
	 */
	public boolean draw(final UiVertices vertices, final GpuTexture texture, final SamplerDesc sampler, final Matrix4f transform,
			final float opacity, final Matrix4f projection, final Matrix4f camera) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || texture == null || texture.isDestroyed() || vertices.count() <= 0) {
			return false;
		}
		return record(ui, ui.anyPass(), vertices, texture, sampler, transform, opacity, ClipSpace.zeroToOne(projection), camera);
	}

	private boolean record(final UiFrame ui, final RenderPassEncoder pass, final UiVertices vertices, final GpuTexture texture,
			final SamplerDesc sampler, final Matrix4f transform, final float opacity, final Matrix4f clipProjection, final Matrix4f camera) {
		if (pass == null || !ready(ui.device())) {
			return false;
		}
		final Pipeline pipeline = pipeline(ui.isWindowTarget());
		if (!vertices.bind(pass, UiVertices.POSITIONS, UiVertices.TEXTURE_COORDINATES, UiVertices.COLORS)) {
			// nothing sent yet (the data was set but not flushed, or the update did not run): nothing to draw
			return false;
		}
		this.draw.set(this.projectionRef, clipProjection);
		this.draw.set(this.viewRef, camera);
		this.push.set(this.transformRef, transform);
		this.push.set(this.opacityRef, opacity);
		pass.setPipeline(pipeline);
		pass.bindSet(1, this.sets.get(this.device, this.textureSet, this.textureBinding, texture, sampler));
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
	 * The sets of textures, for the tests.
	 * @return the cache
	 */
	public UiTextureSets sets() {
		return this.sets;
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
			found = this.device.pipeline(new PipelineState(this.program, UiImages.LAYOUT, Topology.TRIANGLES, RasterState.DEFAULT,
					DepthState.OFF, blend), window ? "ewol.image" : "ewol.image.offscreen");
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
			this.program = current.loadProgram(UiImages.VERTEX, UiImages.FRAGMENT);
			final SetLayout drawSet = this.program.reflection().set(2);
			if (drawSet == null || !drawSet.hasRingBlock() || this.program.reflection().pushConstants() == null) {
				throw new RenderException(this.program.label(), "no Draw block (set 2) or no push constants: the program reads the matrices and the opacity there",
						"");
			}
			this.textureSet = this.program.reflection().set(1);
			BindingLayout texture = null;
			if (this.textureSet != null) {
				for (final BindingLayout binding : this.textureSet.bindings()) {
					if (binding.kind() == BindingKind.TEXTURE) {
						texture = binding;
					}
				}
			}
			if (texture == null) {
				throw new RenderException(this.program.label(), "no texture in set 1: the program samples the image there", "");
			}
			this.textureBinding = texture.binding();
			this.draw = UniformData.forBinding(2, drawSet.binding(0));
			this.push = UniformData.forPushConstants(this.program.reflection().pushConstants());
			this.projectionRef = this.program.uniform("in_matrixProjection");
			this.viewRef = this.program.uniform("in_matrixView");
			this.transformRef = this.program.uniform("in_matrixTransformation");
			this.opacityRef = this.program.uniform("in_opacity");
			this.device = current;
			this.unusable = false;
			UiImages.LOGGER.info("{}: the images of ewol are drawn through the render API", this.program.label());
			return true;
		} catch (final RuntimeException e) {
			UiImages.LOGGER.error("The images of ewol cannot be drawn through the render API (a build without the native shaders?), they are not drawn: {}",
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

	/** Give the program, its pipelines and its sets back to the device, forget the objects and the count of the draws. */
	public void release() {
		this.drawn = 0;
		this.sets.release();
		if (this.device != null && this.program != null && !this.program.isDestroyed()) {
			this.device.destroyLater(this.program);
		}
		this.device = null;
		this.program = null;
		this.textureSet = null;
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
