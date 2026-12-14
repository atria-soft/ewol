package test.atriasoft.ewol.render;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.TextEffects;
import org.atriasoft.ewol.compositing.CompositingTextured;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.etk.Uri;
import org.atriasoft.gale.render.PixelRect;
import org.atriasoft.gale.render.Wrap;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.GaleApplication;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.render.ColorAttachment;
import org.atriasoft.gale.render.DebugSetting;
import org.atriasoft.gale.render.DepthAttachment;
import org.atriasoft.gale.render.DepthResolve;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.LoadOp;
import org.atriasoft.gale.render.PixelData;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.RenderPassDesc;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.render.StoreOp;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.TextureView;
import org.atriasoft.gale.render.WindowTarget;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;

/**
 * Not a unit test: the shapes (lot R4.2c) and the images (lot R4.2d: an image with transparent bands, a theme image sampled by the nearest
 * texel and tiled, icons, an SVG) of ewol drawn through the render API in a gale application without ewol's window (lot R4.2c of
 * gale/doc/RENDER_R4_EWOL.md, {@code tools/ui-shapes-check.sh}): on the backend and the window the properties choose (OpenGL in the SDL3
 * window under Xvfb by default; Vulkan without a window: {@code -Dgale.backend=vulkan -Dgale.window=headless}, on lavapipe). Until the text
 * and the images of ewol draw through the render API (lots R4.2d to R4.2f) a whole window of ewol cannot run on Vulkan, which raises on the
 * facade; this is the cheap check of the shapes and the images alone: the frame of {@link UiFrame}, the window pass in segments (one is interrupted by a
 * pass of another owner and reopened with load by the next shape), the scopes (viewport, scissor, projection, camera), translucent
 * shapes over a background (the blend of the window), the vertices kept from one frame to the next, then on the second frame the
 * overlay regenerated with more vertices (a DYNAMIC buffer written again while the frames before it are in flight, and a bigger buffer
 * made), and the shapes and the image drawn into an off-screen target (the {@code ewol.shape.offscreen} and {@code ewol.image.offscreen}
 * pipelines), the texts of lot R4.2e (plain, with the passes of their effects, a label under a perspective with the depth test, the
 * atlas that grows on the second frame, the texts too into the off-screen target). Arguments: the PNG to write; the
 * others go to {@code Gale.run}. Prints {@code ui-shapes-run: PASS} and ends with 0 when the picture was written.
 */
public final class UiShapesRun extends GaleApplication {
	static final int WIDTH = 320;
	static final int HEIGHT = 200;
	private static final int FRAMES = 3;
	private static final Color BACKGROUND = new Color(0.20f, 0.35f, 0.55f, 1.0f);
	/** Whether the run has no window ({@code -Dgale.window=headless}): {@code Gale.run} returns at its end. */
	private static final boolean HEADLESS = "headless".equals(System.getProperty("gale.window"));
	/**
	 * Whether the label under a perspective is drawn with the depth test, as the editors draw theirs ({@code -Dui.shapes.labelDepth=false}
	 * turns it off: tools/ui-shapes-check.sh draws it both ways; since lot R4.6f the depth test is LEQUAL with no write and the two pictures
	 * are the same, the glyph quads that overlap no longer hide one another).
	 */
	private static final boolean LABEL_DEPTH = !"false".equals(System.getProperty("ui.shapes.labelDepth"));
	/**
	 * The depth of the occluder drawn before the label ({@code -Dui.shapes.labelOccluder=0.9}), NaN for none: the proof that the depth test of the
	 * label acts. Before the label a pass on the window keeps the colour and clears the depth to this value over the left half of the label's box
	 * ({@link #OCCLUDER_AREA}): the label is at about 0.967, behind it, so with the depth test (LEQUAL) it is hidden there and drawn on the right
	 * half, and without the test ({@code labelDepth=false}) it is drawn on both halves, as without the occluder.
	 */
	private static final float LABEL_OCCLUDER = occluderDepth();
	/** The left half of the box of the label (120x100 at the top right of the window, 200 pixels from the left), origin at the bottom left. */
	private static final PixelRect OCCLUDER_AREA = new PixelRect(200, 100, 60, 100);

