package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.render.RenderApi;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The blurred window under the veil of a dialog: the {@code backdrop-blur} key, one capture per opening (none at
 * each frame), a new one when the window is resized, none for a blur of 0, and the plain veil without a backend.
 */
class DialogBackdropTest {
	private static final String NO_BLUR = "test-backdrop-none";

	/** A renderer that notes each capture and gives a small image, or none. */
	private static final class Recorder implements BackdropRenderer {
		final List<int[]> sizes = new ArrayList<>();
		final boolean image;
		int drawnUnder = 0;

		Recorder(final boolean image) {
			this.image = image;
		}

		@Override
		public BufferedImage capture(final int width, final int height, final float sigma, final Color clear,
				final Runnable drawUnder) {
			this.sizes.add(new int[] { width, height });
			drawUnder.run();
			this.drawnUnder++;
			return this.image ? new BufferedImage(Math.max(1, width / DOWNSAMPLE), Math.max(1, height / DOWNSAMPLE),
					BufferedImage.TYPE_INT_ARGB) : null;
		}

		@Override
		public void release() {}
	}

	/** A renderer whose capture is lost every time to a widget under the pop-up that throws. */
	private static final class Throwing implements BackdropRenderer {
		int captures = 0;

		@Override
		public BufferedImage capture(final int width, final int height, final float sigma, final Color clear, final Runnable drawUnder) {
			this.captures++;
			return null;
		}

		@Override
		public boolean widgetFailed() {
			return true;
		}

		@Override
		public void release() {}
	}

	/** A renderer whose pixels come back late (Vulkan: at the end of the frame): no image at the capture, the image at the poll after it. */
	private static final class Late implements BackdropRenderer {
		int captures = 0;
		int polls = 0;
		private boolean pending = false;
		private boolean ready = false;

		@Override
		public BufferedImage capture(final int width, final int height, final float sigma, final Color clear, final Runnable drawUnder) {
			this.captures++;
			drawUnder.run();
			this.pending = true;
			this.ready = false;
			return null;
		}

		@Override
		public boolean isPending() {
			return this.pending;
		}

		@Override
		public BufferedImage poll() {
			this.polls++;
			if (!this.pending) {
				return null;
			}
			if (!this.ready) {
				// the first poll is in the frame of the capture, the readback is not over
				this.ready = true;
				return null;
			}
			this.pending = false;
			return new BufferedImage(125, 100, BufferedImage.TYPE_INT_ARGB);
		}

		@Override
		public void release() {
			this.pending = false;
		}
	}

	/** The time of the backdrop, moved by hand. */
	private long now = 0;
	private static RenderApi previousApi;

	@BeforeAll
	static void drawWithoutOpenGl() {
		// the window is drawn without a screen: the facade calls nothing
		previousApi = FacadeMode.set(RenderApi.NONE);
	}

	@AfterAll
	static void restoreApi() {
		FacadeMode.set(previousApi);
	}

	@AfterEach
	void restore() {
		ThemeManager.removeStyle(NO_BLUR);
		ThemeManager.reset();
	}

	private static void draw(final HeadlessUi ui) {
		// as the context draws it: the matrix of the window set, then its layers
		ui.getWindow().sysDraw();
	}

	private HeadlessUi show(final Recorder recorder) {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		ui.getWindow().getBackdrop().setRenderer(recorder);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		return ui;
	}

	/** One frame, as the loop runs it: built, then drawn; the clock moves on by a second. */
	private void frame(final HeadlessUi ui) {
		ui.frame();
		draw(ui);
		this.now += 1000;
	}

	@Test
	void theKeyIsDeclaredAndTheVeilsBlur() {
		HeadlessUi.start();
		assertTrue(ThemeKeys.all().stream().anyMatch(key -> key.name().equals(Popup.BACKDROP_BLUR_KEY)));
		assertEquals(8.0f, ThemeManager.style("Dialog").number(Popup.BACKDROP_BLUR_KEY, StyleState.NORMAL, -1.0f));
		assertEquals(8.0f, ThemeManager.style("Drawer.veil").number(Popup.BACKDROP_BLUR_KEY, StyleState.NORMAL, -1.0f));
		// a plain pop-up is its own frame: no veil, no blur
		assertEquals(0.0f, Popup.create().backdropBlur());
		assertTrue(Dialog.create().backdropBlur() > 0.0f);
	}

