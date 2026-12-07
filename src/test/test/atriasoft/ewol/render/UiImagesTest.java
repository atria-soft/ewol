package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import javax.imageio.ImageIO;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.compositing.CompositingTextured;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.render.ClipSpace;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.render.UiImages;
import org.atriasoft.ewol.render.UiShapes;
import org.atriasoft.ewol.resource.ResourceThemeImage;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.render.BindingKind;
import org.atriasoft.gale.render.BlendState;
import org.atriasoft.gale.render.ColorAttachment;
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
import org.atriasoft.gale.render.ResourceBinding;
import org.atriasoft.gale.render.SamplerDesc;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.TextureView;
import org.atriasoft.gale.render.Topology;
import org.atriasoft.gale.render.UniformData;
import org.atriasoft.gale.render.VertexFormat;
import org.atriasoft.gale.render.Wrap;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.render.nil.NullDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The images of ewol through the render API (lot R4.2d), on the null device of gale: what a {@link CompositingImage}, a
 * {@link CompositingIcons}, a {@link CompositingSVG} and a {@link CompositingTextured} record into the pass of the window or of an
 * off-screen target, the pipelines, the sets of textures and their samplers, the data kept from one frame to the next. They need the
 * native programs of ewol, which the build of the module makes ({@code textured3DNative}).
 */
