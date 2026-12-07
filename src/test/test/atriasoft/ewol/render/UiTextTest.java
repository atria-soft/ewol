package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.TextEffects;
import org.atriasoft.ewol.render.ClipSpace;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.render.UiImages;
import org.atriasoft.ewol.render.UiShapes;
import org.atriasoft.ewol.render.UiText;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.render.BlendState;
import org.atriasoft.gale.render.ColorAttachment;
import org.atriasoft.gale.render.CompareFunc;
import org.atriasoft.gale.render.CullMode;
import org.atriasoft.gale.render.DepthState;
import org.atriasoft.gale.render.Filter;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.LoadOp;
import org.atriasoft.gale.render.PipelineState;
import org.atriasoft.gale.render.RenderApi;
import org.atriasoft.gale.render.RenderPassDesc;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.ResourceSet;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.TextureView;
import org.atriasoft.gale.render.Topology;
import org.atriasoft.gale.render.ShaderProgram;
import org.atriasoft.gale.render.UniformData;
import org.atriasoft.gale.render.UniformRef;
import org.atriasoft.gale.render.VertexFormat;
import org.atriasoft.gale.render.nil.NullDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The texts of ewol through the render API (lot R4.2e), on the null device of gale: what a {@link CompositingText} records into the pass
 * of the window or of an off-screen target, with and without effects, under a perspective ({@code drawMatrix}, the editors), the
 * pipelines, the set of the atlas of the font and its renewal when the atlas grows, the data kept from one frame to the next. They need the
 * native programs of ewol, which the build of the module makes ({@code textNative}, {@code textEffectNative}).
 */
class UiTextTest {
	private static final int WIDTH = 100;
	private static final int HEIGHT = 80;
	private static final Color BACKGROUND = new Color(0.2f, 0.3f, 0.4f, 1.0f);
	private static final String FONT = "FreeSherif";
	private final NullDevice device = new NullDevice();
	private RenderApi previousApi;
	private GpuTexture side;

	/** A text showing its vertices and its font. */
	private static final class Probe extends CompositingText {
		Probe(final int size) {
			super(UiTextTest.FONT, size);
		}

		UiVertices vertices() {
			return this.vertices;
		}

		ResourceTexturedFont atlas() {
			return this.font;
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.previousApi = FacadeMode.set(RenderApi.NONE);
		this.device.setWindowSize(WIDTH, HEIGHT);
		Gale.getContext().setRenderDevice(this.device);
		this.side = this.device.createTexture(new TextureDesc("side", TextureKind.TEXTURE_2D, TextureFormat.RGBA8, 32, 32, 1, 1, 1,
				EnumSet.of(TextureUsage.COLOR_TARGET, TextureUsage.TRANSFER_SRC, TextureUsage.TRANSFER_DST)));
		release();
	}

	@AfterEach
	void tearDown() {
		Gale.getContext().setRenderDevice(null);
		release();
		FacadeMode.set(this.previousApi);
	}

	private static void release() {
		UiText.instance().release();
		UiImages.instance().release();
		UiShapes.instance().release();
	}

	private static void update() {
		Gale.getContext().getResourcesManager().updateContext();
	}

	/** The scope of a widget: its viewport, its projection and its camera. */
	private static void scope(final int x, final int y, final int width, final int height) {
		UiFrame.viewport(x, y, width, height);
		UiFrame.projection(Matrix4f.createMatrixOrtho(-width / 2.0f, width / 2.0f, -height / 2.0f, height / 2.0f, -500, 500));
		UiFrame.camera(Matrix4f.createMatrixTranslate(new Vector2f(-width / 2.0f, -height / 2.0f)));
	}

	private RenderPassEncoder foreignPass(final Frame frame) {
		return frame.encoder().beginPass(new RenderPassDesc("foreign",
				List.of(new ColorAttachment(TextureView.of(this.side), LoadOp.CLEAR, StoreOp.STORE, Color.BLACK, null)), null, null));
	}

	private static Probe text(final String content) {
		final Probe text = new Probe(14);
		text.setColor(Color.WHITE);
		text.setPos(new Vector2f(2, 30));
		text.print(content);
		text.flush();
		sendAtlas(text);
		return text;
	}

