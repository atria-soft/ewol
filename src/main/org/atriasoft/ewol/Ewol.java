package org.atriasoft.ewol;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

import java.time.Duration;
import java.util.function.Consumer;

import org.atriasoft.esvg.Esvg;
import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.Gale;

/**
 * The entry point of ewol: {@link #run}, the UI scale, the debug mode, and the calls that come back to the UI thread.
 *
 * <p><b>All widget calls happen on the UI thread</b>: the thread of the loop, which runs {@code onCreate}, the input
 * and the frames (with the AWT backend, the AWT event thread). Another thread (a loader, a network client) hands its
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
	 * it. An action that throws is logged and its timer stops (as a {@code ScheduledExecutorService}).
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

	public static EwolContext getContext() {
		// TODO Auto-generated method stub
		return EwolContext.getContext();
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
	 * Run an application that needs no lifecycle callback: {@code onCreate} builds the interface and shows it, the
	 * rest is done by ewol. This is the whole {@code main}:
	 * <pre>{@code
	 * public static void main(final String[] args) {
	 *     Ewol.run(args, app -> app.show(Window.create("Users").size(800, 600).content(usersScreen())));
	 * }
	 * }</pre>
	 * Implement {@link EwolApplication} instead to hear {@code onPause}, {@code onResume}, {@code onStop}... (every
	 * callback but {@code onCreate} has an empty default).
	 * @param args the arguments of {@code main}
	 * @param onCreate builds the interface, on the UI thread, once the context is ready (not null)
	 * @return the exit code of the application
	 * @throws IllegalArgumentException for a null {@code onCreate}
	 */
	public static int run(final String[] args, final Consumer<EwolContext> onCreate) {
		if (onCreate == null) {
			throw new IllegalArgumentException("Ewol.run(args, null): give what builds the interface, "
					+ "app -> app.show(Window.create(\"Title\").content(...))");
		}
		return run((EwolApplication) onCreate::accept, args);
	}
	
	/**
	 * This is the only one things the User might done in his main();
	 * @note To answare you before you ask the question, this is really simple:
	 *       Due to the fect that the current system is multiple-platform, you "main"
	 *       Does not exist in the android platform, then ewol call other start
	 *       and stop function, to permit to have only one code
	 * @note The main can not be in the ewol, due to the fact thet is an librairy
	 * @param application just created instance of the applicationo
	 * @param args Standard args
	 * @return normal error int for the application error management
	 */
	public static int run(final EwolApplication application, final String[] args) {
		init();
		ETranslate.autoDetectLanguage();
		EwolContext context = new EwolContext(application);
		return Gale.run(context, args);
	}
	
	private Ewol() {}
}
