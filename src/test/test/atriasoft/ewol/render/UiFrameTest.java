package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.render.ColorAttachment;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.LoadOp;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.render.RenderApi;
import org.atriasoft.gale.render.RenderPassDesc;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.TextureView;
import org.atriasoft.gale.render.nil.NullDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The window pass of ewol in segments and the scope of a widget (lot R4.2b), on the null device of gale: the first segment clears, a
 * foreign pass or a copy interrupts it by itself, the next scope reopens it with load, the scissor stays in the area, an empty viewport
 * never reaches gale.
 */
class UiFrameTest {
	private static final int WIDTH = 100;
	private static final int HEIGHT = 80;
	private static final Color BACKGROUND = new Color(0.2f, 0.3f, 0.4f, 1.0f);
	private final NullDevice device = new NullDevice();
	private RenderApi previousApi;
	private GpuTexture side;

	@BeforeEach
	void setUp() {
		// the facade only tracks under the null backend: the test reads it without an OpenGL context
		this.previousApi = FacadeMode.set(RenderApi.NONE);
		this.device.setWindowSize(WIDTH, HEIGHT);
		this.side = this.device.createTexture(new TextureDesc("side", TextureKind.TEXTURE_2D, TextureFormat.RGBA8, 32, 32, 1, 1, 1,
				EnumSet.of(TextureUsage.COLOR_TARGET, TextureUsage.TRANSFER_SRC, TextureUsage.TRANSFER_DST)));
	}

	@AfterEach
	void tearDown() {
		FacadeMode.set(this.previousApi);
	}

	/** A pass of another owner, on an off-screen texture. */
	private RenderPassEncoder foreignPass(final Frame frame) {
		return frame.encoder().beginPass(new RenderPassDesc("foreign",
				List.of(new ColorAttachment(TextureView.of(this.side), LoadOp.CLEAR, StoreOp.STORE, Color.BLACK, null)), null, null));
	}

