package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.render.ClipSpace;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.render.UiShapes;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.render.BlendState;
import org.atriasoft.gale.render.ColorAttachment;
import org.atriasoft.gale.render.CullMode;
import org.atriasoft.gale.render.DepthState;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.LoadOp;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.render.PipelineState;
import org.atriasoft.gale.render.RenderApi;
import org.atriasoft.gale.render.RenderPassDesc;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.Topology;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.TextureView;
import org.atriasoft.gale.render.UniformData;
import org.atriasoft.gale.render.nil.NullDevice;
import org.junit.jupiter.api.AfterEach;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The shapes of ewol through the render API (lot R4.2c), on the null device of gale: what a {@link CompositingGC} records into the pass of
 * the window or of an off-screen target, the blend of each, the block of the scope, the data kept from one frame to the next. They need the
 * native programs of ewol, which the build of the module makes ({@code color3Native}).
 */
class UiShapesTest {
	private static final int WIDTH = 100;
	private static final int HEIGHT = 80;
	private static final Color BACKGROUND = new Color(0.2f, 0.3f, 0.4f, 1.0f);
	private final NullDevice device = new NullDevice();
	private RenderApi previousApi;
	private GpuTexture side;

	/** A layer showing its vertices. */
	private static final class Painter extends CompositingGC {
		UiVertices vertices() {
			return this.vertices;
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
		UiShapes.instance().release();
	}

	@AfterEach
	void tearDown() {
		Gale.getContext().setRenderDevice(null);
		UiShapes.instance().release();
		FacadeMode.set(this.previousApi);
	}

	/** A painter with a rectangle, flushed and sent to the device. */
	private Painter painter() {
		final Painter painter = new Painter();
		painter.setPaintFillColor(Color.RED);
		painter.addRectangle(Vector2f.ZERO, new Vector2f(40, 30));
		painter.flush();
		update();
		return painter;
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

	@Test
	void aFlushedShapeIsOneDrawInTheWindowPass() {
		final Painter painter = painter();
		final int vertices = painter.vertices().sentCount();
		assertTrue(vertices >= 6, "a rectangle is at least two triangles");
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(10, 10, 60, 40);
			painter.draw();
			ui.end();
		}
		assertEquals(1, this.device.passCount(), "the draw goes into the first segment, no pass of its own");
		assertEquals(1, this.device.drawCalls());
		assertEquals(vertices, this.device.drawnVertexCount());
		assertEquals(1, UiShapes.instance().drawCount());
		assertEquals(1, this.device.pipelineCount());
	}

	@Test
	void theWindowPipelineIsAlphaOnTheColourAndOneOnTheAlphaAndHasNoDepthNorCulling() {
		final Painter painter = painter();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			painter.draw();
			ui.end();
		}
		final PipelineState state = UiShapes.instance().pipelineState(true);
		assertNotNull(state);
		assertEquals(Topology.TRIANGLES, state.topology());
		assertEquals(CullMode.NONE, state.raster().cull());
		assertEquals(DepthState.OFF, state.depth());
		assertEquals(UiShapes.WINDOW_BLEND, state.blend());
		assertEquals(BlendState.ALPHA.srcColor(), state.blend().srcColor());
		assertEquals(BlendState.ALPHA.dstColor(), state.blend().dstColor());
		assertEquals(org.atriasoft.gale.render.BlendFactor.ONE, state.blend().srcAlpha());
		assertEquals(org.atriasoft.gale.render.BlendFactor.ONE_MINUS_SRC_ALPHA, state.blend().dstAlpha());
		assertNull(UiShapes.instance().pipelineState(false), "no off-screen draw, no off-screen pipeline");
	}

