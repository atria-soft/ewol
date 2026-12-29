package org.atriasoft.ewol;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.atriasoft.esvg.Esvg;
import org.atriasoft.etk.ConfigFont;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.DiskCache;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.Gale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The entry point of ewol: {@link #run}, the UI scale, the debug mode, and the calls that come back to the UI thread.
 *
 * <p><b>All widget calls happen on the UI thread</b>: the thread of the loop, which runs {@code onCreate}, the input
 * and the frames. Another thread (a loader, a network client) hands its
 * result over with {@link #runLater(Runnable)}; a periodic update of a widget is
 * {@link org.atriasoft.ewol.widget.Widget#every(Duration, Runnable) widget.every(...)}, one of the application is
 * {@link #every(Duration, Runnable)}. In debug
 * ({@code -ea}, {@code -Dewol.debug=true}) a widget built or changed on another thread throws an
 * {@code IllegalStateException} that says so.</p>
 * <pre>{@code
 * new Thread(() -> {
 *     final List<String> names = loadNames();           // the slow part, on this thread
 *     Ewol.runLater(() -> users.setItems(names));        // the widget, on the UI thread
 * }, "loader").start();
 * time.every(Duration.ofSeconds(1), () -> time.setText(LocalTime.now().toString()));   // a widget refreshing itself
 * final Subscription poll = Ewol.every(Duration.ofSeconds(30), () -> status.setText(server.status()));   // the application's
 * }</pre>
 */
public class Ewol {
	private static final Logger LOGGER = LoggerFactory.getLogger(Ewol.class);
	/** The smallest and the largest UI scale. */
	public static final float MIN_UI_SCALE = 0.25f;
	public static final float MAX_UI_SCALE = 8.0f;
	/** Debug mode: {@code -Dewol.debug=true}, or the Java assertions enabled for ewol ({@code -ea}). */
	private static final boolean DEBUG = Boolean.getBoolean("ewol.debug") || assertionsEnabled();
	/** The UI scale: how many pixels of the screen a logical pixel is. */
	private static volatile float uiScale = 1.0f;
	/** {@link #init()} ran. */
	private static boolean initialized = false;

	@SuppressWarnings("all")
	private static boolean assertionsEnabled() {
		boolean enabled = false;
		assert enabled = true;
		return enabled;
	}

	/**
	 * The debug mode of ewol: checks that cost or talk (a widget laid out at 0x0 while it has content logs a warning).
	 * On with {@code -Dewol.debug=true} or with the Java assertions ({@code -ea}, the tests).
	 * @return true in debug
	 */
	public static boolean isDebug() {
		return DEBUG;
	}

	/**
	 * The UI scale ({@link #setUiScale(float)}).
	 * @return how many pixels of the screen one logical pixel is, 1 by default
	 */
	public static float getUiScale() {
		return uiScale;
	}

	/**
	 * Grow or shrink the whole interface at once: every size in logical pixels (the sizes, gaps, paddings, borders,
	 * corner radii, font sizes and icon sizes of the application and of the theme) is multiplied by it. The sizes in
	 * the code never change; a game offers it as a "GUI size" option. Changing it at runtime lays the window out again
	 * and draws it.
	 * @param scale the scale, 1 for none; clamped to [{@link #MIN_UI_SCALE}, {@link #MAX_UI_SCALE}]
	 */
	public static void setUiScale(final float scale) {
		if (Float.isNaN(scale)) {
			throw new IllegalArgumentException("The UI scale must be a number");
		}
		final float value = Math.max(MIN_UI_SCALE, Math.min(MAX_UI_SCALE, scale));
		if (value == uiScale) {
			return;
		}
		uiScale = value;
		ThemeManager.refresh();
	}

	/**
	 * Run a task once on the UI thread, at the start of the next frame (before the layout and the drawing: what it
	 * changes shows in that frame). Callable from any thread, the UI thread included (the task then runs at the next
	 * frame, not now); the tasks run in the order they were posted, and a task posted by a task runs at the frame after.
	 * Posted before the loop runs (in {@code main}, in {@code onCreate}), it waits for the first frame. A task that
	 * throws is logged with its stack trace, and the next tasks run.
	 * @param task what to run on the UI thread (not null)
	 * @throws IllegalArgumentException for a null task
	 */
	public static void runLater(final Runnable task) {
		UiLoop.post(task);
	}

	/**
	 * Run an action on the UI thread every period, from now on: at the first frame after each period (a frame comes
	 * about every 16 ms, so a shorter period runs once per frame; {@code Duration.ZERO} runs at every frame: a view that
	 * animates). A late frame runs it once, not once per period missed. Callable from any thread. The timer runs until
	 * {@link Subscription#unsubscribe()} (from any thread; a second call does nothing): keep the subscription to stop
	 * it. An action that throws is logged once with its stack trace, and its timer goes on, as one bad turn must not end
	 * what refreshes a screen; ten times in a row, the timer is stopped and the log says so. So an action that is to run
	 * once stops its timer first, then does its work: with {@code unsubscribe()} last, work that throws runs again.
	 *
	 * <p><b>For what lives as long as the application</b> (a poll, a clock of the title bar): the timer holds its
	 * action, so what the action captures, until {@code unsubscribe()}: an action that refreshes a widget keeps it alive
	 * for ever. A widget that refreshes itself uses {@link org.atriasoft.ewol.widget.Widget#every(Duration, Runnable)
	 * widget.every(...)}: the widget holds that timer, which runs only while the widget is in the displayed window and
	 * goes with the widget.</p>
	 * @param period the time between two runs, zero for every frame
	 * @param action what to run on the UI thread (not null)
	 * @return the subscription that stops the timer
	 * @throws IllegalArgumentException for a null or negative period, or a null action
	 */
	public static Subscription every(final Duration period, final Runnable action) {
		return UiLoop.every(period, action);
	}

	/**
	 * Have a font ready at some sizes before a text asks for it, by other threads: to read the files of a font takes up to a
	 * second, and to draw its letters some hundredths of a second for each size, which the window otherwise waits for at the
	 * first text of each size. Call it as early as possible, before {@code Ewol.run} even: once the fonts are registered
	 * ({@code Configs.getConfigFonts()}) and the UI scale is set. A text that comes before the end waits for it, and does
	 * nothing twice. Callable from any thread.
	 * <pre>{@code
	 * Configs.getConfigFonts().set("Sans", 14);
	 * Ewol.prepareFont("Sans", "éèàçùêô", 12, 14, 20);
	 * }</pre>
	 * @param fontName the name of the font, empty for the one of the configuration; one that is not registered is passed over
	 * @param characters the letters needed beside the ones of ASCII, always there; the others are added when a text shows them
	 * @param sizes the sizes in logical pixels, the one of the configuration when there is none
	 * @return ends once nothing that takes long is left (the letters added to a font already shown come at the next turn of the
	 *         window); a font that cannot be used ends it too (the log says why at the first text)
	 */
	public static CompletableFuture<Void> prepareFont(final String fontName, final String characters, final int... sizes) {
		init();
		final ConfigFont fonts = Configs.getConfigFonts();
		final String name = fontName.isEmpty() ? fonts.getName() : fontName;
		if (!fonts.has(name)) {
			LOGGER.warn("The font '{}' is not registered (Configs.getConfigFonts().add): it cannot be prepared", name);
			return CompletableFuture.completedFuture(null);
		}
		final int[] wanted = sizes.length == 0 ? new int[] { fonts.getSize() } : sizes;
		return CompletableFuture.allOf(IntStream.of(wanted)
				.mapToObj(size -> ResourceTexturedFont.prepare(ResourceTexturedFont.sized(fonts.getFontUri(name), size, uiScale, 0), characters))
				.toArray(CompletableFuture[]::new));
	}

	/**
	 * Keep on disk what ewol draws once and shows again at the next start (the letters of the fonts, the pictures of the SVG
	 * icons), under the cache folder of the user: {@code atriasoft/ewol} in {@code $XDG_CACHE_HOME} or {@code ~/.cache}
	 * ({@code %LOCALAPPDATA%} on Windows, {@code ~/Library/Caches} on macOS). Without this call nothing is written.
	 *
	 * <p>Call it before {@link #prepareFont} and {@code Ewol.run}. The folder may be deleted at any time and is shared by the programs of the user;
	 * it stays under 128 MB. A file that is cut or that another version wrote is not read. The system property {@code ewol.cache}
	 * ({@code off}, or a folder) wins over this call.</p>
	 */
	public static void cacheOnDisk() {
		DiskCache.use();
	}

	/**
	 * {@link #cacheOnDisk()} in another folder.
	 * @param folder the folder, made when the first file is written; null to keep nothing on disk
	 */
	public static void cacheOnDisk(final Path folder) {
		DiskCache.use(folder);
	}

	/**
	 * @return the context of the application (the one {@code Ewol.run} passes to its lambda), null before it starts
	 */
	public static EwolContext getContext() {
		return EwolContext.getContext();
	}
	
	/**
	 * Name the application for the window manager: the class of the window ({@code WM_CLASS} under X11, what a taskbar
	 * and a launcher group the windows by). Call it before {@link #run}: the window does not exist yet. It sets the class
	 * only, the title of the window is the one of the {@code Window}. It is the application id of the SDL3 window (no option of
	 * the JVM is needed: the {@code --add-opens} of the AWT window is gone); see {@code Gale.setApplicationName}.
	 * @param name the name of the application, a blank one is no name
	 */
	public static void setApplicationName(final String name) {
		Gale.setApplicationName(name);
	}

	/**
	 * Give the icon of the window (title bar, taskbar, alt-tab), an SVG or a PNG, drawn at 16, 32, 48, 64, 128 and 256 px.
	 * Call it before {@link #run}; a file that cannot be read gives no icon and one warning in the log.
	 * @param icon the icon file, null for none
	 */
	public static void setIcon(final Uri icon) {
		Gale.setIcon(icon);
	}

	/**
	 * Register the resources of ewol and start its libraries (gale, esvg). {@link #run} calls it: call it yourself only
	 * to use ewol's resources before. A second call does nothing.
	 */
	public static synchronized void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		Uri.addLibrary("ewol", Ewol.class, "/resources/ewol/");
		Gale.init();
		Esvg.init();
	}

	/**
	 * Run an application: initialize ewol, create the context and run the loop, until the application ends. The
	 * application is a lambda when it needs nothing but its interface ({@code onCreate} builds it and shows it, on the UI
	 * thread, once the context is ready), the whole {@code main}:
	 * <pre>{@code
	 * public static void main(final String[] args) {
	 *     Ewol.run(args, app -> app.show(Window.create("Users").size(800, 600).content(usersScreen())));
	 * }
	 * }</pre>
	 * or an implementation of {@link EwolApplication} when it wants to hear {@code onPause}, {@code onResume},
	 * {@code onStop}... (every callback but {@code onCreate} has an empty default):
	 * <pre>{@code
	 * Ewol.run(args, new MyApplication());
	 * }</pre>
	 * <p>The main can not be in the library: on a platform without {@code main} (Android) ewol calls the start and stop
	 * functions itself, so one code serves every platform.</p>
	 * @param args the arguments of {@code main}
	 * @param application builds the interface ({@link EwolApplication#onCreate}), not null
	 * @return the exit code of the application
	 * @throws IllegalArgumentException for a null application
	 */
	public static int run(final String[] args, final EwolApplication application) {
		if (application == null) {
			throw new IllegalArgumentException("Ewol.run(args, null): give what builds the interface, "
					+ "app -> app.show(Window.create(\"Title\").content(...)), or an EwolApplication");
		}
		init();
		ETranslate.autoDetectLanguage();
		ETranslate.followSessionLanguage();
		final EwolContext context = new EwolContext(application);
		return Gale.run(context, args);
	}

	private Ewol() {}
}
