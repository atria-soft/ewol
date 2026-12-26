/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.testing;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.ScreenPick;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.MultiSelectPopup;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.notification.Toast;
import org.atriasoft.gale.context.ColorPickHandle;
import org.atriasoft.gale.context.ColorPickResult;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.context.DragStatus;
import org.atriasoft.gale.context.DropData;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.atriasoft.gale.window.pick.ScreenPicker;

/**
 * Drive an interface in a test, without a screen: the window is shown, laid out and given the user's clicks and keys
 * through the same path as on a screen (a click goes to the widget under the pointer, a key to the widget that has the
 * focus or to a shortcut), but nothing is drawn. It needs no display: a test runs it under {@code mvn test} as it is.
 * <pre>{@code
 * final HeadlessUi ui = HeadlessUi.show(ContactsApp::window);    // built, shown and laid out at its size
 * ui.click(ui.button("Add"));
 * ui.type("Alice").press("enter");
 * assertEquals(1, ui.find(ListView.class).getItemCount());
 * }</pre>
 * <p>{@link #show(Window)} fails (an {@link AssertionError}) when a widget is laid out smaller than its least size
 * (a widget with content at 0x0) or sticks out of its container or of the window: it would be invisible or cut on a
 * screen.
 * {@link #click(Widget)} fails when the widget can not be clicked (hidden, disabled, 0x0, scrolled out of view, or
 * another widget over it: a dialog).
 * Each action runs a frame after it: the tasks of {@code Ewol.runLater}, the timers that are due, the layout.</p>
 * <p>All calls happen on the thread of the test, which stands for the UI thread. A thread of the application that
 * hands its result over with {@code Ewol.runLater} is waited for with {@link #waitUntil(BooleanSupplier, Duration)}.</p>
 */
public final class HeadlessUi {
	/** The size of a window that does not give one. */
	public static final float DEFAULT_WIDTH = 800;
	/** The height of a window that does not give one. */
	public static final float DEFAULT_HEIGHT = 600;
	/** The time between two frames of {@link #waitFor} and {@link #waitUntil}. */
	private static final long FRAME_MILLIS = 16;

	/** The context without a screen, made by the first {@link #start()} when no context of ewol exists. */
	private static final class HeadlessContext extends GaleContext {
		/** Gale serves the requests of the grab a frame after they were made: held while true, see {@link #applyGaleGrab()}. */
		private boolean galeGrabDelayed = false;
		/** What gale's loop did with the requests it served: the pointer is grabbed from a request true to a request false. */
		private boolean galeGrabbed = false;
		/** The requests of grab gale served, in order (true: grab, false: release). */
		private final List<Boolean> served = new ArrayList<>();

		HeadlessContext(final EwolContext application) {
			super(application, new String[0]);
		}

		/** The request of grab or release made to gale ({@code grabPointerEvents}), once its loop serves it. */
		@Override
		protected void grabPointerEventsThreadGUI(final boolean status, final Vector2f forcedPosition) {
			this.galeGrabbed = status;
			this.served.add(status);
		}

		/** Gale's own state: grabbed from the request served, not from what ewol thinks. */
		@Override
		public boolean isGrabPointerEvents() {
			return this.galeGrabbed;
		}

		/** A request entered the queue of gale's loop: served at once, unless a test holds it back. */
		@Override
		protected void guiActionQueued() {
			if (!this.galeGrabDelayed) {
				processEventsGui();
			}
		}

		void delay(final boolean delayed) {
			this.galeGrabDelayed = delayed;
			if (!delayed) {
				processEventsGui();
			}
		}

		/** The loop of gale serves what was queued: a grab and a release of the pointer. */
		void apply() {
			processEventsGui();
		}

		List<Boolean> served() {
			return this.served;
		}

		@Override
		public int run() {
			return 0;
		}
	}

	/** The platform of the eyedropper, for every test (put in place of gale's by {@link #start()}). */
	private static final FakeScreenPicker PICKER = new FakeScreenPicker();

	/**
	 * {@code -Dewol.layout.check=true}: each frame lays the whole window out after what changed, and fails when a widget
	 * is then elsewhere (a widget whose {@code measure()} gives another size without a {@code requestLayout()}). An
	 * overlay that glides on the real clock has moved between the two: give the animations a clock of the test
	 * ({@code ThemeManager.setAnimationClock}).
	 */
	private static final boolean CHECK_LAYOUT = Boolean.getBoolean("ewol.layout.check");

	private final EwolContext context;
	private final Window window;
	/** The language at the last frame ({@link #CHECK_LAYOUT}). */
	private String checkedLanguage = ETranslate.getLanguage();

	private HeadlessUi(final EwolContext context, final Window window) {
		this.context = context;
		this.window = window;
	}

	/**
	 * Start ewol without a screen, once: widgets can be built from now on (a later call builds nothing). A test calls it
	 * before it builds a widget ({@code @BeforeAll}); {@link #show(Supplier)} calls it itself. Each call turns the
	 * animations of the theme off and its clock back to the real one: a test of an animation turns them on after
	 * {@code show} ({@code ThemeManager.setAnimations(true)}, {@code ThemeManager.setAnimationClock(clock)}).
	 */
	public static synchronized void start() {
		if (EwolContext.getContext() == null) {
			Ewol.init();
			new HeadlessContext(new EwolContext(application -> {}));
		}
		// what a test reads does not depend on time, nor on the test before it: the transitions of the theme are
		// instant at each start and show (a test of an animation turns them on again after, with its own clock:
		// ThemeManager.setAnimations(true), ThemeManager.setAnimationClock)
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		// the thread of the test stands for the UI thread, as the guide says: in debug (-ea) a widget changed from
		// another thread without Ewol.runLater throws; Ewol.runLater accepts tasks (a previous loop may have ended)
		UiLoop.bindUiThread(Thread.currentThread());
		// no screen to pick a color from, unless a test says so (supportScreenPick)
		PICKER.reset();
		ScreenPick.setOverride(PICKER);
		// gale applies the grab of the pointer asked by a widget at once, unless a test delays it
		if (Gale.getContext() instanceof HeadlessContext) {
			((HeadlessContext) Gale.getContext()).delay(false);
		}
	}

	/**
	 * Start ewol without a screen ({@link #start()}), build a window and show it: the method that builds the screen
	 * of the application, {@code HeadlessUi.show(ContactsApp::window)}. See {@link #show(Window)}.
	 * @param screen what builds the window (not null)
	 * @return the driver of the window
	 * @throws AssertionError when the layout cuts a widget (see {@link #checkLayout()})
	 */
	public static HeadlessUi show(final Supplier<? extends Window> screen) {
		if (screen == null) {
			throw new IllegalArgumentException("HeadlessUi.show(null): give what builds the window, HeadlessUi.show(MyApp::window)");
		}
		start();
		return show(screen.get());
	}

	/**
	 * Show a window without a screen: it becomes the window of the application, at its size ({@code Window.size(w, h)}),
	 * else {@value #DEFAULT_WIDTH} x {@value #DEFAULT_HEIGHT}, is laid out and its layout checked. A later call shows
	 * another window in place of this one. The window is built after {@link #start()}.
	 * @param window the window to show (not null)
	 * @return the driver of the window
	 * @throws IllegalArgumentException for a null window
	 * @throws AssertionError when the layout cuts a widget (see {@link #checkLayout()})
	 */
	public static synchronized HeadlessUi show(final Window window) {
		final HeadlessUi ui = showUnchecked(window);
		ui.checkLayout();
		return ui;
	}