	private static float occluderDepth() {
		final String value = System.getProperty("ui.shapes.labelOccluder");
		return value == null || value.isEmpty() ? Float.NaN : Float.parseFloat(value);
	}

	private final Path output;
	private final AtomicReference<PixelData> window = new AtomicReference<>();
	private CompositingGC panel;
	private CompositingGC overlay;
	private CompositingImage bands;
	private CompositingTextured tile;
	private CompositingIcons icons;
	private CompositingSVG svg;
	private CompositingText text;
	private CompositingText glow;
	private CompositingText label;
	private Vector2f labelSize = Vector2f.ZERO;
	private GpuTexture side;
	private int drawn = 0;
	private RuntimeException failure = null;
	private Boolean passed = null;
	private boolean vulkan = false;

	/**
	 * The validation messages of the Vulkan device, read from the log of gale's messenger (every warning and error of the validation layer,
	 * the loader's notes on the implicit layers the script turns off aside): attached before {@code Gale.run}, read once it returned.
	 */
	private static final class ValidationLog extends AppenderBase<ILoggingEvent> {
		private static final String LOADER_FILTER = "forced disabled because name matches filter of env var 'VK_LOADER_LAYERS_DISABLE'";
		final List<String> problems = new java.util.ArrayList<>();

		static ValidationLog attach() {
			final Logger logger = (Logger) LoggerFactory.getLogger("org.atriasoft.gale.render.vk.VkDebugMessenger");
			final ValidationLog log = new ValidationLog();
			log.setContext(logger.getLoggerContext());
			log.setName("ui-shapes-validation");
			log.start();
			logger.addAppender(log);
			return log;
		}

		@Override
		protected void append(final ILoggingEvent event) {
			if (!event.getLevel().isGreaterOrEqual(Level.WARN)) {
				return;
			}
			final String message = event.getFormattedMessage();
			if (message != null && message.contains(ValidationLog.LOADER_FILTER)) {
				return;
			}
			synchronized (this.problems) {
				this.problems.add(event.getLevel() + " " + message);
			}
		}
	}

	private UiShapesRun(final Path output) {
		this.output = output;
		setSize(new Vector2f(UiShapesRun.WIDTH, UiShapesRun.HEIGHT));
	}

	public static void main(final String[] args) {
		if (args.length < 1) {
			System.err.println("usage: UiShapesRun FILE.png [gale arguments]");
			System.exit(2);
		}
		// registers the resources of ewol (its native programs) and starts gale: no window of ewol is made
		Ewol.init();
		final UiShapesRun application = new UiShapesRun(Path.of(args[0]));
		final ValidationLog validation = ValidationLog.attach();
		final int status = Gale.run(application, java.util.Arrays.copyOfRange(args, 1, args.length));
		if (!UiShapesRun.HEADLESS) {
			return;
		}
		boolean ok = status == 0 && Boolean.TRUE.equals(application.passed);
		if (!ok) {
			System.out.println("FAIL Gale.run ended with " + status);
		}
		if (application.vulkan && DebugSetting.enabled()) {
			if (validation.problems.isEmpty()) {
				System.out.println("validation: 0 message from the instance to its destruction");
			} else {
				System.out.println("FAIL " + validation.problems.size() + " validation messages: " + validation.problems);
				ok = false;
			}
		}
		UiShapesRun.verdict(ok);
	}

	private static void verdict(final boolean passed) {
		System.out.println(passed ? "ui-shapes-run: PASS" : "ui-shapes-run: FAIL");
		System.out.flush();
		Runtime.getRuntime().halt(passed ? 0 : 1);
	}