	/** The fonts are shared between the tests and kept by the manager: the atlas is sent to the device of this test. */
	private static void sendAtlas(final Probe text) {
		text.atlas().flush();
		update();
	}

	private static Probe textWithEffects(final String content) {
		final Probe text = new Probe(14);
		text.setTextEffects(new TextEffects(List.of(new TextEffects.Shadow(1.0f, 1.0f, 2.0f, Color.BLACK), new TextEffects.Shadow(2.0f, 2.0f, 0.0f, Color.GRAY)),
				new TextEffects.Stroke(1.0f, Color.RED)));
		text.setColor(Color.WHITE);
		text.setPos(new Vector2f(2, 30));
		text.print(content);
		text.flush();
		sendAtlas(text);
		return text;
	}

	@Test
	void aFlushedTextIsOneDrawInTheWindowPassWithTheSetOfItsAtlas() {
		final Probe text = text("Hello world");
		assertNotNull(text.atlas().getTexture(), "the atlas was sent");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(10, 10, 60, 40);
			text.draw();
			text.draw();
			ui.end();
		}
		assertEquals(2, this.device.drawCalls());
		assertEquals(1, this.device.passCount());
		assertEquals(6L * "Hello world".length() * 2, this.device.drawnVertexCount(), "six vertices a character, twice");
		assertEquals(1, UiText.instance().sets().builds(), "the same atlas and sampler: one set for any number of draws");
		assertEquals(0, UiText.instance().effectSets().builds(), "and the program of the effects was not even loaded");
		assertNull(UiText.instance().effectProgram());
	}