	/**
	 * Like {@link #show(Window)}, but the layout is not checked: a window with cut widgets is shown all the same, to look at
	 * them with {@link #dump()} (the dump flags them: {@code CUT}, {@code OUT}...).
	 * @param window the window to show (not null)
	 * @return the driver of the window
	 * @throws IllegalArgumentException for a null window
	 */
	public static synchronized HeadlessUi showUnchecked(final Window window) {
		if (window == null) {
			throw new IllegalArgumentException("HeadlessUi.show(null): give the window of the screen to test, "
					+ "Window.create(\"Title\").content(...)");
		}
		start();
		final EwolContext context = EwolContext.getContext();
		if (window.getWidth() <= 0 || window.getHeight() <= 0) {
			final float scale = Ewol.getUiScale();
			context.setSize(new Vector2f(DEFAULT_WIDTH * scale, DEFAULT_HEIGHT * scale));
		}
		context.show(window);
		// a new window starts without the presses of the previous one (its last click would make this one a double click)
		context.resetIOEvent();
		final HeadlessUi ui = new HeadlessUi(context, window);
		ui.frame();
		return ui;
	}

	/**
	 * Make gale apply the grab of the pointer ({@code Widget.grabCursor}) later, as it does on a screen: it takes the
	 * request from its queue a frame after, and the moves of the free pointer queued before it are served first, as
	 * positions of the window. The release of the grab is queued the same way: gale keeps the pointer grabbed, and serves
	 * its moves as offsets, until it takes the release. While delayed, a grab or a release asked is not applied until
	 * {@link #applyGaleGrab()}; by default they are applied at once. Each {@link #start()} puts it back to at once.
	 * @param delayed true to delay it
	 * @return this driver
	 */
	public HeadlessUi delayGaleGrab(final boolean delayed) {
		headlessContext("delayGaleGrab").delay(delayed);
		return this;
	}

	/**
	 * Gale serves the grab or the release of the pointer asked while it was delayed ({@link #delayGaleGrab(boolean)}):
	 * the moves served from now on are those of a grabbed pointer, or of a free one after a release.
	 * @return this driver
	 */
	public HeadlessUi applyGaleGrab() {
		headlessContext("applyGaleGrab").apply();
		return this;
	}

	/**
	 * The requests of grab and release of the pointer that gale served so far, in order: {@code true} for a grab,
	 * {@code false} for a release. A request still held back by {@link #delayGaleGrab(boolean)} is not in it.
	 * @return a copy of the requests served
	 */
	public List<Boolean> galeGrabRequests() {
		return new ArrayList<>(headlessContext("galeGrabRequests").served());
	}

	/** The context of gale as the headless one, with a clear message when a test runs on another context. */
	private static HeadlessContext headlessContext(final String method) {
		final GaleContext gale = Gale.getContext();
		if (!(gale instanceof HeadlessContext)) {
			throw new IllegalStateException("HeadlessUi." + method + ": the context of gale is "
					+ (gale == null ? "null" : gale.getClass().getName())
					+ ", not the headless one: the grab of the pointer can only be played when HeadlessUi started the context");
		}
		return (HeadlessContext) gale;
	}

	/**
	 * @return the window shown
	 */
	public Window getWindow() {
		return this.window;
	}

	/**
	 * One frame, as the loop runs it before it draws: the tasks posted with {@code Ewol.runLater}, the timers that are
	 * due ({@code widget.every}, {@code Ewol.every}), then the layout of the window and of its pop-ups.
	 * @return this driver
	 */
	public HeadlessUi frame() {
		if (this.context.getWindow() != this.window) {
			throw new IllegalStateException("HeadlessUi: another window is shown now (" + this.context.getWindow()
					+ "), so this driver is stale: tests of a class run one after the other, never in parallel (surefire's "
					+ "default); use the HeadlessUi that HeadlessUi.show returned for the window shown");
		}
		UiLoop.frame(Clock.systemUTC(), System.nanoTime());
		this.context.layoutFrame();
		if (HeadlessUi.CHECK_LAYOUT) {
			final String language = ETranslate.getLanguage();
			if (Objects.equals(language, this.checkedLanguage)) {
				checkAgainstWholeLayout();
			}
			// a widget sees another language when it is drawn, and asks then for its layout: at the next frame
			this.checkedLanguage = language;
		}
		WidgetInternals.systemRegenerateDisplay(this.window);
		return this;
	}

	/** Where a widget is, and the size it wants. */
	private record Place(Vector2f size, Vector2f origin, Vector2f least) {
		/**
		 * Whether another layout gives the same, to a pixel: the width of a text varies by the kerning with what was drawn
		 * before, and a widget rounds it up.
		 */
		boolean isSame(final Place other) {
			return other != null && isNear(this.size, other.size) && isNear(this.origin, other.origin)
					&& isNear(this.least, other.least);
		}

		private static boolean isNear(final Vector2f one, final Vector2f other) {
			return Math.abs(one.x() - other.x()) <= 1.0f && Math.abs(one.y() - other.y()) <= 1.0f;
		}

		@Override
		public String toString() {
			return this.size + " at " + this.origin + ", least " + this.least;
		}
	}

	/** The rectangle and the least size of each widget shown, from a widget down. */
	private static void noteLayout(final Widget widget, final Map<Widget, Place> out) {
		if (widget == null || !widget.isVisible()) {
			return;
		}
		out.put(widget, new Place(widget.getSize(), widget.getOrigin(), widget.getMeasuredMinSize()));
		for (final Widget child : WidgetInternals.treeChildren(widget)) {
			noteLayout(child, out);
		}
	}

	/** The layout of what changed gives the places a layout of the whole window gives. */
	private void checkAgainstWholeLayout() {
		final Map<Widget, Place> local = new IdentityHashMap<>();
		noteLayout(this.window, local);
		this.context.forceRedrawAll();
		this.context.layoutFrame();
		final Map<Widget, Place> whole = new IdentityHashMap<>();
		noteLayout(this.window, whole);
		final List<String> wrong = new ArrayList<>();
		whole.forEach((widget, place) -> {
			if (!place.isSame(local.get(widget))) {
				wrong.add(widget.getClass().getName() + " #" + widget.getUid() + ": " + local.get(widget)
						+ ", and with a layout of the whole window: " + place);
			}
		});
		if (!wrong.isEmpty()) {
			throw new AssertionError("HeadlessUi: the layout of what changed is not the one of the whole window (a widget "
					+ "changed the size it wants without requestLayout()?):\n  " + String.join("\n  ", wrong));
		}
	}

	/**
	 * Resize the window, as the user does by dragging its corner, then run one frame: the window and its pop-ups are laid
	 * out again at the new size.
	 * @param width the new width, in logical pixels (multiplied by the UI scale)
	 * @param height the new height, in logical pixels
	 * @return this driver
	 */
	public HeadlessUi resize(final float width, final float height) {
		final float scale = Ewol.getUiScale();
		this.context.setSize(new Vector2f(width * scale, height * scale));
		this.context.forceRedrawAll();
		return frame();
	}

