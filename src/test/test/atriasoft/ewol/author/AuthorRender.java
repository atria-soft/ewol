package test.atriasoft.ewol.author;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import javax.imageio.ImageIO;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.render.FrameCapture;

/**
 * The widgets of AuthorWidgets (an author widget that draws, its container, a replaced system drawing), drawn for real
 * by OpenGL in a window, then read back from the picture of a frame and checked pixel by pixel. It opens a window: run it
 * only through {@code tools/author-render.sh}, which gives it a virtual X server (Xvfb) and the software OpenGL of
 * Mesa; it is not a unit test (plain {@code mvn test} never runs it, and never opens a window).
 * <p>
 * It uses what an author outside ewol uses (the widgets) and gale's FrameCapture to read the frame; nothing of
 * org.atriasoft.ewol.internal. Exit status: 0 when every pixel is right, 1 when one is wrong or no picture could be
 * taken; a picture never asked is the timeout of the script.
 */
public final class AuthorRender {
	private static final int WIDTH = 600;
	private static final int HEIGHT = 200;
	/** The frames drawn before the picture: the layout and the first drawings are settled. */
	private static final int WARMUP = 5;

	private AuthorRender() {}

	/** The window of the check: asks the picture after a few frames, reads it, ends the program. */
	private static final class CheckedWindow extends Window {
		private final Path file;
		private final AuthorWidgets.Halves row = AuthorWidgets.row();
		private int frames = 0;

		CheckedWindow(final Path file) {
			this.file = file;
			setContent(this.row);
			// a window of an application draws when something changed: this one keeps drawing until the picture is taken
			every(Duration.ofMillis(50), this::requestRedrawTree);
		}

		@Override
		protected void onRegenerateDisplay() {
			super.onRegenerateDisplay();
			this.frames++;
			if (this.frames == WARMUP) {
				FrameCapture.request(this::check);
			}
		}

		/** Called on the GL thread at the end of the frame: the widgets are where this frame drew them. */
		private void check(final BufferedImage image) {
			int status = 1;
			try {
				if (this.file != null) {
					Files.createDirectories(this.file.toAbsolutePath().getParent());
					ImageIO.write(image, "png", this.file.toFile());
				}
				final AuthorWidgets.Swatch swatch = (AuthorWidgets.Swatch) this.row.getChildren().get(0);
				final AuthorWidgets.Frame frame = (AuthorWidgets.Frame) this.row.getChildren().get(1);
				final AuthorWidgets.Swatch inside = (AuthorWidgets.Swatch) frame.getContent();
				final AuthorWidgets.Scene scene = (AuthorWidgets.Scene) this.row.getChildren().get(2);
				final Color background = getStyle().color("background", getStyleState(), Color.GRAY);
				// the picture has the pixels of the window, whatever the scale of the screen
				final double scale = image.getWidth() / (double) getSize().x();
				System.out.println("picture " + image.getWidth() + "x" + image.getHeight() + ", window " + getSize() + ", scale " + scale);
				if (scene.viewOrigin == null) {
					System.out.println("WRONG the scene was never drawn");
				} else {
					final List<AuthorWidgets.Probe> probes = AuthorWidgets.probes(swatch, frame, inside, scene, background);
					final List<String> wrong = AuthorWidgets.check(image, scale, probes);
					for (final String line : wrong) {
						System.out.println("WRONG " + line);
					}
					System.out.println((probes.size() - wrong.size()) + " of " + probes.size() + " pixels are right");
					status = wrong.isEmpty() ? 0 : 1;
				}
			} catch (final IOException | RuntimeException ex) {
				System.out.println("WRONG the picture could not be checked: " + ex);
			}
			Ewol.getContext().exit(status);
		}
	}

	public static void main(final String[] args) {
		final Path file = args.length > 0 ? Path.of(args[0]) : null;
		Ewol.init();
		final int code = Ewol.run(new String[0], context -> {
			context.setSize(new Vector2f(WIDTH, HEIGHT));
			context.show(new CheckedWindow(file));
		});
		// a window with a screen may run its loop on its own thread and returns 0 at once: the check ends the program through
		// the exit of the context (the status of the process); a window that ran its loop here has returned its status
		if (code != 0) {
			System.exit(code);
		}
	}
}