	@Test
	void theWindowPipelineKeepsTheBlendOfTheWindowAndHasNoDepthNorCulling() {
		final Probe text = text("Blend");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(10, 10, 60, 40);
			text.draw();
			ui.end();
		}
		final PipelineState state = UiText.instance().pipelineState(false, false, false);
		assertNotNull(state);
		assertEquals(UiShapes.WINDOW_BLEND, state.blend());
		assertEquals(DepthState.OFF, state.depth());
		assertEquals(CullMode.NONE, state.raster().cull());
		assertEquals(Topology.TRIANGLES, state.topology());
		assertEquals(3, state.vertexLayout().attributes().size(), "positions, texture coordinates and colours");
		assertEquals(VertexFormat.FLOAT2, state.vertexLayout().attributes().get(1).format());
		assertNull(UiText.instance().pipelineState(false, true, false), "none was made for another target");
		assertNull(UiText.instance().pipelineState(false, false, true));
		assertSame(state.program(), UiText.instance().program());
	}

	@Test
	void anOffscreenTargetKeepsAlphaAndTheWindowPassIsLeftAlone() {
		final Probe text = text("Veil");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			try (RenderPassEncoder offscreen = foreignPass(frame)) {
				ui.into(offscreen, new org.atriasoft.gale.render.PixelRect(0, 0, 32, 32), () -> {
					scope(0, 0, 32, 32);
					text.draw();
				});
			}
			ui.end();
		}
		assertEquals(2, this.device.passCount(), "the window segment and the off-screen pass");
		assertEquals(1, this.device.drawCalls());
		assertEquals(BlendState.ALPHA, UiText.instance().pipelineState(false, true, false).blend());
		assertNull(UiText.instance().pipelineState(false, false, false));
	}

	@Test
	void aTextWithTheScopeIsSkippedInAPassOfAnotherOwnerAndOneUnderAPerspectiveLandsInItWithItsDepthPipeline() {
		final Probe text = text("Label");
		final Matrix4f perspective = Matrix4f.createMatrixPerspective((float) Math.toRadians(60), 1.25f, 0.1f, 100.0f);
		final Matrix4f camera = Matrix4f.createMatrixTranslate(new Vector2f(0, -1));
		final Matrix4f model = Matrix4f.createMatrixScale(0.03f, 0.03f, 0.03f);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
				final long skipped = UiFrame.skippedDrawCount();
				text.draw();
				assertEquals(0, this.device.drawCalls(), "the scope of the widget is not the view's: skipped, not thrown");
				assertEquals(skipped + 1, UiFrame.skippedDrawCount());
				text.drawMatrix(perspective, camera, model, true);
				assertEquals(1, this.device.drawCalls());
				assertEquals(1, ui.segments(), "the view's pass took the draw");
			}
			ui.end();
		}
		final PipelineState depth = UiText.instance().pipelineState(false, false, true);
		assertNotNull(depth, "the text of a 3D view has its own pipeline, with the depth test");
		assertEquals(new DepthState(true, true, CompareFunc.LESS), depth.depth());
		assertEquals(UiShapes.WINDOW_BLEND, depth.blend());
		final UiText texts = UiText.instance();
		final UniformData expected = UniformData.forBinding(2, texts.program().reflection().set(2).binding(0));
		expected.set(texts.program().uniform("in_matrixProjection"), ClipSpace.zeroToOne(perspective));
		expected.set(texts.program().uniform("in_matrixView"), camera);
		assertEquals(-1, expected.data().mismatch(texts.drawData().data()));
		final UniformData push = UniformData.forPushConstants(texts.program().reflection().pushConstants());
		push.set(texts.program().uniform("in_matrixTransformation"), model);
		push.set(texts.program().uniform("in_opacity"), 1.0f);
		assertEquals(-1, push.data().mismatch(texts.pushData().data()));
	}

	@Test
	void aTextUnderAPerspectiveWithoutDepthUsesThePipelineWithoutIt() {
		final Probe text = text("Flat");
		final Matrix4f perspective = Matrix4f.createMatrixPerspective((float) Math.toRadians(60), 1.25f, 0.1f, 100.0f);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.drawMatrix(perspective, Matrix4f.IDENTITY, Matrix4f.IDENTITY, false);
			text.drawMatrix(perspective, Matrix4f.IDENTITY, Matrix4f.IDENTITY, true);
			ui.end();
		}
		assertEquals(2, this.device.drawCalls());
		assertEquals(DepthState.OFF, UiText.instance().pipelineState(false, false, false).depth());
		assertTrue(UiText.instance().pipelineState(false, false, true).depth().test());
	}

	@Test
	void aTextAfterAForeignPassReopensTheWindowSegment() {
		final Probe text = text("Again");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.draw();
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
			}
			text.draw();
			assertEquals(2, ui.segments(), "a ported compositing reopens the window pass, with load, by itself");
			ui.end();
		}
		assertEquals(3, this.device.passCount());
		assertEquals(2, this.device.drawCalls());
	}

	@Test
	void theSamplerIsTheOneOfTheFontLinearAndClamped() {
		final Probe text = text("Sampler");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.draw();
			ui.end();
		}
		assertEquals(Filter.LINEAR, text.atlas().samplerDesc().magFilter());
		assertEquals(1, UiText.instance().sets().size());
		final ResourceSet set = UiText.instance().sets().kept().get(0);
		assertFalse(set.isDestroyed());
	}

	@Test
	void aTextWithEffectsDrawsOnePassForEachShadowThenTheOutlineThenTheTextThroughTheEffectProgram() {
		final Probe text = textWithEffects("Glow");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.draw();
			ui.end();
		}
		assertEquals(4, this.device.drawCalls(), "two shadows, the outline, the text");
		assertEquals(4, text.getDrawPassCount());
		assertEquals(1, this.device.passCount());
		final UiText texts = UiText.instance();
		assertNotNull(texts.effectProgram());
		assertNull(texts.program(), "the plain program was not needed");
		assertEquals(1, texts.effectSets().builds(), "one set of the atlas for the four passes");
		assertEquals(0, texts.sets().builds());
		// the block of the last pass: the text itself (kind 0), no offset, no outline
		final UniformData draw = texts.effectDrawData();
		final ShaderProgram program = texts.effectProgram();
		assertNotNull(draw);
		final UniformRef kind = program.uniform("u_kind");
		assertEquals(0, draw.data().get(java.lang.foreign.ValueLayout.JAVA_INT, kind.offset()), "the last pass is the text itself");
		assertTrue(draw.version() >= 4, "a block of parameters for each pass: " + draw.version());
		assertNotNull(texts.pipelineState(true, false, false));
		assertEquals(UiShapes.WINDOW_BLEND, texts.pipelineState(true, false, false).blend());
	}

	@Test
	void aShadowAndAnOutlineWithoutAColourTakeTheColourOfTheText() {
		// text-shadow: 0 0 2px and -webkit-text-stroke: 2px give no colour (ThemeTextTest): the colour of the text, as the legacy code did
		final Probe text = new Probe(14);
		text.setTextEffects(new TextEffects(List.of(new TextEffects.Shadow(0.0f, 0.0f, 2.0f, null)), new TextEffects.Stroke(2.0f, null)));
		text.setColor(Color.WHITE);
		text.setPos(new Vector2f(2, 30));
		text.print("Glow");
		text.flush();
		sendAtlas(text);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.draw();
			ui.end();
		}
		assertEquals(3, this.device.drawCalls(), "the shadow, the outline and the text, no exception");
	}

	@Test
	void theAtlasThatGrowsMakesAnotherTextureAndAnotherSetAndTheOldOnesGoBack() {
		final Probe text = text("Growing");
		final ResourceTexturedFont atlas = text.atlas();
		final GpuTexture before = atlas.getTexture();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.draw();
			ui.end();
		}
		final ResourceSet first = UiText.instance().sets().kept().get(0);
		assertEquals(1, UiText.instance().sets().builds());
		// glyphs out of the first atlas, until its height doubles
		final int height = atlas.getOpenGlSize().y();
		for (int code = 0x100; code < 0x500 && atlas.getOpenGlSize().y() == height; code++) {
			atlas.getGlyph((char) code, FontMode.REGULAR);
		}
		assertTrue(atlas.getOpenGlSize().y() > height, "the atlas grew: " + atlas.getOpenGlSize());
		update();
		final GpuTexture after = atlas.getTexture();
		assertNotSame(before, after, "another texture, the resource makes it again");
		assertTrue(before.isDestroyed() || this.device.pendingDestroyCount() > 0, "the old one goes back to the device");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			text.clear();
			text.setColor(Color.WHITE);
			text.setPos(new Vector2f(2, 30));
			text.print("Growing");
			text.flush();
			update();
			text.draw();
			ui.end();
		}
		assertEquals(2, UiText.instance().sets().builds(), "a set for the new texture");
		assertTrue(UiText.instance().sets().kept().stream().noneMatch(set -> set == first && set.isDestroyed()),
				"no kept set is a destroyed one");
		// the next frame finds the new set and the old texture's set is given back at the next miss or the next frame
		for (int iii = 0; iii < 3; iii++) {
			try (Frame frame = this.device.beginFrame()) {
				final UiFrame ui = UiFrame.begin(frame, this.device);
				UiFrame.clearWindow(BACKGROUND);
				scope(0, 0, 100, 80);
				text.draw();
				ui.end();
			}
		}
		assertEquals(2, UiText.instance().sets().builds(), "nothing is made again once the new set exists");
		assertTrue(UiText.instance().sets().kept().stream().anyMatch(set -> !set.isDestroyed()), "a live set");
	}

	@Test
	void aTextThatDoesNotChangeSendsNothingAndAnEmptyOneIsNotDrawn() {
		final Probe text = text("Still");
		final long sent = this.device.uploadedBytes();
		for (int frameIndex = 0; frameIndex < 3; frameIndex++) {
			try (Frame frame = this.device.beginFrame()) {
				final UiFrame ui = UiFrame.begin(frame, this.device);
				UiFrame.clearWindow(BACKGROUND);
				scope(0, 0, 100, 80);
				// a widget that rebuilds its text at every frame, with the same content
				text.clear();
				text.setColor(Color.WHITE);
				text.setPos(new Vector2f(2, 30));
				text.print("Still");
				text.flush();
				update();
				text.draw();
				ui.end();
			}
		}
		assertEquals(sent, this.device.uploadedBytes(), "the same text three times: not a byte sent");
		assertEquals(3, this.device.drawCalls());
		final Probe empty = text("");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			empty.draw();
			ui.end();
		}
		assertEquals(3, this.device.drawCalls(), "no glyph, no draw");
	}

	@Test
	void nothingIsDrawnWithoutAFrameADeviceOrAReleasedText() {
		final Probe text = text("None");
		text.draw();
		assertEquals(0, this.device.drawCalls(), "no frame: nothing to draw into");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, null);
			UiFrame.clearWindow(BACKGROUND);
			text.draw();
			ui.end();
		}
		assertEquals(0, this.device.drawCalls(), "no render device given to the frame");
		text.release();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			text.draw();
			ui.end();
		}
		assertEquals(0, this.device.drawCalls(), "released: nothing");
	}
}
