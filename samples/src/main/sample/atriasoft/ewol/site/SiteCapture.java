package sample.atriasoft.ewol.site;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.LogManager;

import javax.imageio.ImageIO;

import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Widget;

import sample.atriasoft.ewol.Showcase;
import sample.atriasoft.ewol.gallery.Gallery;
import sample.atriasoft.ewol.gallery.GalleryEntry;

/**
 * The pictures of the showcase site: every entry of the gallery, alone on the background of each theme, drawn by a real
 * OpenGL window and read back with gale's {@code FrameCapture}, trimmed to its content (what differs from the empty
 * window, plus a margin: menus and dialogs are kept) and written as {@code img/ID-THEME.png}. An entry with a scenario
 * also gets {@code img/ID-THEME.gif}, the film of the scenario. Then {@link SiteWriter} writes the page.
 *
 * <p>It opens a window: run it with {@code tools/site-capture.sh}, which gives it a virtual X server and the software
 * OpenGL of Mesa (the same pictures on every machine). Options: {@code --out=DIR}, {@code --only=ID[,ID]},
 * {@code --theme=light|dark[,...]}, {@code --no-gif}, {@code --repo=DIR} (the ewol repository, for the examples of the
 * guide; default: the current folder), {@code --ref=REF} (the branch or tag the links to the docs point to; default
 * {@code develop}), {@code --page-only} (no window and no picture: the pages are written again from the pictures
 * already in the folder). Exit status: 0 when every picture is made, 1 when one
 * entry failed (the others are written all the same), 2 for a bad option.</p>
 */
public final class SiteCapture {
	/** The themes of the site, in the order of its switch. */
	static final List<String> THEMES = List.of("light", "dark");
	/** The room around the canvas of an entry, in logical pixels: a popup that opens below it stays in the window. */
	private static final int PAD = 24;
	/** The frames drawn before the picture of an entry: the layout and the first drawings are settled. */
	private static final int WARMUP_FRAMES = 4;
	private static final long FRAME_GAP_MILLIS = 40;
	/** The room kept around the content of a picture, in pixels. */
	private static final int MARGIN = 14;
	private static final String LANGUAGE = "en";

	private final Path out;
	private final Set<String> only;
	private final List<String> themes;
	private final boolean gifs;
	private final Path repo;
	private final String ref;
	private final List<String> failures = new ArrayList<>();
	private final Map<String, BufferedImage> backgrounds = new HashMap<>();
	private EwolContext context;

	private SiteCapture(final Path out, final Set<String> only, final List<String> themes, final boolean gifs,
			final Path repo, final String ref) {
		this.repo = repo;
		this.ref = ref;
		this.out = out;
		this.only = only;
		this.themes = themes;
		this.gifs = gifs;
	}

