/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.render;

import java.util.Arrays;
import java.util.List;

import org.atriasoft.etk.Color;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The texts of ewol through gale's render API (lot R4.2e of gale/doc/RENDER_R4_EWOL.md): the triangles of the glyphs of the atlas of a
 * font, and the passes of the effects (shadows, outline) under them, which the facade's {@code text} and {@code textEffect} programs
 * drew until then. Two native programs, twins of the legacy ones: {@code textNative} (the text) and {@code textEffectNative} (one pass of
 * a text with effects: its parameters are in the Draw block of set 2, one block for each pass). Both read the projection (depth in
 * [0, 1], {@link ClipSpace}) and the view in the Draw block, the atlas and its sampler in set 1 (the {@code samplerDesc()} of the
 * resource of the font), the transformation of the compositing and the opacity as push constants; the vertices are the retained
 * buffers of the compositing ({@link UiVertices}: positions, texture coordinates, colours). The pipelines are made at the first draw
 * that asks for them (triangles, no culling):
 * <ul>
 * <li>{@code ewol.text}, {@code ewol.textEffect}: no depth, the blend of the window ({@link UiShapes#WINDOW_BLEND});</li>
 * <li>{@code ewol.text.offscreen}, {@code ewol.textEffect.offscreen}: the same with {@code ALPHA} on the alpha too, for an off-screen
 * target (the blurred veil);</li>
 * <li>{@code ewol.text.depth}, {@code ewol.textEffect.depth}: the blend of the window, with the depth test ({@code LEQUAL}) and no write
 * of the depth, for a text that stands in a 3D view ({@code CompositingText.drawMatrix}, the labels of the editors): the scene hides
 * it, it hides nothing drawn after it, and the quads of its glyphs, which overlap at the joins, do not hide one another.</li>
 * </ul>
 * The set of the atlas is made once for each (texture, sampler) ({@link UiTextureSets}); an atlas that grows is another texture (the
 * resource makes it again), so the set of the old one is given back at the next miss ({@code destroyLater}) and the draws that follow
 * find a new one. The draw goes into the pass that {@link UiFrame#drawPass()} gives, or, for the draws that bring their own matrices,
 * into the pass of another owner that is open ({@link UiFrame#anyPass()}). Nothing is drawn, with one warning, when the device cannot
 * make a program; there is no fallback to the facade (the legacy programs are gone). Render thread only.
 */
public final class UiText {
	private static final Logger LOGGER = LoggerFactory.getLogger(UiText.class);
	private static final UiText INSTANCE = new UiText();

	/** The ways a pipeline is made: the window, an off-screen target, the window with the depth test. */
	private enum Mode {
		WINDOW, OFFSCREEN, DEPTH
	}

	/** One pass of the effects of a text: the shadow, the outline or the text itself, and what moves it. */
	public record EffectPass(int kind, float offsetX, float offsetY, float dilate, float sigma, Color color) {
		/** The pass of the text, in its vertex colours. */
		public static final int TEXT = 0;
		/** The pass of the outline. */
		public static final int OUTLINE = 1;
		/** The pass of a shadow, blurred or not. */
		public static final int SHADOW = 2;
	}

	/** A native program and everything made from it on one device. */
	private static final class Drawer {
		private final String name;
		private final Uri vertex;
		private final Uri fragment;
		private RenderDevice device = null;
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
		private UniformRef offsetRef = null;
		private UniformRef kindRef = null;
		private UniformRef dilateRef = null;
		private UniformRef sigmaRef = null;
		private UniformRef reachRef = null;
		private UniformRef colorRef = null;
		private UniformRef clipRef = null;
		private final Pipeline[] pipelines = new Pipeline[Mode.values().length];
		private final UiTextureSets sets = new UiTextureSets();

		Drawer(final String name, final String vertex, final String fragment) {
			this.name = name;
			this.vertex = new Uri("DATA", vertex, "ewol");
			this.fragment = new Uri("DATA", fragment, "ewol");
		}

		/** The objects on {@code current}, made again when the device changed; false when the program cannot be drawn there. */
		boolean ready(final RenderDevice current, final boolean effects) {
			if (current == null) {
				return false;
			}
			if (this.device == current && (this.unusable || this.program != null && !this.program.isDestroyed())) {
				return !this.unusable;
			}
			release();
			try {
				this.program = current.loadProgram(this.vertex, this.fragment);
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
					throw new RenderException(this.program.label(), "no texture in set 1: the program samples the atlas there", "");
				}
				this.textureBinding = texture.binding();
				this.draw = UniformData.forBinding(2, drawSet.binding(0));
				this.push = UniformData.forPushConstants(this.program.reflection().pushConstants());
				this.projectionRef = this.program.uniform("in_matrixProjection");
				this.viewRef = this.program.uniform("in_matrixView");
				this.transformRef = this.program.uniform("in_matrixTransformation");
				this.opacityRef = this.program.uniform("in_opacity");
				if (effects) {
					this.offsetRef = this.program.uniform("u_offset");
					this.kindRef = this.program.uniform("u_kind");
					this.dilateRef = this.program.uniform("u_dilate");
					this.sigmaRef = this.program.uniform("u_sigma");
					this.reachRef = this.program.uniform("u_reach");
					this.colorRef = this.program.uniform("u_color");
					this.clipRef = this.program.uniform("u_clip");
				}
				this.device = current;
				this.unusable = false;
				UiText.LOGGER.info("{}: the texts of ewol are drawn through the render API", this.program.label());
				return true;
			} catch (final RuntimeException e) {
				UiText.LOGGER.error("The texts of ewol ({}) cannot be drawn through the render API (a build without the native shaders?), they are not drawn: {}",
						this.name, e.getMessage());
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

		Pipeline pipeline(final Mode mode) {
			Pipeline found = this.pipelines[mode.ordinal()];
			if (found == null) {
				final BlendState blend = mode == Mode.OFFSCREEN ? BlendState.ALPHA : UiShapes.WINDOW_BLEND;
				final DepthState depth = mode == Mode.DEPTH ? DepthState.LEQUAL_READ : DepthState.OFF;
				final String suffix = mode == Mode.WINDOW ? "" : mode == Mode.OFFSCREEN ? ".offscreen" : ".depth";
				found = this.device.pipeline(new PipelineState(this.program, UiImages.LAYOUT, Topology.TRIANGLES, RasterState.DEFAULT, depth, blend),
						this.name + suffix);
				this.pipelines[mode.ordinal()] = found;
			}
			return found;
		}

		/** Give the program, its pipelines and its sets back to the device, forget the objects. */
		void release() {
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
			this.offsetRef = null;
			this.kindRef = null;
			this.dilateRef = null;
			this.sigmaRef = null;
			this.reachRef = null;
			this.colorRef = null;
			this.clipRef = null;
			Arrays.fill(this.pipelines, null);
			this.unusable = false;
		}
	}

	private final Drawer text = new Drawer("ewol.text", "textNative.vert", "textNative.frag");
	private final Drawer effect = new Drawer("ewol.textEffect", "textEffectNative.vert", "textEffectNative.frag");
	private int drawn = 0;

	private UiText() {
	}

	/**
	 * The drawer of the process (one device at a time: it follows the device of the frame).
	 * @return the drawer
	 */
	public static UiText instance() {
		return UiText.INSTANCE;
	}

	/**
	 * Draw the glyphs of a compositing into the pass of the current frame of ewol, with the projection and the camera of the scope of the
	 * widget being drawn.
	 * @param vertices the vertices of the compositing: positions, texture coordinates and colours, as the last update sent them
	 * @param atlas the texture of the font, as the resource sent it (null: not sent yet, nothing is drawn)
	 * @param sampler how the atlas is sampled (the {@code samplerDesc()} of the resource of the font)
	 * @param transform the transformation of the compositing (its place in the widget)
	 * @param opacity the opacity of what is drawn (an overlay that fades in or out, 1 otherwise)
	 * @return true when the draw was recorded
	 */
	public boolean draw(final UiVertices vertices, final GpuTexture atlas, final SamplerDesc sampler, final Matrix4f transform, final float opacity) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || !drawable(vertices, atlas)) {
			return false;
		}
		return record(ui, ui.drawPass(), this.text, vertices, atlas, sampler, transform, opacity, ui.clipProjection(), ui.camera(), false, null, null,
				0);
	}

	/**
	 * Draw the glyphs with a projection and a camera of their own, not the scope's: a text that stands in a 3D view
	 * ({@code CompositingText.drawMatrix}, the labels of the editors). It goes into the pass of another owner when one is open that nothing
	 * can interrupt (the pass of the 3D view that is drawing, {@link UiFrame#anyPass()}), else into the pass of the frame.
	 * @param vertices the vertices of the compositing
	 * @param atlas the texture of the font, as the resource sent it (null: nothing is drawn)
	 * @param sampler how the atlas is sampled
	 * @param transform the transformation of the compositing
	 * @param opacity the opacity of what is drawn
	 * @param projection the projection, in [-1, 1] as the facade's (converted here to the depth range [0, 1])
	 * @param camera the camera matrix
	 * @param depth true to test the depth, with no write ({@code LEQUAL}): the pass must have a depth attachment; an off-screen target of the veil
	 *        has none and ignores it
	 * @return true when the draw was recorded
	 */
	public boolean draw(final UiVertices vertices, final GpuTexture atlas, final SamplerDesc sampler, final Matrix4f transform, final float opacity,
			final Matrix4f projection, final Matrix4f camera, final boolean depth) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || !drawable(vertices, atlas)) {
			return false;
		}
		return record(ui, ui.anyPass(), this.text, vertices, atlas, sampler, transform, opacity, ClipSpace.zeroToOne(projection), camera, depth, null,
				null, 0);
	}

	/**
	 * Draw the passes of the effects of a text (the shadows, the outline, then the text) into the pass of the current frame, with the
	 * projection and the camera of the scope of the widget being drawn: the same vertices once for each pass, one block of parameters each.
	 * @param vertices the vertices of the compositing
	 * @param atlas the texture of the font (null: nothing is drawn)
	 * @param sampler how the atlas is sampled
	 * @param transform the transformation of the compositing
	 * @param opacity the opacity of what is drawn
	 * @param reach the empty room around each glyph of the atlas, in texels: no sample goes farther
	 * @param clip x0, y0, x1, y1 of the clipping of the text, null for none
	 * @param passes the passes, in the order they are drawn
	 * @return true when the draws were recorded
	 */
	public boolean drawEffects(final UiVertices vertices, final GpuTexture atlas, final SamplerDesc sampler, final Matrix4f transform,
			final float opacity, final float reach, final float[] clip, final List<EffectPass> passes) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || !drawable(vertices, atlas)) {
			return false;
		}
		return record(ui, ui.drawPass(), this.effect, vertices, atlas, sampler, transform, opacity, ui.clipProjection(), ui.camera(), false, passes,
				clip, reach);
	}

	/**
	 * The passes of the effects with a projection and a camera of their own, as {@link #draw(UiVertices, GpuTexture, SamplerDesc, Matrix4f, float, Matrix4f, Matrix4f, boolean)}.
	 * @param vertices the vertices of the compositing
	 * @param atlas the texture of the font (null: nothing is drawn)
	 * @param sampler how the atlas is sampled
	 * @param transform the transformation of the compositing
	 * @param opacity the opacity of what is drawn
	 * @param reach the empty room around each glyph of the atlas, in texels
	 * @param clip x0, y0, x1, y1 of the clipping of the text, null for none
	 * @param passes the passes, in the order they are drawn
	 * @param projection the projection, in [-1, 1] as the facade's
	 * @param camera the camera matrix
	 * @param depth true to test the depth (no write)
	 * @return true when the draws were recorded
	 */
	public boolean drawEffects(final UiVertices vertices, final GpuTexture atlas, final SamplerDesc sampler, final Matrix4f transform,
			final float opacity, final float reach, final float[] clip, final List<EffectPass> passes, final Matrix4f projection, final Matrix4f camera,
			final boolean depth) {
		final UiFrame ui = UiFrame.current();
		if (ui == null || !drawable(vertices, atlas)) {
			return false;
		}
		return record(ui, ui.anyPass(), this.effect, vertices, atlas, sampler, transform, opacity, ClipSpace.zeroToOne(projection), camera, depth,
				passes, clip, reach);
	}

	private static boolean drawable(final UiVertices vertices, final GpuTexture atlas) {
		return atlas != null && !atlas.isDestroyed() && vertices.count() > 0;
	}

	@SuppressWarnings("java:S107")
	private boolean record(final UiFrame ui, final RenderPassEncoder pass, final Drawer drawer, final UiVertices vertices, final GpuTexture atlas,
			final SamplerDesc sampler, final Matrix4f transform, final float opacity, final Matrix4f clipProjection, final Matrix4f camera,
			final boolean depth, final List<EffectPass> passes, final float[] clip, final float reach) {
		final boolean effects = passes != null;
		if (pass == null || !drawer.ready(ui.device(), effects)) {
			return false;
		}
		// the depth test needs a depth attachment: the window has one, an off-screen target of the veil does not
		final Mode mode = !ui.isWindowTarget() ? Mode.OFFSCREEN : depth ? Mode.DEPTH : Mode.WINDOW;
		final Pipeline pipeline = drawer.pipeline(mode);
		if (!vertices.bind(pass, UiVertices.POSITIONS, UiVertices.TEXTURE_COORDINATES, UiVertices.COLORS)) {
			// nothing sent yet (the data was set but not flushed, or the update did not run): nothing to draw
			return false;
		}
		drawer.draw.set(drawer.projectionRef, clipProjection);
		drawer.draw.set(drawer.viewRef, camera);
		drawer.push.set(drawer.transformRef, transform);
		drawer.push.set(drawer.opacityRef, opacity);
		pass.setPipeline(pipeline);
		pass.bindSet(1, drawer.sets.get(drawer.device, drawer.textureSet, drawer.textureBinding, atlas, sampler));
		pass.pushConstants(drawer.push);
		if (!effects) {
			pass.setDrawUniforms(drawer.draw);
			pass.draw(vertices.sentCount(), 0);
			this.drawn++;
			return true;
		}
		drawer.draw.set(drawer.reachRef, reach);
		if (clip != null) {
			drawer.draw.set(drawer.clipRef, clip[0], clip[1], clip[2], clip[3]);
		} else {
			drawer.draw.set(drawer.clipRef, -1.0e9f, -1.0e9f, 1.0e9f, 1.0e9f);
		}
		for (final EffectPass effect : passes) {
			drawer.draw.set(drawer.kindRef, effect.kind());
			drawer.draw.set(drawer.offsetRef, effect.offsetX(), effect.offsetY());
			drawer.draw.set(drawer.dilateRef, effect.dilate());
			drawer.draw.set(drawer.sigmaRef, effect.sigma());
			drawer.draw.set(drawer.colorRef, effect.color());
			pass.setDrawUniforms(drawer.draw);
			pass.draw(vertices.sentCount(), 0);
			this.drawn++;
		}
		return true;
	}

	/**
	 * How many draws were recorded (one for each pass of an effect), for the tests and the probes.
	 * @return the count
	 */
	public int drawCount() {
		return this.drawn;
	}

	/**
	 * The program of the texts, for the tests.
	 * @return the program, null before the first draw or when it cannot be drawn
	 */
	public ShaderProgram program() {
		return this.text.program;
	}

	/**
	 * The program of the effects, for the tests.
	 * @return the program, null before the first draw of an effect or when it cannot be drawn
	 */
	public ShaderProgram effectProgram() {
		return this.effect.program;
	}

	/**
	 * The sets of the atlas of the texts, for the tests.
	 * @return the cache
	 */
	public UiTextureSets sets() {
		return this.text.sets;
	}

	/**
	 * The sets of the atlas of the passes of the effects, for the tests.
	 * @return the cache
	 */
	public UiTextureSets effectSets() {
		return this.effect.sets;
	}

	/**
	 * The push constants of the texts as the last draw wrote them (the transformation and the opacity), for the tests.
	 * @return the values, null before the first draw
	 */
	public UniformData pushData() {
		return this.text.push;
	}

	/**
	 * The Draw block of the texts as the last draw left it (the projection in [0, 1] and the view), for the tests.
	 * @return the block, null before the first draw
	 */
	public UniformData drawData() {
		return this.text.draw;
	}

	/**
	 * The Draw block of the effects as the last pass left it (the matrices and the parameters of the pass), for the tests.
	 * @return the block, null before the first draw of an effect
	 */
	public UniformData effectDrawData() {
		return this.effect.draw;
	}

	/**
	 * The state of a pipeline of the texts, for the tests.
	 * @param effects true for the program of the effects, false for the one of the texts
	 * @param offscreen true for an off-screen target
	 * @param depth true for the one with the depth test (the window)
	 * @return the state, null when no such pipeline was made
	 */
	public PipelineState pipelineState(final boolean effects, final boolean offscreen, final boolean depth) {
		final Drawer drawer = effects ? this.effect : this.text;
		final Pipeline found = drawer.pipelines[(offscreen ? Mode.OFFSCREEN : depth ? Mode.DEPTH : Mode.WINDOW).ordinal()];
		return found == null ? null : found.state();
	}

	/** Have the pipeline of the plain texts of the window made by another thread, when it is not there: see {@link UiFrame#preparePipelines()}. */
	void prepare(final RenderDevice current, final PassFormats window) {
		if (this.text.ready(current, false) && this.text.pipelines[Mode.WINDOW.ordinal()] == null) {
			current.prepare(this.text.pipeline(Mode.WINDOW), window);
		}
	}

	/** Give the programs, their pipelines and their sets back to the device, forget the objects and the count of the draws. */
	public void release() {
		this.drawn = 0;
		this.text.release();
		this.effect.release();
	}
}