	@Override
	public void onCreate(final GaleContext context) {
		// a panel: translucent rounded boxes with a border and a gradient-less fill, overlapping (the blend of the window)
		this.panel = new CompositingGC();
		this.panel.setPaintFillColor(new Color(1.0f, 0.2f, 0.1f, 0.6f));
		this.panel.addRectangle(new Vector2f(10, 20), new Vector2f(120, 90), new Insets(0, 0, 0, 0), new BorderRadius(14));
		this.panel.setPaintFillColor(new Color(0.1f, 0.9f, 0.3f, 0.5f));
		this.panel.addRectangle(new Vector2f(70, 60), new Vector2f(120, 90), new Insets(0, 0, 0, 0), new BorderRadius(30));
		this.panel.setPaintFillColor(new Color(0.9f, 0.9f, 0.1f, 1.0f));
		this.panel.addCircle(new Vector2f(80, 140), 25);
		this.panel.setPaintStrokeColor(Color.WHITE);
		this.panel.setPaintStrokeWidth(3);
		this.panel.addLine(new Vector2f(5, 5), new Vector2f(150, 40));
		this.panel.flush();
		// a second layer, drawn after the window pass was interrupted by a pass of another owner: it reopens the pass with load
		this.overlay = new CompositingGC();
		this.overlay.setPaintFillColor(new Color(0.0f, 0.0f, 0.0f, 0.45f));
		this.overlay.addRectangle(new Vector2f(0, 0), new Vector2f(140, 120));
		this.overlay.setPaintFillColor(new Color(1.0f, 1.0f, 1.0f, 0.8f));
		this.overlay.addEllipse(new Vector2f(70, 60), new Vector2f(50, 30));
		this.overlay.flush();
		// the images: a picture with transparent bands (linear), a tile of four texels repeated and sampled by the nearest one (a theme
		// image), two icons of the atlas, an SVG
		this.bands = new CompositingImage();
		this.bands.setSource(bands());
		this.bands.setPos(new Vector2f(4, 56));
		this.bands.print(new Vector2f(60, 40));
		this.bands.flush();
		final Path tileFile = this.output.toAbsolutePath().resolveSibling(this.output.getFileName() + ".tile.png");
		try {
			Files.createDirectories(tileFile.getParent());
			ImageIO.write(tilePicture(), "png", tileFile.toFile());
		} catch (final IOException ex) {
			throw new IllegalStateException(ex);
		}
		this.tile = new CompositingTextured();
		if (this.tile.setImage(new Uri("FILE", tileFile.toString()), true, Wrap.REPEAT, Wrap.REPEAT) == null) {
			throw new IllegalStateException("the tile was not read: " + tileFile);
		}
		this.tile.setPaintFillColor(Color.WHITE);
		this.tile.addImageFill(new Vector2f(70, 4), new Vector2f(50, 40), new Insets(0, 0, 0, 0), new BorderRadius(6), null, false,
				new float[] { 70, 44, 16, 16 }, 1.0f);
		this.tile.flush();
		this.icons = new CompositingIcons();
		this.icons.setAtlas(IconAtlas.get(18, List.of("home", "settings")));
		this.icons.print("home", new Vector2f(6, 4), Color.BLACK);
		this.icons.print("settings", new Vector2f(28, 4), new Color(0.8f, 0.1f, 0.1f, 1.0f));
		this.icons.flush();
		this.svg = new CompositingSVG("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"24\" height=\"24\"><circle cx=\"12\" cy=\"12\" r=\"10\" "
				+ "fill=\"#e0a020\"/><rect x=\"6\" y=\"10\" width=\"12\" height=\"4\" fill=\"#203080\"/></svg>", 24);
		this.svg.setPos(new Vector2f(50, 4));
		this.svg.setColor(new Color(1.0f, 1.0f, 1.0f, 0.85f));
		this.svg.print(new Vector2f(24, 24));
		this.svg.flush();
		// the texts (lot R4.2e): a plain one with glyphs out of the first atlas, one with a shadow, a blurred one and an outline (the passes of the
		// effects, their own atlas with room around the glyphs), and a label under a perspective, with the depth test, as the editors draw theirs
		this.text = new CompositingText("FreeSherif", 14);
		this.glow = new CompositingText();
		this.glow.setFont("FreeSherif", 14, new TextEffects(List.of(new TextEffects.Shadow(1.0f, 1.0f, 2.0f, Color.BLACK),
				new TextEffects.Shadow(2.0f, 2.0f, 0.0f, new Color(0.0f, 0.0f, 0.0f, 0.6f))), new TextEffects.Stroke(1.0f, new Color(0.7f, 0.1f, 0.1f, 1.0f))),
				null);
		this.label = new CompositingText("FreeSherif", 14);
		buildTexts(false);
	}