	@Test
	void anOpenDialogIsCapturedOnce() {
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		for (int i = 0; i < 5; i++) {
			frame(ui);
		}
		assertEquals(1, recorder.sizes.size(), "one capture for the opening, not one per frame");
		assertEquals(1, recorder.drawnUnder);
		assertTrue(dialog.hasBackdrop());
		dialog.close();
		frame(ui);
		frame(ui);
		assertFalse(dialog.hasBackdrop(), "the image goes with the dialog");
		dialog.show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertEquals(2, recorder.sizes.size(), "opened again: captured again");
	}

	@Test
	void aCaptureWhosePixelsComeBackLateGivesItsImageInALaterFrame() {
		final Late renderer = new Late();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		ui.getWindow().getBackdrop().setRenderer(renderer);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		frame(ui);
		assertEquals(1, renderer.captures);
		assertFalse(dialog.hasBackdrop(), "the plain veil while the pixels are not back");
		for (int i = 0; i < 4; i++) {
			frame(ui);
		}
		assertTrue(dialog.hasBackdrop(), "the image taken once the pixels are back");
		assertEquals(1, renderer.captures, "one capture, the late image is not a reason to capture again");
		dialog.close();
		frame(ui);
		frame(ui);
		assertFalse(dialog.hasBackdrop(), "the image goes with the dialog");
	}

	@Test
	void aRecaptureWhosePixelsComeBackLateKeepsTheImageItHas() {
		final Late renderer = new Late();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		ui.getWindow().getBackdrop().setRenderer(renderer);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		for (int i = 0; i < 5; i++) {
			frame(ui);
		}
		assertTrue(dialog.hasBackdrop(), "the first image came");
		// the window is resized: captured again, the pixels late again
		ui.resize(600, 300);
		draw(ui);
		this.now += Backdrop.CONTENT_DELAY_MILLIS;
		for (int i = 0; i < 4; i++) {
			frame(ui);
			assertTrue(dialog.hasBackdrop(), "the image stays while the new one is on its way (frame " + i + ")");
		}
		assertEquals(2, renderer.captures, "the resize was captured again, once");
		assertFalse(dialog.backdropWaits(), "the new image replaced the old one over a texture already sent");
	}

	@Test
	void aPopupWhoseCaptureIsLostToAWidgetThatThrowsIsNotCapturedAgainWhileItLives() {
		final Throwing renderer = new Throwing();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		ui.getWindow().getBackdrop().setRenderer(renderer);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		for (int i = 0; i < 4; i++) {
			frame(ui);
		}
		assertEquals(1, renderer.captures, "one capture failed: the window is not drawn off screen again every few hundred milliseconds");
		ui.resize(600, 300);
		draw(ui);
		this.now += Backdrop.CONTENT_DELAY_MILLIS;
		frame(ui);
		frame(ui);
		assertEquals(1, renderer.captures, "not after a resize either");
		assertFalse(dialog.hasBackdrop(), "the veil stays plain");
		dialog.close();
		frame(ui);
		frame(ui);
		Dialog.create().title("Another").show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertEquals(2, renderer.captures, "another pop-up has its chance");
	}

	@Test
	void aPopupWhoseCaptureFailedHasItsChanceAgainWhenItIsShownAgain() {
		final Throwing renderer = new Throwing();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		ui.getWindow().getBackdrop().setRenderer(renderer);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		for (int i = 0; i < 3; i++) {
			frame(ui);
		}
		assertEquals(1, renderer.captures);
		dialog.close();
		for (int i = 0; i < 3; i++) {
			frame(ui);
		}
		dialog.show(ui.getWindow());
		for (int i = 0; i < 3; i++) {
			frame(ui);
		}
		assertEquals(2, renderer.captures, "the same pop-up shown again is captured again");
	}