	/**
	 * Run the frames of a while, in real time (a toast that goes after its delay, a timer of a widget).
	 * @param time how long
	 * @return this driver
	 */
	public HeadlessUi waitFor(final Duration time) {
		final long end = System.nanoTime() + time.toNanos();
		do {
			sleepOneFrame();
			frame();
		} while (System.nanoTime() - end < 0);
		return this;
	}

	/**
	 * Run frames until a condition holds: the result of a thread of the application, handed over with
	 * {@code Ewol.runLater}, has arrived.
	 * @param condition what is waited for (read on the thread of the test, between two frames)
	 * @param timeout how long to wait at most
	 * @return this driver
	 * @throws AssertionError when the condition does not hold within the timeout
	 */
	public HeadlessUi waitUntil(final BooleanSupplier condition, final Duration timeout) {
		return waitUntil(condition, timeout, "the condition");
	}

	/**
	 * Run frames until a condition holds, as {@link #waitUntil(BooleanSupplier, Duration)}, the failure naming what was
	 * waited for.
	 * @param condition what is waited for (read on the thread of the test, between two frames)
	 * @param timeout how long to wait at most
	 * @param what what the condition says, for the failure: {@code "the contacts are loaded"}
	 * @return this driver
	 * @throws AssertionError when the condition does not hold within the timeout, naming {@code what} and the timeout
	 */
	public HeadlessUi waitUntil(final BooleanSupplier condition, final Duration timeout, final String what) {
		final long start = System.nanoTime();
		final long end = start + timeout.toNanos();
		frame();
		while (!condition.getAsBoolean()) {
			if (System.nanoTime() - end > 0) {
				throw new AssertionError("HeadlessUi.waitUntil: " + what + " did not hold after "
						+ Duration.ofNanos(System.nanoTime() - start).toMillis() + " ms (the timeout is " + timeout
						+ "); the result of a thread of the application must be handed over with Ewol.runLater");
			}
			sleepOneFrame();
			frame();
		}
		return this;
	}

	/**
	 * Give back what a test may have changed in the state shared by the whole process: the theme (back to the default,
	 * without the styles of the application), the UI scale (1) and the language (detected again). Call it in
	 * {@code @AfterEach} of a test that changes one of them. A path set with {@code Uri.setApplication} stays: set it
	 * again in the next test that needs another one.
	 */
	public static void reset() {
		Ewol.setUiScale(1.0f);
		ThemeManager.reset();
		ETranslate.setLanguage(null);
	}

	private static void sleepOneFrame() {
		try {
			Thread.sleep(FRAME_MILLIS);
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("HeadlessUi: interrupted while waiting", ex);
		}
	}

	/**
	 * A click of the left button at the center of a widget, given to the window as the mouse gives it: it goes to the
	 * widget under the pointer. After the click the pointer state is reset: two clicks are never one double click,
	 * and the widget under the pointer gets a {@code KeyStatus.abort} (never a {@code leave}, even when the test then
	 * hovers another widget), and no widget stays hovered ({@code isHovered()}). A test of a hover calls
	 * {@link #hover(Widget)} after its clicks.
	 * @param widget the widget to click (it, or a widget inside it, must be under its center)
	 * @return this driver
	 * @throws AssertionError when the widget is hidden, disabled, not laid out, scrolled out of the view of a scroll
	 *         view ({@link #scrollTo(Widget)} shows it), or under another widget (a dialog)
	 */
	public HeadlessUi click(final Widget widget) {
		return clicks(widget, 1);
	}

	/**
	 * A double click of the left button at the center of a widget (a list activates its row).
	 * @param widget the widget to click
	 * @return this driver
	 * @throws AssertionError when the widget is hidden, not laid out, or under another widget
	 */
	public HeadlessUi doubleClick(final Widget widget) {
		return clicks(widget, 2);
	}