	/** The texts, built (again) with their glyphs; {@code more} adds characters, and glyphs that make the atlas grow. */
	private void buildTexts(final boolean more) {
		if (more) {
			// out of the atlas of the first glyphs (0x20 to 0x7E): the atlas doubles in height, its texture is made again at the next update
			for (int code = 0x100; code < 0x480; code++) {
				this.text.getGlyphPointer((char) code);
			}
		}
		this.text.clear();
		this.text.setColor(Color.WHITE);
		this.text.setPos(new Vector2f(6, 22));
		this.text.print(more ? "Text of ewol: \u00C9\u00E9\u00FF \u03A9\u03B2 \u0416\u0436 and more" : "Text of ewol: \u00C9\u00E9\u00FF");
		this.text.flush();
		this.glow.clear();
		this.glow.setColor(new Color(1.0f, 0.9f, 0.4f, 1.0f));
		this.glow.setPos(new Vector2f(6, 6));
		this.glow.print(more ? "Shadow, blur and outline!" : "Shadow and outline");
		this.glow.flush();
		this.label.clear();
		this.label.setColor(new Color(0.1f, 0.1f, 0.3f, 1.0f));
		this.label.setPos(new Vector2f(0, 0));
		this.label.print("Slope 30");
		this.label.flush();
		this.labelSize = this.label.calculateSize("Slope 30");
	}