	/** Starts the capture: see the class. */
	public static void main(final String[] args) {
		LogManager.getLogManager().reset();
		Path out = Path.of("target/site");
		final Set<String> only = new HashSet<>();
		List<String> themes = THEMES;
		boolean gifs = true;
		boolean pageOnly = false;
		Path repo = Path.of(".");
		String ref = "develop";
		for (final String arg : args) {
			if (arg.startsWith("--out=")) {
				out = Path.of(arg.substring("--out=".length()));
			} else if (arg.startsWith("--only=")) {
				for (final String id : arg.substring("--only=".length()).split(",")) {
					only.add(id.strip().toLowerCase(Locale.ROOT));
				}
			} else if (arg.startsWith("--theme=")) {
				themes = List.of(arg.substring("--theme=".length()).toLowerCase(Locale.ROOT).split(","));
				if (!THEMES.containsAll(themes)) {
					System.err.println("site: --theme takes " + THEMES);
					System.exit(2);
				}
			} else if (arg.equals("--no-gif")) {
				gifs = false;
			} else if (arg.equals("--page-only")) {
				pageOnly = true;
			} else if (arg.startsWith("--repo=")) {
				repo = Path.of(arg.substring("--repo=".length()));
			} else if (arg.startsWith("--ref=")) {
				ref = arg.substring("--ref=".length());
			} else {
				System.err.println("site: unknown option " + arg
						+ "\nusage: SiteCapture [--out=DIR] [--only=ID[,ID]] [--theme=T[,T]] [--no-gif]"
						+ " [--page-only] [--repo=DIR] [--ref=REF]");
				System.exit(2);
			}
		}
		for (final String id : only) {
			boolean known = false;
			for (final GalleryEntry entry : Gallery.entries()) {
				known |= entry.id().equals(id);
			}
			if (!known) {
				System.err.println("site: no gallery entry named " + id);
				System.exit(2);
			}
		}
		final SiteCapture capture = new SiteCapture(out.toAbsolutePath(), only, themes, gifs, repo.toAbsolutePath(), ref);
		Ewol.init();
		Uri.setApplication(Showcase.class, "test-ewol/");
		Showcase.addTranslations();
		if (pageOnly) {
			pageOnly(capture);
			return;
		}
		final int code = Ewol.run(new String[0], context -> {
			capture.context = context;
			context.setSize(new Vector2f(GalleryEntry.DEFAULT_CANVAS_WIDTH + 2 * PAD,
					GalleryEntry.DEFAULT_CANVAS_HEIGHT + 2 * PAD));
			Configs.getConfigFonts().set("FreeSans", 12);
			ETranslate.setLanguage(LANGUAGE);
			context.show(new SiteWindow("ewol site"));
			// an application draws when a widget changed: this one draws at every frame, so that the capture of gale
			// always has a frame to serve (a widget that asks to be drawn again once is not enough: the request of
			// the window stays unserved until it is drawn)
			Ewol.every(Duration.ZERO, () -> Ewol.getContext().markDrawingIsNeeded());
			final Thread worker = new Thread(capture::work, "site-capture");
			worker.setDaemon(true);
			worker.start();
		});
		// the window runs its loop on its own thread: the worker ends the program through the exit of the context
		if (code != 0) {
			System.exit(code);
		}
	}

	/** The pages again from the pictures of the folder: no window, no capture. */
	private static void pageOnly(final SiteCapture capture) {
		try {
			ETranslate.setLanguage(LANGUAGE);
			SiteWriter.write(capture.out, Gallery.entries(), THEMES, capture.repo, capture.ref);
		} catch (final Throwable ex) {
			System.err.println("site: the pages could not be written: " + ex);
			ex.printStackTrace();
			System.exit(2);
		}
		System.exit(0);
	}

	/** The work, on its own thread: the UI thread keeps drawing. */
	private void work() {
		int status = 1;
		try {
			final boolean ffmpeg = this.gifs && GifMaker.available();
			if (this.gifs && !ffmpeg) {
				System.err.println("site: ffmpeg is not installed: the GIF are skipped, the stills are kept");
			}
			Files.createDirectories(this.out.resolve("img"));
			for (final String theme : this.themes) {
				Ui.run(() -> applyTheme(theme));
				this.backgrounds.clear();
				for (final GalleryEntry entry : Gallery.entries()) {
					if (!this.only.isEmpty() && !this.only.contains(entry.id())) {
						continue;
					}
					try {
						shoot(entry, theme, ffmpeg);
					} catch (final Throwable ex) {
						this.failures.add(entry.id() + " (" + theme + "): " + ex);
						System.err.println("site: " + entry.id() + " (" + theme + ") failed: " + ex);
					}
				}
			}
			Ui.run(() -> applyTheme("light"));
			SiteWriter.write(this.out, Gallery.entries(), THEMES, this.repo, this.ref);
			status = this.failures.isEmpty() ? 0 : 1;
			if (!this.failures.isEmpty()) {
				System.err.println("site: " + this.failures.size() + " failures:");
				this.failures.forEach(line -> System.err.println("  " + line));
			}
		} catch (final Throwable ex) {
			System.err.println("site: the capture stopped: " + ex);
			ex.printStackTrace();
		} finally {
			Ewol.getContext().exit(status);
		}
	}