	@Test
	void aLateImageOfAPopupThatClosedBeforeItCameIsDropped() {
		final Late renderer = new Late();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		ui.getWindow().getBackdrop().setRenderer(renderer);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		frame(ui);
		dialog.close();
		for (int i = 0; i < 4; i++) {
			frame(ui);
		}
		assertFalse(dialog.hasBackdrop());
	}

	@Test
	void aResizeCapturesAgain() {
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		Dialog.create().title("Blur").show(ui.getWindow());
		frame(ui);
		frame(ui);
		ui.resize(600, 300);
		draw(ui);
		assertEquals(1, recorder.sizes.size(), "not at once");
		this.now += Backdrop.CONTENT_DELAY_MILLIS;
		frame(ui);
		assertEquals(2, recorder.sizes.size(), "the size was stable for more than the delay");
		final Window window = ui.getWindow();
		assertArrayEquals(new int[] { (int) window.getSize().x(), (int) window.getSize().y() }, recorder.sizes.get(1));
	}

	@Test
	void aResizeInMotionIsCapturedOnceItIsStable() {
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertEquals(1, recorder.sizes.size());
		// the edge dragged: a new size each frame, a few milliseconds apart
		for (int i = 0; i < 6; i++) {
			this.now += 10;
			ui.resize(600 + 20 * i, 300);
			ui.frame();
			draw(ui);
		}
		assertEquals(1, recorder.sizes.size(), "no capture while the size moves");
		assertTrue(dialog.hasBackdrop(), "the last image stays");
		this.now += Backdrop.CONTENT_DELAY_MILLIS;
		ui.frame();
		draw(ui);
		assertEquals(2, recorder.sizes.size(), "one capture once the size is stable");
	}

	@Test
	void aRecaptureDoesNotFlashThePlainVeil() {
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertFalse(dialog.backdropWaits());
		ui.resize(600, 300);
		draw(ui);
		this.now += Backdrop.CONTENT_DELAY_MILLIS;
		frame(ui);
		assertEquals(2, recorder.sizes.size());
		assertFalse(dialog.backdropWaits(), "a texture is already there: drawn at once");
		assertTrue(dialog.hasBackdrop());
	}

	@Test
	void aBlurSetToZeroDropsTheImage() {
		ThemeManager.defineStyle(NO_BLUR, StyleDefinition.create().extend("Dialog").set(Popup.BACKDROP_BLUR_KEY, 0.0f));
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertTrue(dialog.hasBackdrop());
		dialog.setStyleName(NO_BLUR);
		frame(ui);
		frame(ui);
		assertFalse(dialog.hasBackdrop(), "the stale blurred image is dropped");
	}

	@Test
	void theWindowGoingAwayDropsTheImages() {
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertTrue(dialog.hasBackdrop());
		ui.getWindow().releaseBackdrop();
		assertFalse(dialog.hasBackdrop());
	}