class UiImagesTest {
	private static final int WIDTH = 100;
	private static final int HEIGHT = 80;
	private static final Color BACKGROUND = new Color(0.2f, 0.3f, 0.4f, 1.0f);
	private final NullDevice device = new NullDevice();
	private RenderApi previousApi;
	private GpuTexture side;
	private GpuTexture texture;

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
		this.texture = this.device.createTexture(new TextureDesc("sampled", TextureKind.TEXTURE_2D, TextureFormat.RGBA8, 8, 8, 1, 1, 1,
				EnumSet.of(TextureUsage.SAMPLED, TextureUsage.TRANSFER_DST)));
		UiImages.instance().release();
		UiShapes.instance().release();
	}

	@AfterEach
	void tearDown() {
		Gale.getContext().setRenderDevice(null);
		UiImages.instance().release();
		UiShapes.instance().release();
		FacadeMode.set(this.previousApi);
	}

	private static BufferedImage picture(final int width, final int height) {
		final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				image.setRGB(x, y, (x + y) % 3 == 0 ? 0x00000000 : 0xFF000000 | x * 20 << 16 | y * 20 << 8 | 0x40);
			}
		}
		return image;
	}

	/** A quad of two triangles, flushed and sent to the device, for the draws that bring their own matrices. */
	private UiVertices quad() {
		final UiVertices vertices = UiVertices.create("quad");
		vertices.set(UiVertices.POSITIONS, new float[] { 0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 0, 0, 1, 1, 0, 0, 1, 0 });
		vertices.set(UiVertices.TEXTURE_COORDINATES, new float[] { 0, 0, 1, 0, 1, 1, 0, 0, 1, 1, 0, 1 });
		final float[] white = new float[6 * 4];
		Arrays.fill(white, 1.0f);
		vertices.set(UiVertices.COLORS, white);
		vertices.setCount(6);
		vertices.flush();
		update();
		return vertices;
	}

	/** An image of {@code width} x {@code height} texels, flushed and sent to the device. */
	private CompositingImage image(final int width, final int height) {
		final CompositingImage image = new CompositingImage();
		image.setSource(picture(width, height));
		update();
		image.setPos(new Vector2f(2, 3));
		image.print(new Vector2f(40, 30));
		image.flush();
		update();
		return image;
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

	private void frame(final Runnable draws) {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(10, 10, 60, 40);
			draws.run();
			ui.end();
		}
	}

	@Test
	void aFlushedImageIsOneDrawInTheWindowPassWithItsTextureSet() {
		final CompositingImage image = image(8, 8);
		frame(image::draw);
		assertEquals(1, this.device.passCount(), "the draw goes into the first segment, no pass of its own");
		assertEquals(1, this.device.drawCalls());
		assertEquals(6, this.device.drawnVertexCount(), "a quad");
		assertEquals(1, UiImages.instance().drawCount());
		assertEquals(1, UiImages.instance().sets().builds());
		assertNull(UiShapes.instance().pipelineState(true), "no shape was drawn");
	}

	@Test
	void theWindowPipelineKeepsTheBlendOfTheWindowAndHasNoDepthNorCulling() {
		final CompositingImage image = image(8, 8);
		frame(image::draw);
		final PipelineState state = UiImages.instance().pipelineState(true);
		assertNotNull(state);
		assertEquals(Topology.TRIANGLES, state.topology());
		assertEquals(CullMode.NONE, state.raster().cull());
		assertEquals(DepthState.OFF, state.depth());
		assertEquals(UiShapes.WINDOW_BLEND, state.blend());
		assertEquals(3, state.vertexLayout().attributes().size(), "positions, texture coordinates, colours");
		assertEquals(1, state.vertexLayout().attributes().get(1).location());
		assertEquals(VertexFormat.FLOAT2, state.vertexLayout().attributes().get(1).format());
		assertEquals(3, state.vertexLayout().attributes().get(2).location());
		assertNull(UiImages.instance().pipelineState(false), "no off-screen draw, no off-screen pipeline");
	}

	@Test
	void anOffscreenTargetKeepsAlphaAndTheWindowPassIsLeftAlone() {
		final CompositingImage image = image(8, 8);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			try (RenderPassEncoder pass = foreignPass(frame)) {
				ui.into(pass, new PixelRect(0, 0, 32, 32), () -> {
					scope(0, 0, 32, 32);
					image.draw();
				});
			}
			assertEquals(1, ui.segments(), "the draw did not reopen the window pass");
			ui.end();
		}
		assertEquals(2, this.device.passCount(), "the window segment and the off-screen pass");
		assertEquals(1, this.device.drawCalls());
		assertEquals(BlendState.ALPHA, UiImages.instance().pipelineState(false).blend());
		assertNull(UiImages.instance().pipelineState(true));
	}

	@Test
	void anImageWithTheScopeIsSkippedWhileAPassOfAnotherOwnerIsOpenAndOneWithItsOwnMatricesLandsInIt() {
		final CompositingImage image = image(8, 8);
		final UiVertices quad = quad();
		final SamplerDesc sampler = SamplerDesc.LINEAR_CLAMP;
		final UiImages images = UiImages.instance();
		final Matrix4f perspective = Matrix4f.createMatrixPerspective((float) Math.toRadians(60), 1.25f, 0.1f, 100.0f);
		final Matrix4f camera = Matrix4f.createMatrixTranslate(new Vector2f(0, -1));
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
				final long skipped = UiFrame.skippedDrawCount();
				image.draw();
				assertEquals(0, this.device.drawCalls(), "the scope of the widget is not the view's: skipped, not thrown");
				assertEquals(skipped + 1, UiFrame.skippedDrawCount(), "and counted, the warning is given once for the process");
				image.draw();
				assertEquals(skipped + 2, UiFrame.skippedDrawCount());
				assertEquals(1, ui.segments());
				images.draw(quad, this.texture, sampler, Matrix4f.IDENTITY, 1.0f, perspective, camera);
				assertEquals(1, this.device.drawCalls());
				assertEquals(1, ui.segments(), "the view's pass took the draw");
			}
			ui.end();
		}
		assertEquals(2, this.device.passCount());
		final UniformData expectedDraw = UniformData.forBinding(2, images.program().reflection().set(2).binding(0));
		expectedDraw.set(images.program().uniform("in_matrixProjection"), ClipSpace.zeroToOne(perspective));
		expectedDraw.set(images.program().uniform("in_matrixView"), camera);
		assertEquals(-1, expectedDraw.data().mismatch(images.drawData().data()));
	}

	@Test
	void anImageAfterAForeignPassReopensTheWindowSegment() {
		final CompositingImage image = image(8, 8);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			image.draw();
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
			}
			image.draw();
			assertEquals(2, ui.segments(), "a ported compositing reopens the window pass, with load, by itself");
			ui.end();
		}
		assertEquals(3, this.device.passCount());
		assertEquals(2, this.device.drawCalls());
	}

	@Test
	void theSamplerIsTheOneOfTheResourceNearestAndRepeatedForAThemeImage(@TempDir final Path folder) throws IOException {
		final Path file = folder.resolve("tile.png");
		ImageIO.write(picture(16, 16), "png", file.toFile());
		final CompositingTextured box = new CompositingTextured();
		final ResourceThemeImage theme = box.setImage(new Uri("FILE", file.toString()), true, Wrap.REPEAT, Wrap.CLAMP_TO_EDGE);
		assertNotNull(theme, "the image of the theme is read");
		update();
		box.setPaintFillColor(Color.WHITE);
		box.addImageFill(Vector2f.ZERO, new Vector2f(40, 30), new org.atriasoft.etk.Insets(0, 0, 0, 0), new org.atriasoft.etk.BorderRadius(0), null,
				false, new float[] { 0, 30, 20, 20 }, 1.0f);
		box.flush();
		update();
		frame(box::draw);
		assertEquals(1, this.device.drawCalls());
		assertEquals(box.getVertices().size(), this.device.drawnVertexCount());
		final List<ResourceBinding> bindings = lastSetBindings();
		final ResourceBinding.Textures textures = (ResourceBinding.Textures) bindings.get(0);
		final SamplerDesc sampler = textures.sampler().desc();
		assertEquals(Filter.NEAREST, sampler.minFilter());
		assertEquals(Filter.NEAREST, sampler.magFilter());
		assertEquals(Wrap.REPEAT, sampler.wrapU());
		assertEquals(Wrap.CLAMP_TO_EDGE, sampler.wrapV());
		assertSame(theme.getTexture(), textures.textures().get(0), "the texture of the resource, sent");
		// the same sampler as the facade took from the resource
		assertEquals(theme.samplerDesc(), sampler);
	}

	/** The bindings of the only set the images made: the cache keeps it. */
	private List<ResourceBinding> lastSetBindings() {
		assertEquals(1, UiImages.instance().sets().size());
		return UiImages.instance().sets().kept().get(0).bindings();
	}

	@Test
	void aTextureThatIsNotSentYetIsNotDrawn() {
		final CompositingImage image = new CompositingImage();
		image.setSource(picture(8, 8));
		image.setPos(new Vector2f(2, 3));
		image.print(new Vector2f(40, 30));
		image.flush();
		// neither the texture nor the vertices were sent: the draw waits for the next update
		frame(image::draw);
		assertEquals(0, this.device.drawCalls());
		update();
		frame(image::draw);
		assertEquals(1, this.device.drawCalls());
	}

	@Test
	void theSetsAreMadeOnceForAnInterfaceThatShowsTheSameTexturesAndAgainWhenATextureIsMadeAgain() {
		final CompositingImage first = image(8, 8);
		final CompositingImage second = image(16, 16);
		for (int frameIndex = 0; frameIndex < 3; frameIndex++) {
			frame(() -> {
				first.draw();
				second.draw();
				first.draw();
			});
		}
		assertEquals(9, this.device.drawCalls());
		assertEquals(2, UiImages.instance().sets().builds(), "two textures, two sets, however many draws");
		// the image changes its size: the texture is made again, so is the set
		first.setSource(picture(12, 12));
		first.print(new Vector2f(10, 10));
		first.flush();
		update();
		frame(first::draw);
		assertEquals(3, UiImages.instance().sets().builds());
		assertTrue(UiImages.instance().sets().size() <= 3);
	}

	@Test
	void anInterfaceThatDoesNotChangeSendsNothing() {
		final CompositingImage image = image(8, 8);
		final long sent = this.device.uploadedBytes();
		for (int frameIndex = 0; frameIndex < 3; frameIndex++) {
			frame(() -> {
				update();
				image.draw();
			});
		}
		assertEquals(sent, this.device.uploadedBytes(), "three frames of an interface that does not move: not a byte sent");
		assertEquals(3, this.device.drawCalls());
	}

	@Test
	void theIconsAndTheSvgDrawThroughTheSameProgram() {
		final CompositingIcons icons = new CompositingIcons();
		icons.setAtlas(IconAtlas.get(18, List.of("home", "settings")));
		update();
		icons.print("home", new Vector2f(2, 2), Color.BLACK);
		icons.print("settings", new Vector2f(24, 2), Color.RED);
		icons.flush();
		final CompositingSVG svg = new CompositingSVG("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\"><rect width=\"16\" height=\"16\" fill=\"#336699\"/></svg>", 16);
		update();
		svg.setPos(new Vector2f(2, 30));
		svg.print(new Vector2f(16, 16));
		svg.flush();
		update();
		frame(() -> {
			icons.draw();
			svg.draw();
		});
		assertEquals(2, this.device.drawCalls());
		assertEquals(12 + 6, this.device.drawnVertexCount());
		assertEquals(2, UiImages.instance().sets().builds());
		assertEquals(1, this.device.pipelineCount(), "one pipeline for the window");
	}

	@Test
	void theDrawBlockHoldsTheProjectionInZeroToOneTheCameraOfTheScopeAndThePushConstantsTheTransformation() {
		final CompositingImage image = image(8, 8);
		final Matrix4f projection = Matrix4f.createMatrixOrtho(-30, 30, -20, 20, -500, 500);
		final Matrix4f camera = Matrix4f.createMatrixTranslate(new Vector2f(-30, -20));
		final Matrix4f transform = Matrix4f.createMatrixTranslate(new Vector2f(3, 4));
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10, 10, 60, 40);
			UiFrame.projection(projection);
			UiFrame.camera(camera);
			image.setMatrix(transform);
			image.draw();
			ui.end();
		}
		final UiImages images = UiImages.instance();
		final UniformData expectedDraw = UniformData.forBinding(2, images.program().reflection().set(2).binding(0));
		expectedDraw.set(images.program().uniform("in_matrixProjection"), ClipSpace.zeroToOne(projection));
		expectedDraw.set(images.program().uniform("in_matrixView"), camera);
		assertEquals(-1, expectedDraw.data().mismatch(images.drawData().data()), "the Draw block is P in [0, 1] then V");
		final UniformData expectedPush = UniformData.forPushConstants(images.program().reflection().pushConstants());
		expectedPush.set(images.program().uniform("in_matrixTransformation"), transform);
		expectedPush.set(images.program().uniform("in_opacity"), 1.0f);
		assertEquals(-1, expectedPush.data().mismatch(images.pushData().data()), "the push constants are T then the opacity");
		assertEquals(BindingKind.TEXTURE, images.program().reflection().set(1).bindings().get(0).kind());
	}

	@Test
	void nothingIsDrawnWithoutAFrameADeviceOrAReleasedLayer() {
		final CompositingImage image = image(8, 8);
		// no frame: a widget drawn alone
		image.draw();
		// a frame without a device
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			image.draw();
			ui.end();
		}
		image.release();
		frame(image::draw);
		assertEquals(0, this.device.drawCalls());
		assertFalse(UiImages.instance().drawCount() > 0);
	}
}
