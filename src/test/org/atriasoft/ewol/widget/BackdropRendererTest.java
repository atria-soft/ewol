package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.gale.render.PixelData;
import org.atriasoft.gale.render.ReadbackTicket;
import org.junit.jupiter.api.Test;

/** The readback of the blurred window that comes back late (Vulkan) and the ways it never comes. */
class BackdropRendererTest {
	/** A readback that is never ready: the frame that made it was not submitted. */
	private static final class Dropped implements ReadbackTicket {
		@Override
		public boolean isReady() {
			return false;
		}

		@Override
		public PixelData await() {
			throw new IllegalStateException("readback of a frame that was never submitted");
		}
	}

	@Test
	void aReadbackThatNeverComesIsGivenUpAfterSomeFrames() {
		final BackdropRenderer.Gpu renderer = new BackdropRenderer.Gpu();
		renderer.watch(new Dropped(), 8.0f);
		for (int frame = 0; frame < BackdropRenderer.LATE_POLLS - 1; frame++) {
			assertNull(renderer.poll());
			assertTrue(renderer.isPending(), "still waited for at frame " + frame);
		}
		assertNull(renderer.poll());
		assertFalse(renderer.isPending(), "given up: the window does not ask for a frame at each turn until the pop-up closes");
		assertNull(renderer.poll());
	}

	@Test
	void aWaitingReadbackIsNeverGivenToTheNextCaptureWhenItEndsEarly() {
		final BackdropRenderer.Gpu renderer = new BackdropRenderer.Gpu();
		renderer.watch(new Dropped(), 8.0f);
		assertTrue(renderer.isPending());
		// no render device in this test: the capture returns at once, as it does when a window is too small or the frame is missing
		assertNull(renderer.capture(500, 400, 8.0f, Color.BLACK, () -> {}));
		assertFalse(renderer.isPending(), "the readback of the earlier capture is forgotten, so that a pop-up never gets the image of another");
		assertNull(renderer.poll());
	}

	@Test
	void aSmallWindowCaptureForgetsTheWaitingReadbackToo() {
		final BackdropRenderer.Gpu renderer = new BackdropRenderer.Gpu();
		renderer.watch(new Dropped(), 8.0f);
		assertNull(renderer.capture(2, 2, 8.0f, Color.BLACK, () -> {}));
		assertFalse(renderer.isPending());
	}
}
