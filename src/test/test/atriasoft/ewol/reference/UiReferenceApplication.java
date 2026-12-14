package test.atriasoft.ewol.reference;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import javax.imageio.ImageIO;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.render.FrameCapture;
import org.atriasoft.gale.resource.Resource;
import org.atriasoft.gale.resource.ResourceManager;

/**
 * Not a unit test: draws one scene of the reference images of ewol ({@link UiReferenceScenes}) for real, in a window of 960x540
 * pixels of OpenGL, takes the picture of the window twice (three frames apart) and writes it as a PNG when the two are the same,
 * to the pixel. It opens a window: it only runs through {@code tools/ui-reference.sh}, which gives it its own virtual X server
 * (Xvfb), the software OpenGL of Mesa and no session bus. Arguments: the scene, the PNG to write, then {@code --atlas=binary} and {@code --empty-backdrop}
 * or not. Ends with 0 when the picture is written, 1 when the two draws differ (the second is written beside, {@code .again.png})
 * or no picture could be taken.
 * <p>
 * {@code --atlas=binary} draws the same scene with the atlas of the fonts turned into a black and white one (a texel of a
 * glyph is fully covered as soon as it is covered at all): the pixels that differ from the normal picture are the edges of the
 * glyphs, which is how the script derives the mask of the text edges, from the render itself (see {@code tools/ui-reference.sh}).
 * {@code --empty-backdrop} (only for a scene whose pop-up blurs the window under its veil,
 * {@link UiReferenceScenes.Scene#blursBackdrop()}) draws it with an empty window under the veil: the mask is made from two such pictures
 * (normal atlas and binary atlas), so that the blurred text of the content, which is not an edge of a glyph, stays under the strict rule.
 */
public final class UiReferenceApplication {
	/** The width of the window, pixels. */
	static final int WIDTH = 960;
	/** The height of the window, pixels. */
	static final int HEIGHT = 540;
	/** The frames between the two pictures of a scene. */
	private static final int GAP = 3;

	private UiReferenceApplication() {}

	/** The window of a scene: counts the frames, acts on them, and takes the pictures. */
	private static final class SceneWindow extends Window {
		private final UiReferenceScenes.Scene scene;
		private final Path file;
		private final boolean binaryAtlas;
		private final boolean emptyBackdrop;
		private final Widget content;
		private int frames = 0;
		private BufferedImage first;

		SceneWindow(final UiReferenceScenes.Scene scene, final Path file, final boolean binaryAtlas, final boolean emptyBackdrop) {
			this.scene = scene;
			this.file = file;
			this.binaryAtlas = binaryAtlas;
			this.emptyBackdrop = emptyBackdrop;
			this.content = scene.content();
			setContent(this.content);
			// the window draws when something changed: this one keeps drawing until the pictures are taken
			every(Duration.ofMillis(50), this::requestRedrawTree);
		}

		@Override
		protected void onRegenerateDisplay() {
			this.frames++;
			if (this.emptyBackdrop && this.frames == 2) {
				// the window under the veil is empty (before the pop-up opens): the blur of the window carries no text into the picture
				this.content.setVisible(false);
			}
			this.scene.step(this, this.frames);
			super.onRegenerateDisplay();
			if (this.binaryAtlas) {
				binarizeAtlases();
			}
			if (this.frames == this.scene.captureFrame()) {
				FrameCapture.request(this::firstPicture);
			} else if (this.frames == this.scene.captureFrame() + GAP) {
				FrameCapture.request(this::secondPicture);
			}
		}

		private void firstPicture(final BufferedImage image) {
			this.first = image;
		}

		private void secondPicture(final BufferedImage image) {
			int status = 1;
			try {
				// the pictures are only reproducible on the software renderer of Mesa (llvmpipe): tools/ui-reference.sh reads this line
				System.out.println("ui-reference-run: GL_RENDERER=" + Gale.getContext().getRenderDevice().capabilities().deviceName());
				// the script reads this line: a scene that blurs the window under its veil has its mask made with an empty window
				System.out.println("ui-reference-run: BLURS_BACKDROP=" + this.scene.blursBackdrop());
				if (this.first == null) {
					System.out.println("FAIL the first picture was not taken");
				} else if (image.getWidth() != WIDTH || image.getHeight() != HEIGHT) {
					System.out.println("FAIL the picture is " + image.getWidth() + "x" + image.getHeight() + ", " + WIDTH + "x" + HEIGHT + " expected");
				} else {
					final int different = differing(this.first, image);
					write(image, this.file);
					if (different == 0) {
						System.out.println("ui-reference-run: PASS " + image.getWidth() + "x" + image.getHeight() + ", the two draws are the same");
						status = 0;
					} else {
						write(this.first, Path.of(this.file.toString().replaceAll("\\.png$", "") + ".again.png"));
						System.out.println("FAIL the two draws of the scene differ by " + different + " pixels (the second is in " + this.file + ", the first beside)");
					}
				}
			} catch (final IOException | RuntimeException ex) {
				System.out.println("FAIL the picture could not be written: " + ex);
			}
			System.out.flush();
			Ewol.getContext().exit(status);
		}
	}