	@Test
	void theFirstSegmentClearsAndEndsWithTheFrame() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			assertSame(ui, UiFrame.current());
			assertEquals(0, ui.segments());
			UiFrame.clearWindow(BACKGROUND);
			assertEquals(1, ui.segments());
			assertTrue(ui.isPassOpen());
			ui.end();
			assertFalse(ui.isPassOpen());
			assertNull(UiFrame.current());
		}
		assertEquals(1, this.device.passCount());
	}

	@Test
	void aForeignPassInterruptsTheWindowPassAndTheNextScopeReopensIt() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10, 10, 40, 30);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertFalse(ui.isPassOpen(), "the window pass was ended by the foreign pass");
				assertEquals(1, ui.interruptions());
				assertNotNull(foreign);
			}
			assertEquals(1, ui.segments(), "nothing reopens it before the next scope");
			UiFrame.viewport(20, 20, 10, 10);
			assertTrue(ui.isPassOpen());
			assertEquals(2, ui.segments());
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertEquals(2, ui.interruptions());
			}
			assertSame(ui.pass(), ui.pass(), "the pass() of a widget reopens it, once");
			assertEquals(3, ui.segments());
			ui.end();
		}
		assertEquals(5, this.device.passCount(), "three segments and two foreign passes");
	}

	@Test
	void passThrowsWhileAPassOfAnotherOwnerThatNothingCanInterruptIsOpen() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
				final IllegalStateException thrown = assertThrows(IllegalStateException.class, ui::pass);
				assertTrue(thrown.getMessage().contains("another owner"), thrown.getMessage());
				assertEquals(1, ui.segments(), "and the window segment was not reopened inside the pass");
			}
			assertNotNull(ui.pass(), "once the pass of the other owner is over, the window pass reopens");
			ui.end();
		}
	}

	@Test
	void theFrameNumberCountsTheFramesBegun() {
		final long before = UiFrame.frameNumber();
		try (Frame frame = this.device.beginFrame()) {
			UiFrame.begin(frame).end();
		}
		try (Frame frame = this.device.beginFrame()) {
			UiFrame.begin(frame).end();
		}
		assertEquals(before + 2, UiFrame.frameNumber());
	}

	/** The target of a veil, with a depth for the views, 64 x 48. */
	private UiFrame.Offscreen backdrop() {
		final GpuTexture color = this.device.createTexture(new TextureDesc("backdrop", TextureKind.TEXTURE_2D, TextureFormat.RGBA8, 64, 48, 1, 1, 1,
				EnumSet.of(TextureUsage.COLOR_TARGET, TextureUsage.TRANSFER_SRC)));
		final GpuTexture depth = this.device.createTexture(new TextureDesc("backdrop.depth", TextureKind.TEXTURE_2D, TextureFormat.DEPTH24, 64, 48, 1, 1,
				1, EnumSet.of(TextureUsage.DEPTH_TARGET)));
		return new UiFrame.Offscreen("ewol.backdrop", TextureView.of(color), TextureView.of(depth), 64, 48, BACKGROUND);
	}

	@Test
	void aViewDrawingInAnOffscreenTargetInterruptsItAndTheNextDrawReopensIt() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			final UiFrame.Offscreen backdrop = backdrop();
			final UiFrame.Target window = ui.target();
			assertEquals(WIDTH, window.width(), "outside the target the views draw in the window");
			ui.into(backdrop, () -> {
				assertEquals(1, ui.offscreenSegments(), "the first segment is open");
				assertFalse(ui.isWindowTarget());
				final UiFrame.Target target = ui.target();
				assertSame(backdrop.color(), target.color());
				assertSame(backdrop.viewDepth(), target.depth(), "the views get the depth of the target, the pass of ewol has none");
				assertEquals(64, target.width());
				final RenderPassEncoder first = ui.drawPass();
				assertNotNull(first);
				// the pass of a 3D view on the same target: refused for a pass nothing can interrupt, here it ends the segment
				try (RenderPassEncoder view = foreignPass(frame)) {
					assertNotNull(view);
					assertEquals(2, ui.interruptions(), "the window pass was interrupted by the target's pass, then the target's by the view");
					assertNull(ui.drawPass(), "a draw with the scope of a widget is skipped while a view draws");
					assertNotNull(ui.anyPass(), "a draw that brings its matrices goes into the pass of the view");
				}
				UiFrame.viewport(8, 8, 20, 20);
				assertNotNull(ui.drawPass(), "the view is over: the segment reopens");
				assertEquals(2, ui.offscreenSegments());
				assertEquals(new PixelRect(8, 8, 20, 20), ui.viewport());
			});
			assertTrue(ui.isWindowTarget());
			assertEquals(WIDTH, ui.target().width());
			ui.end();
		}
		// the window segment, the target's two segments and the view
		assertEquals(4, this.device.passCount());
	}

	@Test
	void anOffscreenTargetEndsItsPassWhenTheWorkThrowsAndGivesBackTheScopeAndTheMatrices() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(1, 2, 30, 20);
			final Matrix4f projection = Matrix4f.createMatrixScale(3.0f, 3.0f, 1.0f);
			UiFrame.projection(projection);
			assertThrows(IllegalStateException.class, () -> ui.into(backdrop(), () -> {
				UiFrame.push();
				UiFrame.projection(Matrix4f.createMatrixScale(9.0f, 9.0f, 1.0f));
				throw new IllegalStateException("a widget under the pop-up");
			}));
			assertSame(projection, ui.projection(), "the projection stack of the widget that was drawing is back");
			assertEquals(new PixelRect(1, 2, 30, 20), ui.viewport());
			// the pass of the target is closed: a pass of another owner can open
			try (RenderPassEncoder other = foreignPass(frame)) {
				assertNotNull(other);
			}
			ui.end();
		}
	}

	@Test
	void theRectangleOfTheWidgetIsGivenBackAfterItsDrawing() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			assertNull(ui.widgetRect());
			assertNull(UiFrame.widgetRect(10.7f, 20.2f, 100.9f, 50.5f));
			assertEquals(new PixelRect(10, 20, 100, 50), ui.widgetRect(), "truncated to whole pixels as the viewport is");
			final PixelRect outer = UiFrame.widgetRect(1, 2, 3, 4);
			assertEquals(new PixelRect(10, 20, 100, 50), outer);
			UiFrame.restoreWidgetRect(outer);
			assertEquals(new PixelRect(10, 20, 100, 50), ui.widgetRect());
			ui.end();
		}
	}

	@Test
	void theFirstSegmentOpensEvenWhenAForeignPassComesFirst() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertEquals(1, ui.interruptions());
			}
			ui.end();
		}
		assertEquals(2, this.device.passCount());
	}

	@Test
	void aCopyAndAReadbackInterruptToo() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			frame.encoder().readback(TextureView.of(this.side), new PixelRect(0, 0, 4, 4));
			assertEquals(1, ui.interruptions());
			UiFrame.viewport(0, 0, 10, 10);
			frame.encoder().copyTexture(TextureView.of(this.side), new PixelRect(0, 0, 4, 4), TextureView.of(this.side), 8, 8);
			assertEquals(2, ui.interruptions());
			ui.end();
		}
	}

	@Test
	void theScissorIsTheViewportInsideTheAreaOfThePass() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(-10, 10, 50, 200);
			assertEquals(new PixelRect(-10, 10, 50, 200), ui.viewport(), "the viewport is the clip of the widget, even outside");
			assertEquals(new PixelRect(0, 10, 40, 70), ui.scissor());
			UiFrame.viewport(60, 70, 100, 100);
			assertEquals(new PixelRect(60, 70, 40, 10), ui.scissor());
			UiFrame.viewport(500, 500, 30, 30);
			assertEquals(0, ui.scissor().width(), "an overlay far out of the window has nothing to show");
			ui.end();
		}
	}

	@Test
	void theViewportIsTruncatedToWholePixelsLikeTheFacadeDid() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10.9f, 5.5f, 20.9f, 7.2f);
			assertEquals(new PixelRect(10, 5, 20, 7), ui.viewport());
			ui.end();
		}
	}

	@Test
	void anEmptyViewportIsSkippedAndDrawsNothing() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			assertDoesNotThrow(() -> UiFrame.viewport(30, 30, 0, 20), "gale refuses an empty viewport: it never reaches the pass");
			assertDoesNotThrow(() -> UiFrame.viewport(30.0f, 30.0f, 0.4f, 20.0f), "an overlay that shrinks to nothing");
			assertEquals(0, ui.viewport().width());
			// the same after an interruption: the pass reopens, still without a viewport of 0
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
			}
			assertDoesNotThrow(() -> UiFrame.viewport(30, 30, 20, 0));
			assertTrue(ui.isPassOpen());
			ui.end();
		}
	}

	@Test
	void anEmptyViewportGivesThePassAnEmptyScissorSoNothingIsDrawnInTheViewportOfTheScopeBefore() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10, 10, 40, 30);
			assertEquals(new PixelRect(10, 10, 40, 30), ui.passViewport());
			assertEquals(new PixelRect(10, 10, 40, 30), ui.passScissor());
			UiFrame.viewport(30, 30, 0, 20);
			assertEquals(new PixelRect(10, 10, 40, 30), ui.passViewport(), "gale refuses an empty viewport: the pass keeps the one it has");
			assertEquals(0, ui.passScissor().width() * ui.passScissor().height(), "the scissor draws nothing in it");
			UiFrame.viewport(30, 30, 20, 0);
			assertEquals(0, ui.passScissor().width() * ui.passScissor().height());
			UiFrame.viewport(20, 20, 30, 30);
			assertEquals(new PixelRect(20, 20, 30, 30), ui.passViewport());
			assertEquals(new PixelRect(20, 20, 30, 30), ui.passScissor(), "the next scope gives its own scissor back");
			ui.end();
		}
	}

	@Test
	void aSegmentReopenedForAnEmptyViewportDoesNotKeepTheScissorOfTheScopeBefore() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10, 10, 40, 30);
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
				assertNull(ui.passScissor(), "no segment is open: nothing is posed");
			}
			UiFrame.viewport(30, 30, 0, 20);
			assertTrue(ui.isPassOpen(), "the empty scope reopens the segment");
			assertEquals(new PixelRect(0, 0, WIDTH, HEIGHT), ui.passViewport(), "a new pass has the whole area as viewport, an empty one is not posed");
			assertEquals(0, ui.passScissor().width() * ui.passScissor().height(), "and nothing of it can be drawn");
			// the same through pass(): the scope was empty when the segment reopened
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
			}
			ui.pass();
			assertEquals(0, ui.passScissor().width() * ui.passScissor().height());
			ui.end();
		}
	}

	@Test
	void theScopeNeverWritesTheFacade() {
		final org.atriasoft.gale.backend3d.PixelRect sentinel = new org.atriasoft.gale.backend3d.PixelRect(1, 2, 3, 4);
		final Matrix4f sentinelMatrix = Matrix4f.createMatrixScale(7.0f, 7.0f, 1.0f);
		OpenGL.lock();
		OpenGL.setViewPort(new Vector2i(1, 2), new Vector2i(3, 4));
		OpenGL.push();
		OpenGL.setMatrix(sentinelMatrix);
		OpenGL.setCameraMatrix(sentinelMatrix);
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.resetMatrices();
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(10, 12, 40, 30);
			UiFrame.push();
			UiFrame.projection(Matrix4f.createMatrixScale(2.0f, 2.0f, 1.0f));
			UiFrame.camera(Matrix4f.createMatrixScale(3.0f, 3.0f, 1.0f));
			try (RenderPassEncoder foreign = foreignPass(frame)) {
				assertNotNull(foreign);
			}
			assertNotNull(ui.pass(), "a pass reopened by pass()");
			UiFrame.viewport(20, 20, 10, 0);
			UiFrame.pop();
			ui.end();
		}
		try {
			assertEquals(sentinel, OpenGL.getViewport(), "the viewport of the facade is the one it was given, by the scope, a reopened pass or an interruption");
			assertSame(sentinelMatrix, OpenGL.getMatrix());
			assertSame(sentinelMatrix, OpenGL.getCameraMatrix());
		} finally {
			OpenGL.pop();
		}
	}

	@Test
	void theScopeHoldsItsMatricesAndGivesThemBack() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			UiFrame.resetMatrices();
			assertSame(Matrix4f.IDENTITY, ui.projection());
			final Matrix4f outer = Matrix4f.createMatrixScale(2.0f, 2.0f, 1.0f);
			final Matrix4f inner = Matrix4f.createMatrixScale(3.0f, 3.0f, 1.0f);
			UiFrame.push();
			UiFrame.projection(outer);
			UiFrame.camera(inner);
			assertSame(outer, ui.projection());
			assertSame(inner, ui.camera());
			UiFrame.push();
			UiFrame.projection(inner);
			assertSame(inner, ui.projection());
			UiFrame.pop();
			assertSame(outer, ui.projection(), "pop gives back the projection of the scope that pushed");
			UiFrame.pop();
			assertSame(Matrix4f.IDENTITY, ui.projection());
			assertSame(Matrix4f.IDENTITY, ui.camera(), "and resets the camera, as the facade's stack does");
			ui.end();
		}
	}

	@Test
	void withoutADeviceFrameNothingIsRecordedAndThePassIsRefused() {
		final UiFrame ui = UiFrame.begin(null);
		try {
			assertFalse(ui.isRecording());
			UiFrame.clearWindow(BACKGROUND);
			UiFrame.viewport(1, 2, 3, 4);
			assertEquals(0, ui.segments());
			assertThrows(IllegalStateException.class, ui::pass);
		} finally {
			ui.end();
		}
	}

	@Test
	void thePassOfAWidgetNeedsTheWindowToBeCleared() {
		try (Frame frame = this.device.beginFrame()) {
			final UiFrame ui = UiFrame.begin(frame);
			assertThrows(IllegalStateException.class, ui::pass, "the first segment clears: nothing opens before it");
			// a scope before the clear (the veil of a pop-up draws under its own pass) opens no segment
			UiFrame.viewport(0, 0, 10, 10);
			assertEquals(0, ui.segments());
			ui.end();
		}
		assertEquals(0, this.device.passCount());
	}

	@Test
	void aNewFrameEndsTheOneLeftOpenByAnException() {
		final UiFrame first;
		try (Frame frame = this.device.beginFrame()) {
			first = UiFrame.begin(frame);
			UiFrame.clearWindow(BACKGROUND);
			assertTrue(first.isPassOpen());
			first.end();
		}
		try (Frame frame = this.device.beginFrame()) {
			UiFrame.begin(frame);
			final UiFrame second = UiFrame.begin(frame);
			assertSame(second, UiFrame.current());
			second.end();
		}
	}
}
