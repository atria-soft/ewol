package test.atriasoft.ewol.render;

import java.awt.image.BufferedImage;
import java.time.Duration;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.render.FrameCapture;

/**
 * A bitmap with transparent parts, drawn for real by OpenGL after widgets that draw text and boxes, then read back
 * from the picture of a frame and checked pixel by pixel. It opens a window: it runs only under a virtual X server
 * ({@link ImageRenderTest} starts it, with the software OpenGL of Mesa), never in a plain test. The exit status is 0
 * when every pixel is right and 1 when one is wrong or no picture could be taken.
 */
public final class ImageRender {
	private static final int WIDTH = 500;
	private static final int HEIGHT = 120;
	/** The frames drawn before the picture: the layout and the first drawings are settled. */
	private static final int WARMUP = 5;
	/** The side of a band of the bitmap, in pixels. */
	private static final int BAND = 24;
	/** The levels of 8 bits a pixel may be away from the color expected. */
	private static final int TOLERANCE = 6;

	private ImageRender() {}

	/** A bitmap of three bands: opaque red, blue at half transparency, and a transparent black as a PNG stores it. */
	static BufferedImage bands() {
		final BufferedImage image = new BufferedImage(3 * BAND, BAND, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < BAND; y++) {
			for (int x = 0; x < BAND; x++) {
				image.setRGB(x, y, 0xFFFF0000);
				image.setRGB(BAND + x, y, 0x800000FF);
				image.setRGB(2 * BAND + x, y, 0x00000000);
			}
		}
		return image;
	}

	private static final class CheckedWindow extends Window {
		private final Image image = new Image();
		private final Image first = new Image();
		private int frames = 0;

		CheckedWindow() {
			this.image.setSource(bands());
			this.image.minSize(3 * BAND, BAND);
			// the first image is drawn before any widget, the second after a button and a label (they switch the
			// blending off when they end): both must show the background through their transparent parts
			this.first.setSource(bands());
			this.first.minSize(3 * BAND, BAND);
			setContent(Row.of(this.first, Button.create("A button"), Label.create("A label"), this.image).gap(10));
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

		private static int level(final float value) {
			return Math.round(value * 255);
		}

		private boolean isRight(final Image image, final BufferedImage picture, final double scale, final int band, final String name, final Color expected) {
			final float x = image.getOrigin().x() + band * BAND + BAND / 2.0f;
			final float y = image.getOrigin().y() + image.getSize().y() / 2.0f;
			final int px = (int) Math.floor(x * scale);
			final int py = picture.getHeight() - 1 - (int) Math.floor(y * scale);
			final int argb = picture.getRGB(px, py);
			final int[] got = { (argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF };
			final int[] want = { level(expected.r()), level(expected.g()), level(expected.b()) };
			boolean right = true;
			for (int i = 0; i < 3; i++) {
				right &= Math.abs(got[i] - want[i]) <= TOLERANCE;
			}
			if (!right) {
				System.out.println("WRONG " + name + " at (" + px + ", " + py + "): got " + got[0] + "," + got[1] + "," + got[2]
						+ ", expected " + want[0] + "," + want[1] + "," + want[2]);
			}
			return right;
		}

		private void check(final BufferedImage picture) {
			int status = 1;
			try {
				final Color background = getStyle().color("background", getStyleState(), Color.GRAY);
				// the picture has the pixels of the window, whatever the scale of the screen
				final double scale = picture.getWidth() / (double) getSize().x();
				final float alpha = 128 / 255.0f;
				final Color half = new Color(background.r() * (1 - alpha), background.g() * (1 - alpha), background.b() * (1 - alpha) + alpha);
				boolean right = isRight(this.image, picture, scale, 0, "the opaque band", Color.RED);
				right &= isRight(this.image, picture, scale, 1, "the half transparent band", half);
				right &= isRight(this.image, picture, scale, 2, "the transparent band (the background shows)", background);
				right &= isRight(this.first, picture, scale, 0, "before the widgets: the opaque band", Color.RED);
				right &= isRight(this.first, picture, scale, 1, "before the widgets: the half transparent band", half);
				right &= isRight(this.first, picture, scale, 2, "before the widgets: the transparent band (the background shows)", background);
				System.out.println(right ? "every pixel is right" : "some pixels are wrong");
				status = right ? 0 : 1;
			} catch (final RuntimeException ex) {
				System.out.println("WRONG the picture could not be checked: " + ex);
			}
			Ewol.getContext().exit(status);
		}
	}

	public static void main(final String[] args) {
		Ewol.init();
		final int code = Ewol.run(new String[0], context -> {
			context.setSize(new Vector2f(WIDTH, HEIGHT));
			context.show(new CheckedWindow());
		});
		// a window with a screen may run its loop on its own thread and returns 0 at once: the check ends the program through
		// the exit of the context (the status of the process)
		if (code != 0) {
			System.exit(code);
		}
	}
}