	private static int differing(final BufferedImage first, final BufferedImage second) {
		int count = 0;
		for (int y = 0; y < first.getHeight(); y++) {
			for (int x = 0; x < first.getWidth(); x++) {
				if (first.getRGB(x, y) != second.getRGB(x, y)) {
					count++;
				}
			}
		}
		return count;
	}

	private static void write(final BufferedImage image, final Path file) throws IOException {
		Files.createDirectories(file.toAbsolutePath().getParent());
		ImageIO.write(image, "png", file.toFile());
	}

	/**
	 * Turn the atlas of every font into a black and white one: each of the four channels (the four styles of the font) of a texel
	 * is 255 as soon as it is not 0. The atlas is sent again only when something changed in it (a glyph added).
	 */
	private static void binarizeAtlases() {
		try {
			final Method snapshot = ResourceManager.class.getDeclaredMethod("snapshot");
			snapshot.setAccessible(true);
			@SuppressWarnings("unchecked")
			final List<Resource> resources = (List<Resource>) snapshot.invoke(Ewol.getContext().getResourcesManager());
			for (final Resource resource : resources) {
				if (resource instanceof final ResourceTexturedFont font) {
					binarize(font);
				}
			}
		} catch (final NoSuchMethodException | IllegalAccessException | InvocationTargetException ex) {
			throw new IllegalStateException("the atlas of the fonts could not be reached", ex);
		}
	}

	private static void binarize(final ResourceTexturedFont font) {
		final BufferedImage atlas = font.get();
		boolean changed = false;
		for (int y = 0; y < atlas.getHeight(); y++) {
			for (int x = 0; x < atlas.getWidth(); x++) {
				final int argb = atlas.getRGB(x, y);
				int out = 0;
				for (int shift = 0; shift < 32; shift += 8) {
					out |= ((argb >>> shift) & 0xFF) != 0 ? 0xFF << shift : 0;
				}
				if (out != argb) {
					atlas.setRGB(x, y, out);
					changed = true;
				}
			}
		}
		if (changed) {
			font.flush();
		}
	}

	public static void main(final String[] args) {
		if (args.length < 2 || !UiReferenceScenes.NAMES.contains(args[0])) {
			System.err.println("usage: UiReferenceApplication SCENE FILE.png [--atlas=binary] [--empty-backdrop] (scenes: " + UiReferenceScenes.NAMES + ")");
			System.exit(2);
		}
		boolean binary = false;
		boolean emptyBackdrop = false;
		for (int iii = 2; iii < args.length; iii++) {
			if ("--atlas=binary".equals(args[iii])) {
				binary = true;
			} else if ("--empty-backdrop".equals(args[iii])) {
				emptyBackdrop = true;
			} else {
				System.err.println("unknown option '" + args[iii] + "'");
				System.exit(2);
			}
		}
		final boolean binaryAtlas = binary;
		final boolean emptyContent = emptyBackdrop;
		final Path file = Path.of(args[1]);
		Uri.setApplication(UiReferenceApplication.class, "guide/");
		Ewol.init();
		final int code = Ewol.run(new String[0], context -> {
			context.setSize(new Vector2f(WIDTH, HEIGHT));
			final UiReferenceScenes.Scene scene = UiReferenceScenes.named(args[0]);
			if (emptyContent && !scene.blursBackdrop()) {
				System.err.println("--empty-backdrop: the scene " + args[0] + " has no pop-up that blurs the window under its veil");
				System.exit(2);
			}
			scene.prepare();
			context.show(new SceneWindow(scene, file, binaryAtlas, emptyContent));
		});
		// a window with a screen may run its loop on its own thread and returns 0 at once: the pictures end the program through the exit of
		// the context (the status of the process); a window that ran its loop here has returned its status
		if (code != 0) {
			System.exit(code);
		}
	}
}