	/**
	 * A click of the middle button at the center of a widget (a tab that closes).
	 * @param widget the widget to click
	 * @return this driver
	 * @throws AssertionError when the widget is hidden, disabled, not laid out, or under another widget
	 */
	public HeadlessUi middleClick(final Widget widget) {
		frame();
		final Vector2f center = clickable(widget);
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 2, center, KeyStatus.down);
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 2, center, KeyStatus.up);
		this.context.resetIOEvent();
		return frame();
	}

	/**
	 * Move the pointer onto the center of a widget and leave it there, as the user rests the mouse: a tooltip or a
	 * popover of the widget shows after its delay, which {@link #waitFor(Duration)} lets pass
	 * ({@code TooltipManager.SHOW_DELAY_SECONDS}), and the widget is hovered meanwhile.
	 * @param widget the widget to rest on (it, or a widget inside it, must be under its center)
	 * @return this driver
	 * @throws AssertionError when the widget is hidden, disabled, not laid out, scrolled out of view, or under another
	 *         widget, as for {@link #click(Widget)}
	 */
	public HeadlessUi hover(final Widget widget) {
		frame();
		final Vector2f center = clickable(widget);
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 0, center, KeyStatus.move);
		return frame();
	}

	/**
	 * The mouse cursor the window shows now: the one of the widget under the pointer, or of the widget the button
	 * holds during a drag, else the arrow (see {@code Widget.cursor(Cursor)}).
	 * @return the cursor
	 */
	public Cursor cursor() {
		return this.context.getCursor();
	}

	/**
	 * Move the pointer, with no button down, to a position of the window ({@code widget.getOrigin()} and
	 * {@code getSize()} give the pixels of a widget), then run a frame. The cursor follows ({@link #cursor()}).
	 * @param point the position, in pixels of the window (the origin at the bottom left)
	 * @return this driver
	 */
	public HeadlessUi pointerMove(final Vector2f point) {
		frame();
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 0, point, KeyStatus.move);
		return frame();
	}

	/**
	 * Press the left button at a position of the window, then run a frame. The widget under the pointer holds the
	 * button until {@link #pointerUp(Vector2f)}.
	 * @param point the position, in pixels of the window
	 * @return this driver
	 */
	public HeadlessUi pointerDown(final Vector2f point) {
		frame();
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.down);
		return frame();
	}

	/**
	 * Move the pointer with the left button down (a drag in progress), then run a frame.
	 * @param point the position, in pixels of the window
	 * @return this driver
	 */
	public HeadlessUi pointerDrag(final Vector2f point) {
		frame();
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.move);
		return frame();
	}

	/**
	 * Release the left button at a position of the window, then run a frame.
	 * @param point the position, in pixels of the window
	 * @return this driver
	 */
	public HeadlessUi pointerUp(final Vector2f point) {
		this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.up);
		return frame();
	}

	/**
	 * A whole drag: the pointer goes to a position, the left button goes down, the pointer moves to another position
	 * and the button goes up.
	 * @param from where the button goes down, in pixels of the window
	 * @param to where it goes up
	 * @return this driver
	 */
	public HeadlessUi drag(final Vector2f from, final Vector2f to) {
		pointerMove(from);
		pointerDown(from);
		pointerDrag(to);
		return pointerUp(to);
	}

	/**
	 * Release the left button with Control held (a drop that copies, where the target copies), then run a frame.
	 * @param point the position, in pixels of the window
	 * @return this driver
	 */
	public HeadlessUi pointerUpWithCtrl(final Vector2f point) {
		final KeySpecial special = new KeySpecial();
		special.setCtrlLeft(true);
		this.context.onPointer(special, KeyType.mouse, 1, point, KeyStatus.up);
		return frame();
	}

	/**
	 * Whether a drag and drop of the user is in progress (the ghost follows the pointer).
	 * @return true while dragging
	 */
	public boolean isDragging() {
		return getWindow().getDragManager().isDragging();
	}

	/**
	 * Files dragged from another program and dropped at a position of the window, as the window system sends them:
	 * they enter, move over the position, and drop (only when the target under the pointer takes files).
	 * @param point the position, in pixels of the window
	 * @param files the files
	 * @return true when a target took them
	 */
	public boolean dropFiles(final Vector2f point, final List<Path> files) {
		return dropExternal(point, DropData.SOME_FILES, DropData.ofFiles(files));
	}

	/**
	 * Text dragged from another program and dropped at a position of the window (see {@link #dropFiles}).
	 * @param point the position, in pixels of the window
	 * @param text the text
	 * @return true when a target took it
	 */
	public boolean dropText(final Vector2f point, final String text) {
		return dropExternal(point, DropData.SOME_TEXT, DropData.ofText(text));
	}

	/**
	 * Something of another program dragged over a position of the window, not dropped: it enters and moves there.
	 * {@link #endExternalDrag()} makes it leave.
	 * @param point the position, in pixels of the window
	 * @param files true for files, false for text
	 * @return whether the target under the pointer takes it (the answer given to the window system)
	 */
	public boolean externalDragOver(final Vector2f point, final boolean files) {
		frame();
		final DropData data = files ? DropData.SOME_FILES : DropData.SOME_TEXT;
		this.context.onExternalDrag(DragStatus.ENTER, point, data);
		this.context.onExternalDrag(DragStatus.OVER, point, data);
		frame();
		return getWindow().getDragManager().isExternalAccepted();
	}

	/**
	 * The thing dragged from another program leaves the window (see {@link #externalDragOver}).
	 * @return this driver
	 */
	public HeadlessUi endExternalDrag() {
		this.context.onExternalDrag(DragStatus.LEAVE, Vector2f.ZERO, DropData.SOME_TEXT);
		return frame();
	}

	private boolean dropExternal(final Vector2f point, final DropData some, final DropData data) {
		frame();
		this.context.onExternalDrag(DragStatus.ENTER, point, some);
		this.context.onExternalDrag(DragStatus.OVER, point, some);
		final boolean accepted = getWindow().getDragManager().isExternalAccepted();
		if (accepted) {
			this.context.onExternalDrag(DragStatus.DROP, point, data);
		} else {
			this.context.onExternalDrag(DragStatus.LEAVE, point, some);
		}
		frame();
		return accepted;
	}

	/**
	 * Scroll the scroll views a widget is in, as the user does with the wheel, until the widget is visible (the least
	 * that shows it). A list or a tree scrolls to a row by itself ({@link #select(ListView, Object)}).
	 * @param widget a widget in a {@code ScrollView}
	 * @return this driver
	 * @throws AssertionError when the widget is hidden or not in the window shown
	 */
	public HeadlessUi scrollTo(final Widget widget) {
		frame();
		checkShown(widget);
		for (Widget it = parentOf(widget); it != null; it = parentOf(it)) {
			if (it instanceof final ScrollView view) {
				view.scrollToShow(widget);
				frame();
			}
		}
		return this;
	}

	/**
	 * A click of the left button at a position of the window, where no widget center is right (the border of a
	 * column header, a row of a table). The next click is a new one, not a double click.
	 * @param point the position, in pixels of the window (the origin at the bottom left)
	 * @return this driver
	 */
	public HeadlessUi click(final Vector2f point) {
		frame();
		return clickAt(point, 1);
	}

	/**
	 * A click of the left button at a position of the window with keys held: Ctrl+click and Shift+click (the choice of
	 * a list, a tree or a table).
	 * @param point the position, in pixels of the window
	 * @param modifiers the keys held, joined by {@code +}: {@code ctrl}, {@code shift}, {@code alt}, {@code meta}
	 * @return this driver
	 * @throws IllegalArgumentException for another word
	 * @see #click(Vector2f)
	 */
	public HeadlessUi click(final Vector2f point, final String modifiers) {
		final KeySpecial special = new KeySpecial();
		for (final String word : modifiers.split("\\+")) {
			switch (word.trim().toLowerCase(Locale.ROOT)) {
			case "ctrl" -> special.setCtrlLeft(true);
			case "shift" -> special.setShiftLeft(true);
			case "alt" -> special.setAltLeft(true);
			case "meta" -> special.setMetaLeft(true);
			default -> throw new IllegalArgumentException("HeadlessUi.click: \"" + word + "\" is no key held, use ctrl, shift, alt or meta");
			}
		}
		frame();
		this.context.onPointer(special, KeyType.mouse, 1, point, KeyStatus.down);
		this.context.onPointer(special, KeyType.mouse, 1, point, KeyStatus.up);
		this.context.resetIOEvent();
		return frame();
	}

	/**
	 * A double click of the left button at a position of the window.
	 * @param point the position, in pixels of the window
	 * @return this driver
	 * @see #click(Vector2f)
	 */
	public HeadlessUi doubleClick(final Vector2f point) {
		frame();
		return clickAt(point, 2);
	}

	private HeadlessUi clicks(final Widget widget, final int count) {
		frame();
		final Vector2f center = clickable(widget);
		return clickAt(center, count);
	}

	private HeadlessUi clickAt(final Vector2f point, final int count) {
		for (int iii = 0; iii < count; iii++) {
			this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.down);
			this.context.onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.up);
		}
		// the next click is a new one, whatever the time between them (the mouse would make it a double click)
		this.context.resetIOEvent();
		return frame();
	}

	/** @return the center of a widget the user can click, in the coordinates of the window */
	private Vector2f clickable(final Widget widget) {
		checkShown(widget);
		final Vector2f size = widget.getSize();
		final Vector2f origin = widget.getOrigin();
		final Vector2f center = new Vector2f(origin.x() + size.x() * 0.5f, origin.y() + size.y() * 0.5f);
		checkVisible(widget, center);
		checkHit(widget, center);
		return center;
	}

	/** Fail when a point of a widget is out of the window, or out of the view of a scroll view around it. */
	private void checkVisible(final Widget widget, final Vector2f point) {
		final Vector2f windowSize = this.window.getSize();
		if (point.x() < 0 || point.y() < 0 || point.x() > windowSize.x() || point.y() > windowSize.y()) {
			throw new AssertionError("HeadlessUi: " + describe(widget) + " can not be clicked: it is out of the window ("
					+ point + " in a window of " + windowSize.x() + "x" + windowSize.y() + "): a bigger window, or a "
					+ "scroll view, would show it");
		}
		for (Widget it = parentOf(widget); it != null; it = parentOf(it)) {
			if (it instanceof final ScrollView view) {
				final Vector2f origin = view.getOrigin();
				final Vector2f size = view.getSize();
				if (point.x() < origin.x() || point.y() < origin.y() || point.x() > origin.x() + size.x()
						|| point.y() > origin.y() + size.y()) {
					throw new AssertionError("HeadlessUi: " + describe(widget) + " can not be clicked: it is scrolled "
							+ "out of the view of " + describe(view) + "; scroll to it first, ui.scrollTo(widget)");
				}
			}
		}
	}

	/** Fail when a widget can not be clicked at all: null, hidden, out of the window shown, or laid out empty. */
	private void checkShown(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("HeadlessUi.click(null): give the widget to click (find(...), button(...))");
		}
		for (Widget it = widget; it != null; it = parentOf(it)) {
			if (!it.isVisible()) {
				throw new AssertionError("HeadlessUi: " + describe(widget) + " can not be clicked: "
						+ (it == widget ? "it is hidden" : describe(it) + " around it is hidden"));
			}
		}
		if (widget.getWindow() != this.window && !isShownOverlayContent(widget)) {
			throw new AssertionError("HeadlessUi: " + describe(widget) + " is not in the window shown");
		}
		if (widget.isDisabled()) {
			throw new AssertionError("HeadlessUi: " + describe(widget) + " can not be clicked: it is disabled"
					+ (widget.isSelfDisabled() ? "" : " (by a widget around it)") + ", the user's click does nothing");
		}
		final Vector2f size = widget.getSize();
		if (size.x() <= 0 || size.y() <= 0) {
			throw new AssertionError("HeadlessUi: " + describe(widget) + " can not be clicked: it is laid out at "
					+ size.x() + "x" + size.y() + " (its parent gives it no room: grow(), stretch() or a size would)");
		}
	}

	/** Fail when the click at a point of the window would not reach a widget (or something inside it). */
	private void checkHit(final Widget widget, final Vector2f point) {
		final Widget hit = WidgetInternals.getWidgetAtPos(this.window, point);
		// a popover that closes on an outside click takes every click of the window, then gives it to its content: the
		// point must be on the content (a click outside it closes the popover, it reaches nobody)
		final boolean inPopoverContent = hit instanceof final Popover popover && popover.getContent() != null
				&& isInside(widget, popover.getContent()) && contains(popover.getContent(), point);
		// a press on the anchor of a popover that closes on it: the user's click, the popover takes it
		final boolean onAnchor = hit instanceof final Popover popover && popover.closesOnAnchorPress(point);
		if (!inPopoverContent && !onAnchor && !isInside(hit, widget)) {
			final String why;
			if (hit != null) {
				why = describe(hit) + " is over it";
			} else if (WidgetInternals.treeChildren(this.window).size() > 1) {
				why = "a pop-up is open over the window (a dialog, a menu) and takes the click";
			} else {
				why = "nothing takes the click at its center";
			}
			throw new AssertionError("HeadlessUi: " + describe(widget) + " can not be clicked: " + why + " (" + point
					+ " in the window)");
		}
	}

	/**
	 * Choose an item of a list as the user does: the list scrolls to its row, the row is clicked, and the list tells
	 * its {@code onSelect} listeners. A setter ({@code setSelectedItem}) tells nobody: in a test, act as the user.
	 * @param list the list shown
	 * @param item an item of the list (equal to one of {@code list.getItems()})
	 * @param <T> the type of the items
	 * @return this driver
	 * @throws AssertionError when the item is not in the list, or the list can not be clicked
	 */
	public <T> HeadlessUi select(final ListView<T> list, final T item) {
		rowOf(list, list.getItems(), item);
		return clickRow(list, item, item, 1);
	}

	/**
	 * Activate an item of a list as the user does, with a double click on its row: the item is selected and the
	 * {@code onActivate} listeners run.
	 * @param list the list shown
	 * @param item an item of the list
	 * @param <T> the type of the items
	 * @return this driver
	 * @throws AssertionError when the item is not in the list, or the list can not be clicked
	 */
	public <T> HeadlessUi activate(final ListView<T> list, final T item) {
		rowOf(list, list.getItems(), item);
		return clickRow(list, item, item, 2);
	}

	/**
	 * Choose a node of a tree as the user does: the tree scrolls to its row and the row is clicked ({@code onSelect}).
	 * Expand the nodes above it first: a node under a collapsed one is not shown.
	 * @param tree the tree shown
	 * @param node a node of the tree
	 * @param <T> the type of the data of the nodes
	 * @return this driver
	 * @throws AssertionError when the node is not shown, or the tree can not be clicked
	 */
	public <T> HeadlessUi select(final TreeView<T> tree, final TreeNode<T> node) {
		return clickRow(tree, node, node, 1);
	}

	/**
	 * Activate a node of a tree as the user does, with a double click on its row: it is selected, expanded or
	 * collapsed, and the {@code onActivate} listeners run.
	 * @param tree the tree shown
	 * @param node a node of the tree
	 * @param <T> the type of the data of the nodes
	 * @return this driver
	 * @throws AssertionError when the node is not shown, or the tree can not be clicked
	 */
	public <T> HeadlessUi activate(final TreeView<T> tree, final TreeNode<T> node) {
		return clickRow(tree, node, node, 2);
	}

	/**
	 * Choose a value of a {@code Select} as the user does: a click opens its list (if it is not open), then a click
	 * on the row of the value ({@code onChange}).
	 * @param select the select shown
	 * @param value one of {@code select.getItems()}
	 * @param <T> the type of the values
	 * @return this driver
	 * @throws AssertionError when the value is not one of the items, or the select can not be clicked
	 */
	public <T> HeadlessUi select(final Select<T> select, final T value) {
		final int index = rowOf(select, select.getItems(), value);
		if (!select.isPopupOpen()) {
			click(select);
		}
		if (!select.isPopupOpen()) {
			throw new AssertionError("HeadlessUi: a click on " + describe(select) + " did not open its list");
		}
		return clickRow(find(SelectPopup.class), value, Integer.valueOf(index), 1);
	}

	/**
	 * Toggle an option of a {@code MultiSelect} as the user does: the list opens with the Down key (if it is not open:
	 * a click would land on a chip, whose cross removes it), then a click on the row of the option, which stays open
	 * ({@code onChange}). The option must be in the list now (the search typed filters it).
	 * @param select the multiple select shown
	 * @param value the value of one of its options
	 * @param <T> the type of the values
	 * @return this driver
	 * @throws AssertionError when no option has that value, the list does not show it, or the select can not be used
	 */
	public <T> HeadlessUi toggle(final MultiSelect<T> select, final T value) {
		int index = -1;
		final List<MultiSelect.Option<T>> options = select.getOptions();
		for (int iii = 0; iii < options.size(); iii++) {
			if (options.get(iii).value().equals(value)) {
				index = iii;
				break;
			}
		}
		if (index < 0) {
			throw new AssertionError("HeadlessUi: " + describe(select) + " has no option for " + value);
		}
		if (!select.isPopupOpen()) {
			frame();
			checkShown(select);
			select.requestFocus();
			press("down");
		}
		if (!select.isPopupOpen()) {
			throw new AssertionError("HeadlessUi: the Down key on " + describe(select) + " did not open its list");
		}
		return clickRow(find(MultiSelectPopup.class), value, Integer.valueOf(index), 1);
	}

	/**
	 * Check a radio of a group as the user does, with a click on it ({@code onChange}).
	 * @param group the group shown
	 * @param value one of the values of the radios
	 * @param <T> the type of the values
	 * @return this driver
	 * @throws AssertionError when no radio has that value, or the radio can not be clicked
	 */
	public <T> HeadlessUi select(final RadioGroup<T> group, final T value) {
		final int index = rowOf(group, group.getValues(), value);
		return click(group.getRadioButtons().get(index));
	}

	private static int rowOf(final Widget list, final List<?> items, final Object item) {
		final int index = items.indexOf(item);
		if (index < 0) {
			throw new AssertionError("HeadlessUi: " + describe(list) + " has no item " + item + "; its items: "
					+ items);
		}
		return index;
	}

	/** Scroll a list to a row and click it {@code count} times. */
	private HeadlessUi clickRow(final Widget list, final Object what, final Object row, final int count) {
		frame();
		checkShown(list);
		final Vector2f point = WidgetInternals.rowClickPoint(list, row);
		if (point == null) {
			throw new AssertionError("HeadlessUi: " + describe(list) + " shows no row for " + what
					+ (list instanceof TreeView ? " (a node is shown when every node above it is expanded)" : ""));
		}
		checkVisible(list, point);
		checkHit(list, point);
		return clickAt(point, count);
	}

	private boolean isShownOverlayContent(final Widget widget) {
		// the content of a popover is drawn by the window without being its child
		return widget.getWindow() == null && this.window.getPopoverManager().hasActivePopovers();
	}

	private static Widget parentOf(final Widget widget) {
		return WidgetInternals.parentOf(widget);
	}

	/** @return whether a point of the window is on the rectangle of a widget */
	private static boolean contains(final Widget widget, final Vector2f point) {
		final Vector2f origin = widget.getOrigin();
		final Vector2f size = widget.getSize();
		return point.x() >= origin.x() && point.x() <= origin.x() + size.x()
				&& point.y() >= origin.y() && point.y() <= origin.y() + size.y();
	}

	private static boolean isInside(final Widget hit, final Widget widget) {
		for (Widget it = hit; it != null; it = parentOf(it)) {
			if (it == widget) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Characters typed on the keyboard: they go to the widget that has the focus (click a field first, or
	 * {@code field.requestFocus()}).
	 * @param text what is typed
	 * @return this driver
	 */
	public HeadlessUi type(final String text) {
		for (int iii = 0; iii < text.length(); iii++) {
			final char value = text.charAt(iii);
			this.context.onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, value, KeyStatus.down);
			this.context.onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, value, KeyStatus.up);
		}
		return frame();
	}

	/**
	 * A key pressed and released, with its modifiers, written as a shortcut: {@code "enter"}, {@code "escape"},
	 * {@code "tab"}, {@code "shift+tab"}, {@code "down"}, {@code "ctrl+s"}, {@code "F5"}. It goes where the key of a
	 * keyboard goes: the shortcuts of the window, then the widget that has the focus and its own shortcuts.
	 * @param keys the key and its modifiers, joined by {@code +}
	 * @return this driver
	 * @throws IllegalArgumentException when the text names no key
	 */
	public HeadlessUi press(final String keys) {
		final EventShortCut key = EventShortCut.parseOrThrow("HeadlessUi.press(\"" + keys + "\")", keys);
		final KeyKeyboard type = key.keyboardMoveValue() == KeyKeyboard.UNKNOWN ? KeyKeyboard.CHARACTER
				: key.keyboardMoveValue();
		this.context.onKeyboard(new KeySpecial(key.specialKey()), type, key.unicodeValue(), KeyStatus.down);
		this.context.onKeyboard(new KeySpecial(key.specialKey()), type, key.unicodeValue(), KeyStatus.up);
		return frame();
	}

	/**
	 * Choose an item of the menu that is open (a menu of a {@code MenuBar} the test opened with
	 * {@code click(button("File"))}, a context menu), as the user does with the keyboard: Down until the item is
	 * highlighted, then Enter. Disabled items are passed over, as they are by the keys.
	 * @param text the text of the item
	 * @return this driver
	 * @throws AssertionError when no menu is open, or when it has no enabled item of that text
	 */
	public HeadlessUi selectMenuItem(final String text) {
		final Menu menu = find(Menu.class);
		final List<MenuItem> items = menu.getItems();
		// one Down per item reaches every item that can be used: no more
		for (int tried = 0; tried <= items.size(); tried++) {
			final MenuItem item = menu.getHighlightedItem();
			if (item != null && text.equals(item.getText())) {
				return press("enter");
			}
			press("down");
		}
		final List<String> names = new ArrayList<>();
		boolean disabled = false;
		for (final MenuItem item : items) {
			disabled |= item.getText().equals(text) && item.isDisabled();
			names.add("\"" + item.getText() + (item.isDisabled() ? "\" (disabled)" : "\""));
		}
		throw new AssertionError("HeadlessUi: the open menu has no enabled item \"" + text + "\" ("
				+ (disabled ? "it is disabled, and the keys pass over a disabled item" : "no item reads so")
				+ "); its items: " + names);
	}

	/**
	 * @return the widget that has the keyboard focus, null when none has it
	 */
	public Widget getFocusedWidget() {
		return this.context.getFocusedWidget();
	}

	/**
	 * The first widget of a type that is shown: in the tooltip and the popovers first, then in the pop-up on top (a
	 * dialog, a menu), then below, then in the window; inside a widget, in the order of its children.
	 * @param type the class of the widget
	 * @param <W> the class of the widget
	 * @return the widget
	 * @throws AssertionError when no widget of that type is shown
	 */
	public <W extends Widget> W find(final Class<W> type) {
		return first(type, widget -> true, "");
	}

	/**
	 * The first widget of a type that is shown and matches, in the order of {@link #find(Class)}.
	 * @param type the class of the widget
	 * @param test what it must match
	 * @param <W> the class of the widget
	 * @return the widget
	 * @throws AssertionError when no such widget is shown
	 */
	public <W extends Widget> W find(final Class<W> type, final Predicate<? super W> test) {
		return first(type, test, " that matches");
	}

	private <W extends Widget> W first(final Class<W> type, final Predicate<? super W> test, final String matches) {
		final List<W> all = findAll(type, test);
		if (all.isEmpty()) {
			throw new AssertionError("HeadlessUi: no " + type.getSimpleName() + matches + " is shown in the window \""
					+ this.window.getTitle() + "\" nor in its pop-ups");
		}
		return all.get(0);
	}

	/**
	 * Every widget of a type that is shown, in the order of {@link #find(Class)}.
	 * @param type the class of the widget
	 * @param <W> the class of the widget
	 * @return the widgets, maybe none
	 */
	public <W extends Widget> List<W> findAll(final Class<W> type) {
		return findAll(type, widget -> true);
	}

	/**
	 * Every widget of a type that is shown and matches, in the order of {@link #find(Class)}. A hidden widget is not
	 * there: {@code findAll(...).isEmpty()} tells that a widget is not shown (an empty {@code Label.error} is hidden).
	 * @param type the class of the widget
	 * @param test what it must match
	 * @param <W> the class of the widget
	 * @return the widgets, maybe none
	 */
	public <W extends Widget> List<W> findAll(final Class<W> type, final Predicate<? super W> test) {
		final List<W> out = new ArrayList<>();
		final List<Widget> layers = new ArrayList<>(WidgetInternals.treeChildren(this.window));
		// the pop-up on top first
		Collections.reverse(layers);
		// the tooltip and the popovers are over all of them
		final List<Widget> over = new ArrayList<>();
		for (final Popover popover : this.window.getPopoverManager().getActivePopovers()) {
			if (popover.getContent() != null) {
				over.add(popover.getContent());
			}
		}
		Collections.reverse(over);
		if (this.window.getTooltipManager().getFrame() != null && this.window.getTooltipManager().isShown()) {
			over.add(0, this.window.getTooltipManager().getFrame());
		}
		layers.addAll(0, over);
		for (final Widget layer : layers) {
			collect(layer, type, test, out);
		}
		return out;
	}

	private static <W extends Widget> void collect(final Widget root, final Class<W> type, final Predicate<? super W> test,
			final List<W> out) {
		if (root == null || !root.isVisible()) {
			return;
		}
		if (type.isInstance(root) && test.test(type.cast(root))) {
			out.add(type.cast(root));
		}
		for (final Widget child : WidgetInternals.treeChildren(root)) {
			collect(child, type, test, out);
		}
	}

	/**
	 * The widget of a type that is shown and has an id, given with {@code widget.id("save")} (or {@code setId}), in the
	 * order of {@link #find(Class)}.
	 * @param type the class of the widget ({@code Widget.class} for any)
	 * @param id the id of the widget
	 * @param <W> the class of the widget
	 * @return the widget
	 * @throws AssertionError when no shown widget of that type has that id; the message lists the ids shown
	 * @throws IllegalArgumentException when the id is null
	 */
	public <W extends Widget> W findById(final Class<W> type, final String id) {
		if (id == null) {
			throw new IllegalArgumentException("HeadlessUi.findById(" + type.getSimpleName()
					+ ".class, null): give the id set with id(\"...\")");
		}
		final List<W> all = findAll(type, widget -> id.equals(widget.getId()));
		if (all.isEmpty()) {
			final List<String> ids = new ArrayList<>();
			for (final Widget widget : findAll(Widget.class)) {
				if (widget.getId() != null && !widget.getId().isEmpty()) {
					ids.add(widget.getClass().getSimpleName() + " '" + widget.getId() + "'");
				}
			}
			throw new AssertionError("HeadlessUi: no " + type.getSimpleName() + " with the id \"" + id + "\" is shown "
					+ "(a hidden widget is not); the ids of the widgets shown: " + ids);
		}
		return all.get(0);
	}

	/**
	 * The toasts shown now ({@code Toast.info(title, text).show()}...), the oldest first: a test reads
	 * {@code getTitle()} and {@code getDescription()}. A toast leaves after its duration ({@link #waitFor(Duration)}).
	 * @return the toasts, maybe none
	 */
	public List<Toast> toasts() {
		return this.window.notifications().getToasts();
	}

	/**
	 * Say whether the platform can pick a color anywhere on the screen (the eyedropper of the color picker): not by
	 * default, so that a test that does not look at it is not shown one. {@link #start()} (so {@code show}) puts it back
	 * to not supported: call this after {@code show}, before the popup of the picker opens.
	 * @param supported true to play a platform that can pick
	 * @return this driver
	 */
	public HeadlessUi supportScreenPick(final boolean supported) {
		PICKER.supported = supported;
		return frame();
	}

	/**
	 * @return true while a pick of a color from the screen waits for the user (the eyedropper is active)
	 */
	public boolean isScreenPickPending() {
		return PICKER.isPending();
	}

	/**
	 * The user picks a color on the screen: the pick that waits ends with it, then one frame runs.
	 * @param color the color picked
	 * @return this driver
	 * @throws IllegalStateException when no pick waits
	 */
	public HeadlessUi pickScreenColor(final Color color) {
		PICKER.answer(ColorPickResult.picked(color));
		return frame();
	}

	/**
	 * The user gives the pick up on the screen (Escape in the picker of the desktop): the pick that waits ends cancelled,
	 * then one frame runs.
	 * @return this driver
	 * @throws IllegalStateException when no pick waits
	 */
	public HeadlessUi cancelScreenPick() {
		PICKER.answer(ColorPickResult.cancelled());
		return frame();
	}

	/**
	 * The pick fails (the portal answers an error): the pick that waits ends failed, then one frame runs.
	 * @param message what went wrong
	 * @return this driver
	 * @throws IllegalStateException when no pick waits
	 */
	public HeadlessUi failScreenPick(final String message) {
		PICKER.answer(ColorPickResult.failed(message));
		return frame();
	}

	/**
	 * The platform of a test, for the eyedropper: it answers when the test says so. Not supported until
	 * {@link #supportScreenPick(boolean)}.
	 */
	private static final class FakeScreenPicker implements ScreenPicker {
		volatile boolean supported = false;
		private Consumer<ColorPickResult> pending = null;

		@Override
		public boolean isSupported() {
			return this.supported;
		}

		@Override
		public synchronized ColorPickHandle pick(final Consumer<ColorPickResult> onResult) {
			if (!this.supported) {
				onResult.accept(ColorPickResult.unsupported());
				return ColorPickHandle.NONE;
			}
			final Consumer<ColorPickResult> before = this.pending;
			this.pending = onResult;
			if (before != null) {
				before.accept(ColorPickResult.cancelled());
			}
			return () -> {
				final Consumer<ColorPickResult> taken = take(onResult);
				if (taken != null) {
					taken.accept(ColorPickResult.cancelled());
				}
			};
		}

		synchronized boolean isPending() {
			return this.pending != null;
		}

		private synchronized Consumer<ColorPickResult> take(final Consumer<ColorPickResult> expected) {
			if (this.pending != expected) {
				return null;
			}
			this.pending = null;
			return expected;
		}

		synchronized void answer(final ColorPickResult result) {
			final Consumer<ColorPickResult> taken = this.pending;
			if (taken == null) {
				throw new IllegalStateException("HeadlessUi: no pick of a color from the screen waits, press the eyedropper first");
			}
			this.pending = null;
			taken.accept(result);
		}

		synchronized void reset() {
			this.supported = false;
			this.pending = null;
		}
	}

	/**
	 * Empty a text field as the user does: a click on it, its whole text selected ({@link TextField#selectAll()}, what
	 * Ctrl+A does), then Backspace. Its {@code onChange} listeners run with the empty text (none runs when the field was
	 * empty already); {@link #type(String)} then writes the new text. A listener may write in the field again: the field
	 * is then not empty after it, as for a user.
	 * @param field the text field shown
	 * @return this driver
	 * @throws AssertionError when the field can not be clicked, or when Backspace did not empty it (its onChange got
	 *         another text)
	 */
	public HeadlessUi clear(final TextField field) {
		click(field);
		final boolean wasEmpty = field.getText().isEmpty();
		final List<String> changes = new ArrayList<>();
		final Subscription following = field.subscribe(TextField.CHANGE, changes::add);
		try {
			field.selectAll();
			press("backspace");
		} finally {
			following.unsubscribe();
		}
		if (!wasEmpty && (changes.isEmpty() || !changes.get(0).isEmpty())) {
			throw new AssertionError("HeadlessUi: " + describe(field) + " was not emptied by a select all and Backspace"
					+ (changes.isEmpty() ? " (no change)" : " (it changed to \"" + changes.get(0) + "\")"));
		}
		return this;
	}

	/**
	 * The button that shows a text (its label, as the user reads it), in the order of {@link #find(Class)}.
	 * @param text the text of the button
	 * @return the button
	 * @throws AssertionError when no shown button has that text
	 */
	public Button button(final String text) {
		final List<Button> all = findAll(Button.class, button -> hasText(button, text));
		if (all.isEmpty()) {
			final List<String> texts = new ArrayList<>();
			for (final Button button : findAll(Button.class)) {
				for (final Label label : labelsOf(button)) {
					texts.add("\"" + label.getText() + "\"");
				}
			}
			throw new AssertionError("HeadlessUi: no button \"" + text + "\" is shown; the buttons shown read " + texts);
		}
		return all.get(0);
	}

	private static boolean hasText(final Widget widget, final String text) {
		for (final Label label : labelsOf(widget)) {
			if (text.equals(label.getText()) || text.equals(label.getDisplayedText())) {
				return true;
			}
		}
		return false;
	}

	private static List<Label> labelsOf(final Widget widget) {
		final List<Label> out = new ArrayList<>();
		collect(widget, Label.class, label -> true, out);
		return out;
	}

	/**
	 * Check the layout of the window and of its pop-ups: every widget shown got the room it needs and lies inside its
	 * container and the window, where it is not cut ({@link #show(Window)} checks it; call it again after a change of
	 * the screen). The content of a scroll view may go past it: it scrolls. The sizes of the message are pixels of the
	 * screen; its last line gives the size of the window and the size its content needs, in pixels and in logical
	 * pixels, with the UI scale ({@code Window.size} is in logical pixels).
	 * @return this driver
	 * @throws AssertionError when a widget is laid out smaller than its least size, or sticks out of its container
	 */
	public HeadlessUi checkLayout() {
		final List<String> problems = new ArrayList<>();
		final Vector2f windowSize = this.window.getSize();
		float neededX = 0;
		float neededY = 0;
		// the cut and the widgets sticking out stop a test: the other flags of the dump (overlap, text, contrast) are
		// reported by dump() and dumpProblems(), they are not always a defect of a page
		// (what a cut or displaced widget holds is not told again: it follows its container)
		final List<Widget> reported = new ArrayList<>();
		for (final LayoutDump.Problem problem : LayoutDump.problems(this.window)) {
			if ((problem.has("CUT") || problem.has("OUT")) && !insideOneOf(problem.widget(), reported)) {
				problems.add(problem.message());
				reported.add(problem.widget());
			}
		}
		for (final Widget layer : WidgetInternals.treeChildren(this.window)) {
			if (layer != null && layer.isVisible()) {
				neededX = Math.max(neededX, layer.getMeasuredMinSize().x());
				neededY = Math.max(neededY, layer.getMeasuredMinSize().y());
			}
		}
		if (!problems.isEmpty()) {
			throw new AssertionError("HeadlessUi: the layout cuts these widgets (grow(), stretch(), a size on them or "
					+ "on their container, a scroll view, or a larger window, would give them room):\n  "
					+ String.join("\n  ", problems) + "\n" + windowLine(windowSize, new Vector2f(neededX, neededY)));
		}
		return this;
	}

	private static boolean insideOneOf(final Widget widget, final List<Widget> containers) {
		for (Widget up = WidgetInternals.parentOf(widget); up != null; up = WidgetInternals.parentOf(up)) {
			if (containers.contains(up)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The layout of the window and of its pop-ups as text, to check a page without a screenshot: one line per widget
	 * shown with its place, its least size, its text and the flags of the problems of the layout (see
	 * {@link LayoutDump} for the format and the flags). It does not fail: {@link #checkLayout()} does, for the cut and
	 * the widgets that stick out.
	 * @return the lines, the last one {@code N widgets, M problems}
	 */
	public String dump() {
		return LayoutDump.of(this.window);
	}

	/**
	 * The widgets of the window that have a problem of layout, one line each with its path ({@code Window > Column >
	 * Label#id}) and its flags, then the summary line.
	 * @return the lines, the last one {@code N widgets, M problems}
	 */
	public String dumpProblems() {
		return LayoutDump.of(this.window, true, -1);
	}

	/**
	 * The size of the window against what its content needs, in pixels and in logical pixels, with the UI scale: the
	 * sizes of the messages are pixels of the screen, the sizes of the code logical pixels.
	 * @param windowSize the size of the window, in pixels
	 * @param needed the least size of its content, in pixels
	 * @return the line of the message
	 */
	static String windowLine(final Vector2f windowSize, final Vector2f needed) {
		final float scale = Ewol.getUiScale();
		final StringBuilder out = new StringBuilder("The window is ").append(pixels(windowSize, scale))
				.append(" at UI scale ").append(number(scale)).append("; its content needs ")
				.append(pixels(needed, scale)).append('.');
		if (needed.x() > windowSize.x() + 1.0f || needed.y() > windowSize.y() + 1.0f) {
			out.append(" The window is too small: Window.size(w, h) is in logical pixels, multiplied by the UI scale"
					+ " when the window is shown; give it at least ")
					.append(number((float) Math.ceil(Math.max(needed.x(), windowSize.x()) / scale))).append('x')
					.append(number((float) Math.ceil(Math.max(needed.y(), windowSize.y()) / scale)))
					.append(", call Ewol.setUiScale before show, or put the content in a ScrollView.");
		}
		return out.toString();
	}

	private static String pixels(final Vector2f size, final float scale) {
		final String inPixels = number(size.x()) + "x" + number(size.y()) + " px";
		if (scale == 1.0f) {
			return inPixels;
		}
		return inPixels + " (" + number(size.x() / scale) + "x" + number(size.y() / scale) + " logical)";
	}

	private static String number(final float value) {
		if (value == Math.rint(value)) {
			return String.valueOf((long) value);
		}
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static String describe(final Widget widget) {
		final StringBuilder out = new StringBuilder(widget.getClass().getSimpleName());
		if (widget.getId() != null && !widget.getId().isEmpty()) {
			out.append(" '").append(widget.getId()).append('\'');
		} else if (widget instanceof final Label label) {
			out.append(" \"").append(label.getText()).append('"');
		} else if (widget instanceof final Button button && !labelsOf(button).isEmpty()) {
			out.append(" \"").append(labelsOf(button).get(0).getText()).append('"');
		}
		final StackTraceElement where = widget.getSourceLocation();
		if (where != null) {
			out.append(" (built at ").append(where.getFileName()).append(':').append(where.getLineNumber()).append(')');
		}
		return out.toString();
	}
}
