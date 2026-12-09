package sample.atriasoft.ewol.site;

import java.awt.image.BufferedImage;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.gale.render.FrameCapture;

/**
 * The bridge between the thread of the tool and the window: the widgets are touched on the UI thread only
 * ({@code Ewol.runLater}), and a picture is what gale draws at the end of a frame ({@code FrameCapture}).
 */
final class Ui {
	/** How long the UI thread may take for a task or a frame before the tool gives up. */
	private static final long TIMEOUT_SECONDS = 30;

	private Ui() {
	}

	/**
	 * Run a task on the UI thread, at the next frame, and wait for its result.
	 * @param task what to run
	 * @param <T> the type of its result
	 * @return what it returned
	 */
	static <T> T call(final Supplier<T> task) {
		final CompletableFuture<T> result = new CompletableFuture<>();
		Ewol.runLater(() -> {
			try {
				result.complete(task.get());
			} catch (final Throwable ex) {
				result.completeExceptionally(ex);
			}
		});
		return await(result, "a task of the UI thread");
	}

	/**
	 * Run a task on the UI thread and wait for its end.
	 * @param task what to run
	 */
	static void run(final Runnable task) {
		call(() -> {
			task.run();
			return Boolean.TRUE;
		});
	}

	/**
	 * Read the next frame the window draws.
	 * @return the picture, in the pixels of the window
	 */
	static BufferedImage capture() {
		final CompletableFuture<BufferedImage> result = new CompletableFuture<>();
		FrameCapture.request(result::complete);
		return await(result, "a frame of the window");
	}

	/**
	 * Let a number of frames pass, and read the last one.
	 * @param frames how many frames are drawn (at least one)
	 * @param gap the milliseconds between two of them
	 * @return the last picture
	 */
	static BufferedImage settle(final int frames, final long gap) {
		BufferedImage last = capture();
		for (int iii = 1; iii < frames; iii++) {
			sleep(gap);
			last = capture();
		}
		return last;
	}

	static void sleep(final long millis) {
		try {
			Thread.sleep(millis);
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted", ex);
		}
	}

	private static <T> T await(final CompletableFuture<T> future, final String what) {
		try {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted while waiting for " + what, ex);
		} catch (final TimeoutException ex) {
			throw new IllegalStateException("no answer from " + what + " after " + TIMEOUT_SECONDS + " s", ex);
		} catch (final ExecutionException ex) {
			throw new IllegalStateException(what + " failed: " + ex.getCause(), ex.getCause());
		}
	}
}