	/** A picture with transparent bands over coloured ones. */
	private static BufferedImage bands() {
		final BufferedImage image = new BufferedImage(24, 16, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 24; x++) {
				final int alpha = x / 4 % 2 == 0 ? 0xFF : 0x50;
				image.setRGB(x, y, alpha << 24 | (y < 8 ? 0xD03030 : 0x3050D0));
			}
		}
		return image;
	}

	/** Four texels of four colours: sampled by the nearest one and tiled, each stays a square. */
	private static BufferedImage tilePicture() {
		final BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, 0xFFE04040);
		image.setRGB(1, 0, 0xFF40E040);
		image.setRGB(0, 1, 0xFF4040E0);
		image.setRGB(1, 1, 0xFFE0E040);
		return image;
	}

	/** The overlay again, with more vertices than the buffers hold: made again, bigger. */
	private void regenerateOverlay() {
		this.overlay.clear();
		this.overlay.setPaintFillColor(new Color(0.0f, 0.0f, 0.0f, 0.45f));
		this.overlay.addRectangle(new Vector2f(0, 0), new Vector2f(140, 120));
		this.overlay.setPaintFillColor(new Color(1.0f, 1.0f, 1.0f, 0.8f));
		this.overlay.addEllipse(new Vector2f(70, 60), new Vector2f(50, 30));
		for (int iii = 0; iii < 10; iii++) {
			this.overlay.setPaintFillColor(new Color(0.1f * iii, 0.9f - 0.08f * iii, 0.5f, 0.7f));
			this.overlay.addCircle(new Vector2f(14 + 12 * iii, 100), 5);
		}
		this.overlay.flush();
	}

	/** The scope of a widget: its viewport and its orthographic projection, the origin of the widget at its bottom left. */
	private static void scope(final int x, final int y, final int width, final int height) {
		UiFrame.viewport(x, y, width, height);
		UiFrame.projection(Matrix4f.createMatrixOrtho(-width / 2.0f, width / 2.0f, -height / 2.0f, height / 2.0f, -500, 500));
		UiFrame.camera(Matrix4f.createMatrixTranslate(new Vector2f(-width / 2.0f, -height / 2.0f)));
	}

	@Override
	public void onDraw(final GaleContext context) {
		if (this.panel == null) {
			return;
		}
		try {
			final Frame frame = context.getFrame();
			final RenderDevice device = context.getRenderDevice();
			if (frame == null || device == null) {
				throw new IllegalStateException("onDraw without a frame of the device");
			}
			if (this.drawn == 0) {
				this.vulkan = "vulkan".equals(device.capabilities().backend());
				System.out.println("ui-shapes-run: " + (this.vulkan ? "VK_DEVICE=" : "GL_RENDERER=") + device.capabilities().deviceName());
				System.out.flush();
			}
			if (this.side == null) {
				this.side = device.createTexture(new TextureDesc("side", TextureKind.TEXTURE_2D, TextureFormat.RGBA8, 16, 16, 1, 1, 1,
						EnumSet.of(TextureUsage.COLOR_TARGET)));
			}
			if (this.drawn == 1) {
				// the second frame: the overlay changes while the first one is in flight (a DYNAMIC buffer written again, then a bigger one);
				// the update that sends it comes before the draws of the third frame
				regenerateOverlay();
				buildTexts(true);
			}
			final UiFrame ui = UiFrame.begin(frame, device);
			try {
				UiFrame.clearWindow(UiShapesRun.BACKGROUND);
				// the first widget, at the bottom left, then one in the middle that the window clips (its viewport leaves the window)
				scope(0, 0, 200, 160);
				this.panel.draw();
				scope(200, 100, 200, 160);
				this.panel.draw();
				// the images, in a widget at the bottom right of the window: their own pipeline, a set for each texture
				scope(200, 0, 120, 100);
				this.bands.draw();
				this.tile.draw();
				this.icons.draw();
				this.svg.draw();
				// the texts, in a strip at the top of the window: plain, with its effects, and a label under a perspective with the depth test
				scope(0, 160, 200, 40);
				this.text.draw();
				this.glow.draw();
				if (!Float.isNaN(UiShapesRun.LABEL_OCCLUDER)) {
					// the occluder: a pass of another owner on the window that keeps its colour and clears its depth over a rectangle; the window pass
					// of ewol ends by itself and the scope below reopens it with load, the depth stored by the occluder with it
					final WindowTarget target = frame.window();
					final RenderPassEncoder occluder = frame.encoder().beginPass(new RenderPassDesc("occluder",
							List.of(new ColorAttachment(target.color(), LoadOp.LOAD, StoreOp.STORE, UiShapesRun.BACKGROUND, null)),
							new DepthAttachment(target.depth(), LoadOp.CLEAR, StoreOp.STORE, UiShapesRun.LABEL_OCCLUDER, null, DepthResolve.ANY),
							UiShapesRun.OCCLUDER_AREA));
					occluder.close();
				}
				scope(200, 100, 120, 100);
				final Matrix4f perspective = Matrix4f.createMatrixPerspective((float) Math.toRadians(45.0), 1.2f, 0.1f, 100.0f);
				final Matrix4f camera = Matrix4f.IDENTITY.rotate(new org.atriasoft.etk.math.Vector3f(1.0f, 0.0f, 0.0f), 0.25f)
						.rotate(new org.atriasoft.etk.math.Vector3f(0.0f, 1.0f, 0.0f), -0.2f)
						.translate(new org.atriasoft.etk.math.Vector3f(0.0f, -0.5f, -3.0f));
				this.label.drawMatrix(perspective, camera, Matrix4f.createMatrixTranslate(new org.atriasoft.etk.math.Vector3f(-0.9f, 0.3f, 0.0f))
						.multiply(Matrix4f.createMatrixScale(0.03f, 0.03f, 0.03f))
						.multiply(Matrix4f.createMatrixTranslate(new org.atriasoft.etk.math.Vector3f(-this.labelSize.x() * 0.5f, -this.labelSize.y() * 0.5f, 0.0f))),
						LABEL_DEPTH);
				// a pass of another owner (a 3D view, thumbnails): the window pass ends by itself
				final RenderPassEncoder foreign = frame.encoder().beginPass(new RenderPassDesc("foreign",
						List.of(new ColorAttachment(TextureView.of(this.side), LoadOp.CLEAR, StoreOp.STORE, Color.BLACK, null)), null, null));
				// the shapes and an image into an off-screen target: their pipelines with the plain ALPHA
				ui.into(foreign, new PixelRect(0, 0, 16, 16), () -> {
					scope(0, 0, 16, 16);
					this.overlay.draw();
					this.bands.draw();
					this.text.draw();
					this.glow.draw();
				});
				foreign.close();
				// the next widget reopens the window pass, with load: what the first segment drew stays
				scope(100, 20, 140, 120);
				this.overlay.draw();
			} finally {
				ui.end();
			}
			this.drawn++;
			if (this.drawn == UiShapesRun.FRAMES) {
				frame.captureWindow(this.window::set);
			}
		} catch (final RuntimeException ex) {
			this.failure = ex;
			throw ex;
		}
		if (this.drawn >= UiShapesRun.FRAMES) {
			context.stop();
		} else {
			markDrawingIsNeeded();
		}
	}

	@Override
	public void onDestroy(final GaleContext context) {
		boolean ok = this.failure == null;
		final PixelData pixels = this.window.get();
		if (this.failure != null) {
			System.out.println("FAIL a frame failed: " + this.failure);
		}
		if (pixels == null) {
			System.out.println("FAIL the window was not captured");
			ok = false;
		} else if (pixels.format() != TextureFormat.RGBA8 || pixels.width() != UiShapesRun.WIDTH || pixels.height() != UiShapesRun.HEIGHT) {
			System.out.println("FAIL the capture is " + pixels.width() + "x" + pixels.height() + " " + pixels.format());
			ok = false;
		} else {
			try {
				write(pixels);
			} catch (final IOException | RuntimeException ex) {
				ex.printStackTrace(System.out);
				ok = false;
			}
		}
		if (this.vulkan && DebugSetting.enabled()) {
			System.out.println("ui-shapes-run: validation layer on");
		}
		this.passed = ok;
		if (!UiShapesRun.HEADLESS) {
			UiShapesRun.verdict(ok);
		}
	}

	/** The picture as an opaque PNG, and its alpha channel apart in the log: the alpha of the window is read too. */
	private void write(final PixelData pixels) throws IOException {
		final BufferedImage image = new BufferedImage(pixels.width(), pixels.height(), BufferedImage.TYPE_INT_ARGB);
		final ByteBuffer data = ByteBuffer.wrap(pixels.data());
		int notOpaque = 0;
		for (int y = 0; y < pixels.height(); y++) {
			for (int x = 0; x < pixels.width(); x++) {
				final int at = (y * pixels.width() + x) * 4;
				final int alpha = data.get(at + 3) & 0xff;
				if (alpha != 255) {
					notOpaque++;
				}
				image.setRGB(x, y, alpha << 24 | (data.get(at) & 0xff) << 16 | (data.get(at + 1) & 0xff) << 8 | data.get(at + 2) & 0xff);
			}
		}
		System.out.println("ui-shapes-run: pixels with an alpha under 255: " + notOpaque);
		Files.createDirectories(this.output.toAbsolutePath().getParent());
		ImageIO.write(image, "png", this.output.toFile());
	}
}