	private static void applyTheme(final String theme) {
		switch (theme) {
			case "dark" -> ThemeManager.set(Theme.DARK);
			default -> ThemeManager.set(Theme.LIGHT);
		}
	}

	/** The empty window of a size, in the current theme: what the pictures are trimmed against. */
	private BufferedImage background(final int width, final int height) {
		final String key = width + "x" + height;
		BufferedImage known = this.backgrounds.get(key);
		if (known == null) {
			Ui.run(() -> this.context.show(emptyWindow(width, height)));
			known = Ui.settle(WARMUP_FRAMES, FRAME_GAP_MILLIS);
			this.backgrounds.put(key, known);
		}
		return known;
	}

	private static SiteWindow emptyWindow(final int width, final int height) {
		final SiteWindow window = new SiteWindow("empty");
		window.size(width, height);
		return window;
	}

	private void shoot(final GalleryEntry entry, final String theme, final boolean ffmpeg) throws IOException {
		final int width = entry.width() + 2 * PAD;
		final int height = entry.height() + 2 * PAD;
		final BufferedImage background = background(width, height);
		// a window of its own for each picture: no popup, toast or focus of the one before is left
		Ui.run(() -> ThemeManager.setAnimations(false));
		final SiteWindow window = new SiteWindow(entry.id());
		window.size(width, height);
		Ui.run(() -> {
			final Widget widget = entry.build();
			window.setContent(Column.of(widget).padding(PAD));
			this.context.show(window);
		});
		final BufferedImage still = Ui.settle(WARMUP_FRAMES, FRAME_GAP_MILLIS);
		final Rectangle content = Trim.content(still, background);
		if (content == null) {
			throw new IllegalStateException("the picture is empty");
		}
		final Rectangle stillBox = Trim.grow(content, MARGIN, still.getWidth(), still.getHeight());
		final Path png = this.out.resolve("img").resolve(entry.id() + "-" + theme + ".png");
		ImageIO.write(Trim.crop(still, stillBox), "png", png.toFile());
		System.out.println("site: " + entry.id() + " " + theme + " " + stillBox.width + "x" + stillBox.height);
		if (entry.scenario() != null && ffmpeg) {
			film(entry, theme, window, background, still, stillBox);
		}
	}

	/** Plays the scenario of an entry on the window shown, and makes its GIF. */
	private void film(final GalleryEntry entry, final String theme, final SiteWindow window,
			final BufferedImage background, final BufferedImage still, final Rectangle stillBox) throws IOException {
		Ui.run(() -> ThemeManager.setAnimations(true));
		final SiteDriver driver = new SiteDriver(this.context, window);
		driver.record();
		try {
			entry.scenario().play(driver);
			driver.pause(Duration.ofMillis(250));
		} finally {
			Ui.run(() -> ThemeManager.setAnimations(false));
		}
		final List<Rectangle> boxes = new ArrayList<>();
		boxes.add(stillBox);
		for (final SiteDriver.Shot shot : driver.shots()) {
			boxes.add(Trim.content(shot.image(), background));
		}
		final Rectangle union = Trim.union(boxes);
		final Rectangle box = Trim.grow(union, MARGIN, still.getWidth(), still.getHeight());
		final Path gif = this.out.resolve("img").resolve(entry.id() + "-" + theme + ".gif");
		final Path work = this.out.resolve("img").resolve(".film-" + entry.id() + "-" + theme);
		if (GifMaker.make(driver.shots(), box, gif, work)) {
			System.out.println("site: " + entry.id() + " " + theme + " gif " + driver.shots().size() + " frames "
					+ box.width + "x" + box.height);
		} else {
			throw new IllegalStateException("the GIF could not be made");
		}
	}
}