	@Test
	void anOffscreenTargetKeepsAlphaAndTheWindowPassIsLeftAlone() {
		final Painter painter = painter();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			try (RenderPassEncoder pass = foreignPass(frame)) {
				assertEquals(1, ui.interruptions());
				ui.into(pass, new PixelRect(0, 0, 32, 32), () -> {
					scope(0, 0, 32, 32);
					assertEquals(new PixelRect(0, 0, 32, 32), ui.scissor());
					painter.draw();
				});
			}
			assertEquals(1, ui.segments(), "the draw did not reopen the window pass");
			ui.end();
		}
		assertEquals(2, this.device.passCount(), "the window segment and the off-screen pass");
		assertEquals(1, this.device.drawCalls());
		assertEquals(BlendState.ALPHA, UiShapes.instance().pipelineState(false).blend());
		assertNull(UiShapes.instance().pipelineState(true));
	}

	@Test
	void aShapeAfterAForeignPassReopensTheWindowSegment() {
		final Painter painter = painter();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			painter.draw();
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
			}
			assertEquals(1, ui.segments());
			painter.draw();
			assertEquals(2, ui.segments(), "a ported compositing reopens the window pass, with load, by itself");
			assertTrue(ui.isPassOpen());
			assertEquals(new PixelRect(0, 0, 100, 80), ui.passViewport(), "with the viewport of the scope");
			ui.end();
		}
		assertEquals(3, this.device.passCount());
		assertEquals(2, this.device.drawCalls());
	}

	@Test
	void aShapeWithTheScopeOfAWidgetIsSkippedWhileAPassOfAnotherOwnerIsOpen() {
		final Painter painter = painter();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
				// gale refuses a pass inside a pass: nothing is opened, nothing is thrown, nothing is drawn with a scope that is not the view's
				scope(10, 10, 60, 40);
				painter.draw();
				assertEquals(1, ui.segments());
				assertNull(ui.drawPass());
			}
			painter.draw();
			assertEquals(2, ui.segments(), "the next draw after the view reopens the window segment, with load");
			ui.end();
		}
		assertEquals(1, this.device.drawCalls(), "only the one after the view");
	}

	@Test
	void aShapeWithItsOwnMatricesIsDrawnIntoThePassOfTheViewThatIsOpen() {
		final Painter painter = painter();
		final Matrix4f perspective = Matrix4f.createMatrixPerspective((float) Math.toRadians(60), 1.25f, 0.1f, 100.0f);
		final Matrix4f camera = Matrix4f.createMatrixTranslate(new Vector2f(0, -1));
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				painter.draw(perspective, camera);
				assertEquals(1, ui.segments(), "the view's pass took the draw: the window segment was not reopened");
				assertEquals(1, this.device.drawCalls());
			}
			ui.end();
		}
		assertEquals(2, this.device.passCount(), "the window segment and the view's pass, nothing else");
		final UiShapes shapes = UiShapes.instance();
		final UniformData expectedDraw = UniformData.forBinding(2, shapes.program().reflection().set(2).binding(0));
		expectedDraw.set(shapes.program().uniform("in_matrixProjection"), ClipSpace.zeroToOne(perspective));
		expectedDraw.set(shapes.program().uniform("in_matrixView"), camera);
		assertEquals(-1, expectedDraw.data().mismatch(shapes.drawData().data()), "the Draw block is the projection of the view in [0, 1] then its camera");
	}

	@Test
	void aShapeWithItsOwnMatricesInTheWindowPassUsesThemInsteadOfTheScope() {
		final Painter painter = painter();
		final Matrix4f projection = Matrix4f.createMatrixOrtho(-10, 10, -10, 10, -500, 500);
		final Matrix4f camera = Matrix4f.createMatrixTranslate(new Vector2f(1, 2));
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(10, 10, 60, 40);
			painter.draw(projection, camera);
			assertEquals(1, ui.segments());
			ui.end();
		}
		assertEquals(1, this.device.drawCalls());
		final UiShapes shapes = UiShapes.instance();
		final UniformData expectedDraw = UniformData.forBinding(2, shapes.program().reflection().set(2).binding(0));
		expectedDraw.set(shapes.program().uniform("in_matrixProjection"), ClipSpace.zeroToOne(projection));
		expectedDraw.set(shapes.program().uniform("in_matrixView"), camera);
		assertEquals(-1, expectedDraw.data().mismatch(shapes.drawData().data()));
	}

	@Test
	void theDrawBlockHoldsTheProjectionInZeroToOneAndTheCameraOfTheScope() {
		final Painter painter = painter();
		final Matrix4f projection = Matrix4f.createMatrixOrtho(-30, 30, -20, 20, -500, 500);
		final Matrix4f camera = Matrix4f.createMatrixTranslate(new Vector2f(-30, -20));
		final Matrix4f transform = Matrix4f.createMatrixTranslate(new Vector2f(3, 4));
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10, 10, 60, 40);
			UiFrame.projection(projection);
			UiFrame.camera(camera);
			painter.setMatrix(transform);
			painter.draw();
			ui.end();
		}
		final UiShapes shapes = UiShapes.instance();
		final UniformData expectedDraw = UniformData.forBinding(2, shapes.program().reflection().set(2).binding(0));
		expectedDraw.set(shapes.program().uniform("in_matrixProjection"), ClipSpace.zeroToOne(projection));
		expectedDraw.set(shapes.program().uniform("in_matrixView"), camera);
		assertEquals(-1, expectedDraw.data().mismatch(shapes.drawData().data()), "the Draw block is P in [0, 1] then V");
		final UniformData expectedPush = UniformData.forPushConstants(shapes.program().reflection().pushConstants());
		expectedPush.set(shapes.program().uniform("in_matrixTransformation"), transform);
		expectedPush.set(shapes.program().uniform("in_opacity"), 1.0f);
		assertEquals(-1, expectedPush.data().mismatch(shapes.pushData().data()), "the push constants are T then the opacity");
	}

	@Test
	void aSecondDrawInTheSameScopeFindsTheBlockWritten() {
		final Painter painter = painter();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(10, 10, 60, 40);
			painter.draw();
			final long version = UiShapes.instance().drawData().version();
			painter.draw();
			assertEquals(version, UiShapes.instance().drawData().version(), "the same scope writes the same values: no new copy in the ring");
			scope(20, 20, 30, 30);
			painter.draw();
			assertTrue(UiShapes.instance().drawData().version() > version, "another scope, another block");
			ui.end();
		}
		assertEquals(3, this.device.drawCalls());
	}

	@Test
	void anInterfaceThatDoesNotChangeSendsNothingAndOneThatGrowsMakesABiggerBuffer() {
		final Painter painter = painter();
		final UiVertices vertices = painter.vertices();
		assertEquals(2, vertices.bufferCount(), "the positions and the colours");
		final long sent = this.device.uploadedBytes();
		for (int frameIndex = 0; frameIndex < 3; frameIndex++) {
			try (Frame frame = this.device.beginFrame()) {
				final UiFrame ui = UiFrame.begin(frame, this.device);
				UiFrame.clearWindow(BACKGROUND);
				scope(0, 0, 100, 80);
				update();
				painter.draw();
				ui.end();
			}
		}
		assertEquals(sent, this.device.uploadedBytes(), "three frames of an interface that does not move: not a byte sent");
		assertEquals(3, this.device.drawCalls());
		// the same widget regenerates with less: written in place, the buffers stay
		painter.clear();
		painter.setPaintFillColor(Color.BLUE);
		painter.addRectangle(Vector2f.ZERO, new Vector2f(5, 5));
		painter.flush();
		update();
		assertEquals(2, vertices.bufferCount());
		assertEquals(4, vertices.uploadCount());
		// with much more: the buffers are made again, the old ones go back to the device
		painter.clear();
		for (int iii = 0; iii < 40; iii++) {
			painter.addRectangle(new Vector2f(iii, 0), new Vector2f(3, 3));
		}
		painter.flush();
		update();
		assertEquals(4, vertices.bufferCount());
		assertTrue(vertices.sentCount() > 6 * 20);
	}

	@Test
	void aCompositingFlushedAgainWithTheSameValuesIsNotUploadedAgainButOneThatChangedIs() {
		final Painter painter = painter();
		final UiVertices vertices = painter.vertices();
		final int uploads = vertices.uploadCount();
		final long sent = this.device.uploadedBytes();
		// a widget that rebuilds its compositing at every frame, with the same content: gale updates the resources twice around a frame,
		// and what the second one sends counts for the next frame: writing the buffer again would be refused
		for (int iii = 0; iii < 3; iii++) {
			painter.flush();
			update();
		}
		assertEquals(uploads, vertices.uploadCount(), "the same values, no upload");
		assertEquals(sent, this.device.uploadedBytes());
		assertTrue(vertices.sentCount() > 0, "and it is still drawn");
		try (Frame frame = this.device.beginFrame()) {
			// the next frame: the buffer may be written again
			assertNotNull(frame);
		}
		painter.clear();
		painter.setPaintFillColor(Color.BLUE);
		painter.addRectangle(Vector2f.ZERO, new Vector2f(5, 5));
		painter.flush();
		update();
		assertTrue(vertices.uploadCount() > uploads, "other values are sent");
	}

	@Test
	void anAnimatedCompositingFlushedTwiceInAFrameWithOtherValuesIsSentAtTheNextUpdate() {
		final Painter painter = painter();
		final UiVertices vertices = painter.vertices();
		final int before = vertices.sentCount();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			// the update that precedes the draws writes the buffers (the first flush), a second flush with other values in the same frame
			// would write them again: gale refuses, the resource waits for the next update
			painter.clear();
			painter.setPaintFillColor(Color.GREEN);
			painter.addRectangle(Vector2f.ZERO, new Vector2f(6, 6));
			painter.flush();
			update();
			painter.draw();
			painter.clear();
			painter.setPaintFillColor(Color.BLUE);
			painter.addRectangle(Vector2f.ZERO, new Vector2f(5, 5));
			painter.addRectangle(new Vector2f(10, 0), new Vector2f(5, 5));
			painter.flush();
			update();
			assertEquals(before, vertices.sentCount(), "the draws of the frame keep what the buffers hold");
			ui.end();
		}
		// the update after the frame sends them, nothing was thrown
		update();
		assertEquals(painter.vertices().count(), vertices.sentCount());
		assertTrue(vertices.sentCount() > before);
	}

	@Test
	void aBufferDrawnInTheFrameIsWrittenAtTheNextUpdate() {
		final Painter painter = painter();
		final UiVertices vertices = painter.vertices();
		final int before = vertices.sentCount();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			painter.draw();
			// a DYNAMIC buffer is not written after a draw has read it in the same frame: the upload waits
			painter.clear();
			painter.setPaintFillColor(Color.BLUE);
			painter.addRectangle(Vector2f.ZERO, new Vector2f(5, 5));
			painter.addRectangle(new Vector2f(10, 0), new Vector2f(5, 5));
			painter.flush();
			assertFalse(vertices.updateContext(), "asked again at the next update");
			assertEquals(before, vertices.sentCount(), "nothing was sent");
			ui.end();
		}
		// the next frame sends it: the streams that did not get there were still marked changed
		update();
		assertEquals(painter.vertices().count(), vertices.sentCount());
		assertTrue(vertices.sentCount() > before);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			painter.draw();
			ui.end();
		}
		assertEquals(vertices.sentCount(), this.device.drawnVertexCount() - before, "the second draw has the new vertices");
	}

	@Test
	void nothingIsDrawnWithoutAFrameADeviceOrAnEmptyShape() {
		final Painter painter = painter();
		// no frame: a widget drawn alone
		painter.draw();
		// a frame without a device
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			painter.draw();
			ui.end();
		}
		// before the window is cleared
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			painter.draw();
			assertEquals(0, ui.segments(), "a draw never opens the first segment: it is the clear that does");
			// nothing registered
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			final Painter empty = new Painter();
			empty.draw();
			ui.end();
		}
		assertEquals(0, this.device.drawCalls());
	}

	@Test
	void aReleasedShapeDrawsNothing() {
		final Painter painter = painter();
		painter.release();
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame, this.device);
			UiFrame.clearWindow(BACKGROUND);
			scope(0, 0, 100, 80);
			painter.draw();
			ui.end();
		}
		assertEquals(0, this.device.drawCalls());
	}
}