	@Test
	void aChangeUnderTheDialogCapturesAgainAfterADelay() {
		final Recorder recorder = new Recorder(true);
		final Label under = Label.create("Under");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400).content(under)).frame();
		ui.getWindow().getBackdrop().setRenderer(recorder);
		ui.getWindow().getBackdrop().setClock(() -> this.now);
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		ui.frame();
		draw(ui);
		assertEquals(1, recorder.sizes.size());
		// changed at once: not before the delay
		this.now += Backdrop.CONTENT_DELAY_MILLIS / 2;
		under.setText("Changed");
		ui.frame();
		draw(ui);
		assertEquals(1, recorder.sizes.size(), "too soon after the last capture");
		this.now += Backdrop.CONTENT_DELAY_MILLIS;
		ui.frame();
		draw(ui);
		assertEquals(2, recorder.sizes.size(), "the change is captured once the delay is over");
		// nothing changed since: no more capture (the frames of the loop when nothing moves: no layout, HeadlessUi.frame
		// lays the window out again at each one)
		this.now += 10 * Backdrop.CONTENT_DELAY_MILLIS;
		idleFrame(ui);
		idleFrame(ui);
		assertEquals(2, recorder.sizes.size());
		// a change in the dialog itself is over the veil: no capture
		dialog.title("Other");
		this.now += 10 * Backdrop.CONTENT_DELAY_MILLIS;
		idleFrame(ui);
		assertEquals(2, recorder.sizes.size());
	}

	/** A frame of the loop without a layout: what asked for it is built again, then the window is drawn. */
	private static void idleFrame(final HeadlessUi ui) {
		ui.getWindow().systemRegenerateDisplay();
		draw(ui);
	}

	@Test
	void noBlurAsksNoCapture() {
		ThemeManager.defineStyle(NO_BLUR, StyleDefinition.create().extend("Dialog").set(Popup.BACKDROP_BLUR_KEY, 0.0f));
		final Recorder recorder = new Recorder(true);
		final HeadlessUi ui = show(recorder);
		final Dialog dialog = Dialog.create().title("Plain");
		dialog.setStyleName(NO_BLUR);
		dialog.show(ui.getWindow());
		frame(ui);
		frame(ui);
		assertEquals(0, recorder.sizes.size());
		assertFalse(dialog.hasBackdrop());
		// a plain pop-up has no veil to blur
		Popup.create().content(Label.create("Hi")).show(ui.getWindow());
		frame(ui);
		assertEquals(0, recorder.sizes.size());
	}

	@Test
	void withoutABackendTheVeilIsPlain() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Backdrop").size(500, 400)).frame();
		final Dialog dialog = Dialog.create().title("Blur");
		dialog.show(ui.getWindow());
		ui.frame();
		// the renderer of the window: no render device without a screen, the plain veil and no exception
		draw(ui);
		ui.frame();
		draw(ui);
		assertFalse(dialog.hasBackdrop());
		// on every backend, without a render device (no screen): the plain veil, nothing drawn
		final RenderApi api = FacadeMode.set(RenderApi.VULKAN);
		try {
			assertNull(BackdropRenderer.gpu().capture(500, 400, 8.0f, Color.WHITE, () -> {
				throw new AssertionError("nothing is drawn without a render device");
			}));
		} finally {
			FacadeMode.set(api);
		}
	}

	@Test
	void theBlurIsAGaussian() {
		final int[] uniform = new int[16 * 8];
		Arrays.fill(uniform, 0xFF336699);
		assertArrayEquals(uniform, BackdropBlur.gaussian(uniform, 16, 8, 2.0f), "a flat image stays flat");
		final int[] dot = new int[9 * 9];
		Arrays.fill(dot, 0xFF000000);
		dot[4 * 9 + 4] = 0xFFFFFFFF;
		assertArrayEquals(dot, BackdropBlur.gaussian(dot, 9, 9, 0.0f), "no blur: the same image");
		final int[] blurred = BackdropBlur.gaussian(dot, 9, 9, 1.0f);
		final int center = blurred[4 * 9 + 4] & 0xFF;
		assertTrue(center < 255 && center > 0, "the dot spreads");
		// the same on each side
		assertEquals(blurred[4 * 9 + 3], blurred[4 * 9 + 5]);
		assertEquals(blurred[3 * 9 + 4], blurred[5 * 9 + 4]);
		assertEquals(blurred[4 * 9 + 3], blurred[3 * 9 + 4]);
		assertTrue((blurred[4 * 9 + 3] & 0xFF) < center);
		// opaque
		for (final int pixel : blurred) {
			assertEquals(0xFF, pixel >>> 24);
		}
		float sum = 0.0f;
		for (final float weight : BackdropBlur.kernel(1.5f)) {
			sum += weight;
		}
		final float[] kernel = BackdropBlur.kernel(1.5f);
		assertEquals(1.0f, 2.0f * sum - kernel[0], 1.0e-5f, "the weights sum to 1");
	}
}
