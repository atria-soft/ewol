/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.internal.UiLoop;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The layout of what changed, and of nothing else (UI thread).
 *
 * <p>A widget that calls {@link Widget#requestLayout()} is noted, and laid out once before the next drawing, however many
 * times it asked. It is measured again with what it holds: when the size it wants is the one its parent already knows,
 * nothing above it moves, it alone is placed again. Else its parent is measured in turn, and so on up to the first
 * ancestor that wants the same size as before; what that one holds is placed again, except the widgets that keep
 * their rectangle and were not measured.
 *
 * <p>A widget of an application (or of ewol) with a {@code measure()} or an {@code onLayout()} of its own may read more than
 * the size of its children, a text two levels under it for instance: it is always told, whatever the size of what changed,
 * and its direct children are always measured with it.
 *
 * <p>The whole window is still laid out at once when its size, its theme, the UI scale or the language changes
 * ({@link #whole(Window)}). The property {@value #WHOLE_PROPERTY} makes every request do it, to compare.
 *
 * <p>A hidden widget is neither measured nor placed; it is measured whole when it shows, as {@code setVisible} asks for
 * its layout. Except once, in the frames that follow the first layout it is in the window for (and after another theme, UI
 * scale or language, or another style of its own): a measure loads the fonts, a tenth of a second for a size nothing else
 * shows, which the user would wait for at the click that opens a panel. A few at each frame ({@link #ahead(Window)}), so that
 * a page does not come later for what it hides.
 *
 * <p>A widget that throws when it is measured or placed keeps the size and the place it had, and all the others are laid
 * out: the error goes out at the end of the layout. The widget is tried again with the next change of it, or under it, not
 * at each frame.
 */
final class LayoutPass {
	private static final Logger LOGGER = LoggerFactory.getLogger(LayoutPass.class);

	/** {@code -Dewol.layout.whole=true}: every request lays the whole window out, as before the local layout. */
	static final String WHOLE_PROPERTY = "ewol.layout.whole";

	/** A layout may ask for another one (a list that shows its "+N"): so many in a frame, the rest at the next frame. */
	private static final int MAX_TURNS = 8;
	/** Deeper than this, the parents loop. */
	private static final int MAX_DEPTH = 256;

	private static final boolean ALWAYS_WHOLE = Boolean.getBoolean(LayoutPass.WHOLE_PROPERTY);

	/** The containers of ewol that read nothing of their children but what {@link State#noteWanted(Widget)} compares. */
	private static final Set<Class<?>> PLAIN = Set.of(Widget.class, MultiContainer.class, LinearLayout.class,
			CompoundWidget.class, SingleContainer.class, AbstractBox.class, ScrollView.class, SplitPane.class, Grid.class,
			PageStack.class, Window.class);

	/** Whether a class lays its children out with a code this class knows nothing of. */
	private static final ClassValue<Boolean> OWN_LAYOUT = new ClassValue<>() {
		@Override
		protected Boolean computeValue(final Class<?> type) {
			try {
				for (Class<?> it = type; it != null && it != Widget.class; it = it.getSuperclass()) {
					if (LayoutPass.PLAIN.contains(it)) {
						continue;
					}
					for (final Method method : it.getDeclaredMethods()) {
						final String name = method.getName();
						if ("measure".equals(name) || "onLayout".equals(name) || "layoutInSlot".equals(name)) {
							return Boolean.TRUE;
						}
					}
				}
				return Boolean.FALSE;
			} catch (final LinkageError ex) {
				// a class that names one that is not there: nothing is known of it
				return Boolean.TRUE;
			}
		}
	};

	/** What the layout knows of a widget. */
	static final class State {
		/** What {@link #prepared} is for a widget whose fonts may not be loaded. */
		private static final int UNPREPARED = -1;

		/** The widget asked for its layout: it is measured again with all it holds (a style is inherited). */
		private boolean asked = false;
		/** Nothing under the widget asked since it was measured. */
		private boolean valid = false;
		/** The widget was measured, or its rectangle changed, since it was placed. */
		private boolean toPlace = true;
		/** The widget was placed once (a pop-up out of the tree is known by it). */
		private boolean placed = false;
		/** The widget is in {@link LayoutPass#ASKED}. */
		private boolean noted = false;
		/** The {@link LayoutPass#look} the widget was measured with, hidden or not: its fonts are loaded. */
		private int prepared = UNPREPARED;
		/** The last measure of the widget, or its last placement, threw. */
		private boolean failed = false;
		/** The log said that the widget never stops asking ({@link LayoutPass#tellRestless()}). */
		private boolean restlessTold = false;
		/** The widget is in the queue of the turn. */
		private boolean queued = false;
		private int depth = 0;

		/** What the parent knows of the widget since it measured it. */
		private boolean known = false;
		private boolean wantedHidden = false;
		private Vector2f wantedMin = Vector2f.ZERO;
		private Vector2f wantedMax = Vector2f.ZERO;
		private float wantedGrow = 0.0f;
		private float wantedWidthPercent = 0.0f;
		private float wantedHeightPercent = 0.0f;
		private boolean wantedStretch = false;
		private Object wantedAlign = null;

		/** The rectangle of the widget changed: it is placed again, even when nothing asked for it. */
		void moved() {
			this.toPlace = true;
			LayoutPass.moves++;
		}

		/** The widget takes another font: it is measured once more, even hidden, to load it. */
		void fontChanged() {
			this.prepared = UNPREPARED;
		}

		/**
		 * Compare what the parent reads of the widget with what it knows.
		 * @param widget the widget of this state
		 * @param parentReads the parent is told now: false when another widget measures it
		 * @return true when it changed since the parent was told
		 */
		private boolean noteWanted(final Widget widget, final boolean parentReads) {
			final boolean hidden = !widget.isVisible();
			final Vector2f min = widget.measuredMinSizeShown();
			final Vector2f max = widget.getMeasuredMaxSize();
			final float grow = widget.getGrow();
			final float widthPercent = widget.getWidthPercent();
			final float heightPercent = widget.getHeightPercent();
			// not fillsSlot(): a layout reads grow along its axis and stretch across it
			final boolean stretch = widget.isStretch();
			final Object align = widget.getAlign();
			final boolean same = this.known && this.wantedHidden == hidden && this.wantedMin.equals(min)
					&& this.wantedMax.equals(max) && this.wantedGrow == grow && this.wantedWidthPercent == widthPercent
					&& this.wantedHeightPercent == heightPercent && this.wantedStretch == stretch
					&& Objects.equals(this.wantedAlign, align);
			if (!parentReads) {
				return !same;
			}
			this.known = true;
			this.wantedHidden = hidden;
			this.wantedMin = min;
			this.wantedMax = max;
			this.wantedGrow = grow;
			this.wantedWidthPercent = widthPercent;
			this.wantedHeightPercent = heightPercent;
			this.wantedStretch = stretch;
			this.wantedAlign = align;
			return !same;
		}
	}

	/** The widgets that asked for their layout, not done yet. */
	private static final List<Widget> ASKED = new ArrayList<>();
	/** The widgets to measure in a turn, the deepest first: a parent is measured once, after all it holds. */
	private static final PriorityQueue<Widget> QUEUE = new PriorityQueue<>(
			Comparator.comparingInt((final Widget widget) -> -widget.layoutState.depth));

	/** The widgets measured by another one than their parent, which is not told yet (see {@link #isMeasuredByAnother}). */
	private static final List<Widget> UNTOLD = new ArrayList<>();
	/** The hidden widgets to measure once ahead, for their fonts: noted by a layout, taken by {@link #ahead(Window)}. */
	private static final Set<Widget> AHEAD = new LinkedHashSet<>();
	/** How long a frame spends on them: the last one begun ends. */
	private static final long AHEAD_NANOS = 4_000_000L;
	/** The frame before left some of them. */
	private static boolean aheadDue = false;
	/** What measures or places its children now, null when the layout itself measures a widget. */
	private static Widget container = null;

	/** A layout of the window runs (0: a widget is measured or placed by hand, out of any). */
	private static int running = 0;
	/** The layout that runs is the one of what changed: what did not is skipped. */
	private static boolean partial = false;
	/** What is measured is in a widget that asked: all of it is measured again. */
	private static boolean forced = false;
	/** What is measured is a direct child of a container with a layout of its own: it is measured again. */
	private static boolean everyChild = false;
	/** The first error of the layout that runs, thrown at its end. */
	private static Throwable failure = null;
	/** How many times the theme, the UI scale or the language changed: all the fonts may be others. */
	private static int look = 0;
	/** How many rectangles changed since the start: what follows a widget (a menu, a popover) is placed again. */
	private static long moves = 0;

	private LayoutPass() {}

	// ========================================================================
	// What a container does with its children
	// ========================================================================

	/**
	 * A container measures a child: nothing for a hidden one, nor for one that did not change in the layout of what
	 * changed.
	 * @param child the child
	 */
	static void measure(final Widget child) {
		if (LayoutPass.running > 0 && child.propertyHide) {
			hide(child);
			return;
		}
		measureEvenHidden(child);
	}

	/**
	 * The same for a container that needs the size of the children it hides ({@link Widget#measuresHidden()}).
	 * @param child the child
	 */
	static void measureEvenHidden(final Widget child) {
		final State state = child.layoutState;
		if (LayoutPass.running == 0) {
			// by hand (a pop-up that computes its place before it shows): the next layout knows nothing of it
			state.toPlace = true;
			child.measure();
			return;
		}
		if (LayoutPass.partial && !LayoutPass.forced && !LayoutPass.everyChild && state.valid && !state.asked) {
			return;
		}
		run(child);
	}

	/**
	 * The window measures a layer (a pop-up, a floating panel): always, as the frame of a menu is not in its tree and a
	 * change in it is not seen from the menu. What it holds is skipped as elsewhere.
	 * @param layer the layer
	 */
	static void measureLayer(final Widget layer) {
		if (LayoutPass.running == 0 || layer.propertyHide) {
			measure(layer);
			return;
		}
		run(layer);
	}

	/**
	 * A container has given its rectangle to a child: the child places what it holds, unless nothing changed for it.
	 * @param child the child
	 */
	static void place(final Widget child) {
		final State state = child.layoutState;
		if (LayoutPass.running > 0 && (child.propertyHide || LayoutPass.partial && !state.toPlace)) {
			return;
		}
		final Widget previousContainer = LayoutPass.container;
		final boolean previousForced = LayoutPass.forced;
		final boolean previousEvery = LayoutPass.everyChild;
		LayoutPass.container = child;
		LayoutPass.forced = false;
		LayoutPass.everyChild = LayoutPass.OWN_LAYOUT.get(child.getClass());
		state.toPlace = false;
		state.placed = true;
		try {
			child.onLayout();
		} catch (final RuntimeException | Error ex) {
			state.failed = true;
			keep(ex);
		} finally {
			LayoutPass.container = previousContainer;
			LayoutPass.forced = previousForced;
			LayoutPass.everyChild = previousEvery;
		}
	}

	/** @return true while a layout of the window runs: the hidden widgets have no part in it */
	static boolean isRunning() {
		return LayoutPass.running > 0;
	}

	/**
	 * Whether the container that measures a widget does not hold it (a panel as wide as the one beside it): its parent
	 * would not be told of what changed, as the widget is up to date when its turn comes.
	 */
	private static boolean isMeasuredByAnother(final Widget widget) {
		final Widget parent = LayoutPass.container == null ? null : widget.getParentWidget();
		return parent != null && parent != LayoutPass.container;
	}

	/** Measure a widget, and note what its parent reads of it: true when that changed (never for a measure that threw). */
	private static boolean run(final Widget widget) {
		final State state = widget.layoutState;
		final boolean byAnother = isMeasuredByAnother(widget);
		final boolean upToDate = state.valid && !state.asked;
		final Widget previousContainer = LayoutPass.container;
		final boolean previousForced = LayoutPass.forced;
		final boolean previousEvery = LayoutPass.everyChild;
		LayoutPass.container = widget;
		LayoutPass.forced = previousForced || state.asked;
		LayoutPass.everyChild = LayoutPass.OWN_LAYOUT.get(widget.getClass());
		// before the measure: a request made from it stays
		state.asked = false;
		state.prepared = LayoutPass.look;
		state.valid = true;
		state.toPlace = true;
		state.failed = false;
		try {
			widget.measure();
		} catch (final RuntimeException | Error ex) {
			state.failed = true;
			state.toPlace = false;
			keep(ex);
			return false;
		} finally {
			LayoutPass.container = previousContainer;
			LayoutPass.forced = previousForced;
			LayoutPass.everyChild = previousEvery;
		}
		return note(widget, byAnother, upToDate);
	}

	/**
	 * Note what the parent of a widget reads of it.
	 * @param widget the widget, measured
	 * @param byAnother the one that measured it is not its parent
	 * @param upToDate nothing had changed under it when it was measured
	 * @return true when it changed since its parent was told
	 */
	private static boolean note(final Widget widget, final boolean byAnother, final boolean upToDate) {
		final boolean changed = widget.layoutState.noteWanted(widget, !byAnother);
		if (byAnother && (changed || !upToDate)) {
			// its turn comes: its parent is told then, or it places what it holds
			LayoutPass.UNTOLD.add(widget);
		}
		return changed;
	}

	/** A hidden widget is not measured (but once, later, for its fonts): true when its parent did not know that it is hidden. */
	private static boolean hide(final Widget widget) {
		final State state = widget.layoutState;
		if (state.prepared != LayoutPass.look || state.asked) {
			LayoutPass.AHEAD.add(widget);
		}
		state.valid = false;
		state.toPlace = true;
		return note(widget, isMeasuredByAnother(widget), true);
	}

	/**
	 * Measure some of the hidden widgets that the layouts of the frames before noted, for the fonts they load. One that shows by
	 * now was measured with its parent, one that left the window is noted again if it comes back. Once a frame, after the layout.
	 * @param window the window shown
	 */
	static void ahead(final Window window) {
		if (!LayoutPass.aheadDue || LayoutPass.running > 0) {
			// what this frame shows comes first
			LayoutPass.aheadDue = !LayoutPass.AHEAD.isEmpty();
			return;
		}
		final long end = System.nanoTime() + LayoutPass.AHEAD_NANOS;
		LayoutPass.failure = null;
		LayoutPass.running++;
		try {
			do {
				// a hidden widget under this one is noted in its turn
				final Widget widget = LayoutPass.AHEAD.iterator().next();
				LayoutPass.AHEAD.remove(widget);
				if (widget.propertyHide && !isTakenOut(widget) && isLaidOutWith(widget, window)) {
					prepareNew(widget, 0);
					if (widget.layoutState.known && widget.layoutState.wantedHidden) {
						// its largest size may be another: nothing its parent reads while it is hidden
						widget.layoutState.noteWanted(widget, true);
					}
				}
			} while (!LayoutPass.AHEAD.isEmpty() && System.nanoTime() - end < 0);
		} finally {
			LayoutPass.running--;
			LayoutPass.aheadDue = !LayoutPass.AHEAD.isEmpty();
		}
		throwFailure();
	}

	/** Another window is shown, or none: nothing is measured ahead for the one put away, nor holds it. */
	static void windowReplaced() {
		LayoutPass.AHEAD.clear();
		LayoutPass.aheadDue = false;
	}

	/** @return how many hidden widgets wait to be measured ahead (for the tests) */
	static int aheadCount() {
		return LayoutPass.AHEAD.size();
	}

	/** Whether a widget, or what holds it, was taken out of its container. */
	private static boolean isTakenOut(final Widget widget) {
		int depth = 0;
		for (Widget it = widget; it != null && depth <= LayoutPass.MAX_DEPTH; it = it.getParentWidget()) {
			if (it.detached) {
				return true;
			}
			depth++;
		}
		return false;
	}

	/** Measure a widget nobody sees, and all it holds, for the fonts it loads: its size is taken when it shows. */
	private static void prepare(final Widget widget) {
		final State state = widget.layoutState;
		final Widget previousContainer = LayoutPass.container;
		final boolean previousForced = LayoutPass.forced;
		final boolean previousEvery = LayoutPass.everyChild;
		LayoutPass.container = widget;
		LayoutPass.forced = true;
		LayoutPass.everyChild = true;
		// before the measure: one that throws is not tried again at each layout
		state.prepared = LayoutPass.look;
		try {
			widget.measure();
		} catch (final RuntimeException | Error ex) {
			keep(ex);
		} finally {
			LayoutPass.container = previousContainer;
			LayoutPass.forced = previousForced;
			LayoutPass.everyChild = previousEvery;
			state.valid = false;
			state.toPlace = true;
		}
	}

	/** Prepare what is new in a hidden widget that asked for its layout: what was put in it, or takes another font. */
	private static void prepareNew(final Widget widget, final int depth) {
		if (widget.layoutState.prepared != LayoutPass.look) {
			prepare(widget);
			return;
		}
		if (depth > LayoutPass.MAX_DEPTH) {
			return;
		}
		for (final Widget child : widget.treeChildren()) {
			if (child != null) {
				prepareNew(child, depth + 1);
			}
		}
	}

	/** The theme, the UI scale or the language changed: the next layout of the window loads the fonts of all it holds. */
	static void lookChanged() {
		LayoutPass.look++;
	}

	// ========================================================================
	// The requests
	// ========================================================================

	/**
	 * A widget asks for its layout ({@link Widget#requestLayout()}): it is noted when it is in the window shown, else the
	 * container it goes into, or the window it is shown with, asks for all it holds.
	 * @param widget the widget
	 */
	static void ask(final Widget widget) {
		final EwolContext context = EwolContext.getContext();
		if (context == null) {
			// no loop yet: the window is laid out whole when it shows
			widget.layoutState.asked = true;
			return;
		}
		if (LayoutPass.ALWAYS_WHOLE || !UiLoop.isUiThread()) {
			// from another thread nothing is touched here: the loop lays the whole window out
			context.requestLayout();
			return;
		}
		final State state = widget.layoutState;
		state.asked = true;
		Widget top = widget;
		int depth = 0;
		for (Widget it = widget.getParentWidget(); it != null; it = it.getParentWidget()) {
			it.layoutState.valid = false;
			top = it;
			if (++depth > LayoutPass.MAX_DEPTH) {
				return;
			}
		}
		if (state.noted || !isDisplayed(top, context.getWindow())) {
			return;
		}
		state.noted = true;
		LayoutPass.ASKED.add(widget);
		widget.getWidgetManager().markDrawingIsNeeded();
	}

	/** Whether what has no parent is the window shown, or an overlay of it (the frame of a popover, a toast). */
	private static boolean isDisplayed(final Widget top, final Window window) {
		if (window == null || top.detached) {
			return false;
		}
		if (top == window) {
			return true;
		}
		return !(top instanceof Window) && (top.layoutState.placed || top.displayParent() != null);
	}

	/**
	 * What a widget wants changed while its container measures: the container measures it again in the same layout,
	 * where {@link #ask(Widget)} would ask for another one.
	 * @param widget the widget
	 */
	static void stale(final Widget widget) {
		int depth = 0;
		for (Widget it = widget; it != null && depth <= LayoutPass.MAX_DEPTH; it = it.getParentWidget()) {
			it.layoutState.valid = false;
			depth++;
		}
	}

	private static void forgetAsked() {
		for (final Widget it : LayoutPass.ASKED) {
			it.layoutState.noted = false;
		}
		LayoutPass.ASKED.clear();
	}

	/** Forget the requests that a layout of the whole of a window serves: another window may be built while one is shown. */
	private static void forgetAsked(final Window window) {
		LayoutPass.ASKED.removeIf(widget -> {
			if (!isLaidOutWith(widget, window)) {
				return false;
			}
			widget.layoutState.noted = false;
			return true;
		});
	}

	/** Whether a widget is in a window, or in an overlay of it (the overlays that ask are those of the window shown). */
	private static boolean isLaidOutWith(final Widget widget, final Window window) {
		Widget top = widget;
		int depth = 0;
		for (Widget it = widget.getParentWidget(); it != null && depth <= LayoutPass.MAX_DEPTH; it = it.getParentWidget()) {
			top = it;
			depth++;
		}
		if (top == window) {
			return true;
		}
		final EwolContext context = EwolContext.getContext();
		return !(top instanceof Window) && context != null && context.getWindow() == window;
	}

	// ========================================================================
	// The layouts
	// ========================================================================

	/** Do a part of a layout that is not the one of a widget: when it throws, the rest is done all the same. */
	private static void attempt(final Runnable part) {
		try {
			part.run();
		} catch (final RuntimeException | Error ex) {
			keep(ex);
		}
	}

	/** Keep an error for the end of the layout that runs; out of one, or for an error of the machine, it is thrown now. */
	private static void keep(final Throwable error) {
		if (LayoutPass.running == 0 || error instanceof VirtualMachineError) {
			throwNow(error);
		}
		if (LayoutPass.failure == null) {
			LayoutPass.failure = error;
		} else if (LayoutPass.failure != error) {
			LayoutPass.failure.addSuppressed(error);
		}
	}

	/** The outermost layout is done: the first error of it is thrown, with the others in it. */
	private static void throwFailure() {
		final Throwable error = LayoutPass.failure;
		LayoutPass.failure = null;
		if (error != null) {
			throwNow(error);
		}
	}

	private static void throwNow(final Throwable error) {
		if (error instanceof final Error thrown) {
			throw thrown;
		}
		throw (RuntimeException) error;
	}

	/**
	 * Lay the whole window out, whatever changed.
	 * @param window the window, its size set
	 */
	static void whole(final Window window) {
		forgetAsked(window);
		final Widget previousContainer = LayoutPass.container;
		final boolean previousPartial = LayoutPass.partial;
		final boolean previousForced = LayoutPass.forced;
		final boolean previousEvery = LayoutPass.everyChild;
		if (LayoutPass.running == 0) {
			LayoutPass.failure = null;
		}
		LayoutPass.running++;
		LayoutPass.container = window;
		LayoutPass.partial = false;
		LayoutPass.forced = false;
		LayoutPass.everyChild = false;
		window.layoutState.asked = false;
		window.layoutState.placed = true;
		try {
			attempt(window::onLayout);
		} finally {
			LayoutPass.running--;
			LayoutPass.container = previousContainer;
			LayoutPass.partial = previousPartial;
			LayoutPass.forced = previousForced;
			LayoutPass.everyChild = previousEvery;
			if (LayoutPass.running == 0) {
				// every parent has measured what it holds
				LayoutPass.UNTOLD.removeIf(widget -> isLaidOutWith(widget, window));
			}
		}
		if (LayoutPass.running == 0) {
			throwFailure();
		}
	}

	/**
	 * Run a layout that skips nothing within the one of what changed (the overlays that are not in the tree of the
	 * window: a popover, a tooltip, a toast).
	 * @param layout the layout
	 */
	static void skippingNothing(final Runnable layout) {
		final boolean previousPartial = LayoutPass.partial;
		LayoutPass.partial = false;
		try {
			layout.run();
		} finally {
			LayoutPass.partial = previousPartial;
		}
	}

	/**
	 * Lay out what asked for it since the last layout: once a frame, before the widgets build what they draw.
	 * @param window the window shown
	 */
	static void changed(final Window window) {
		if (isDone() || LayoutPass.running > 0) {
			return;
		}
		if (!window.layoutState.placed) {
			// never laid out: the first layout is of all of it
			forgetAsked();
			LayoutPass.UNTOLD.clear();
			return;
		}
		final List<Widget> done = new ArrayList<>();
		LayoutPass.failure = null;
		LayoutPass.running++;
		LayoutPass.partial = true;
		LayoutPass.forced = false;
		LayoutPass.everyChild = false;
		try {
			for (int turn = 0; turn < LayoutPass.MAX_TURNS && !isDone(); turn++) {
				final List<Widget> asked = new ArrayList<>(LayoutPass.ASKED);
				forgetAsked();
				turn(window, asked, done);
			}
		} finally {
			LayoutPass.running--;
			LayoutPass.container = null;
			LayoutPass.partial = false;
			LayoutPass.forced = false;
			LayoutPass.everyChild = false;
			for (final Widget it : LayoutPass.QUEUE) {
				it.layoutState.queued = false;
			}
			LayoutPass.QUEUE.clear();
		}
		if (isDone()) {
			// the sizes above what asked are right: nothing is left to measure there
			for (final Widget widget : done) {
				for (Widget it = widget.getParentWidget(); it != null; it = it.getParentWidget()) {
					it.layoutState.valid = it.layoutState.known;
				}
			}
		} else {
			if (Ewol.isDebug()) {
				tellRestless();
			}
			window.getWidgetManager().markDrawingIsNeeded();
		}
		throwFailure();
	}

	/**
	 * In debug, name the widgets that still ask for a layout after all those of the frame, each once: one that asks from
	 * its own {@code onLayout()} is laid out so many times at every frame, for ever, and nothing shows it.
	 */
	private static void tellRestless() {
		for (final Widget widget : LayoutPass.ASKED) {
			if (widget.layoutState.restlessTold) {
				continue;
			}
			widget.layoutState.restlessTold = true;
			LayoutPass.LOGGER.warn("{} {} still asks for its layout after {} of them in one frame, and goes on at the next one: "
					+ "does its onLayout() or its measure() call requestLayout(), or a setter that does? Created at {}",
					widget.getClass().getSimpleName().isEmpty() ? widget.getClass().getName() : widget.getClass().getSimpleName(),
					widget.getId() == null || widget.getId().isEmpty() ? "#" + widget.getUid() : "'" + widget.getId() + "'",
					LayoutPass.MAX_TURNS, widget.getSourceLocation());
		}
	}

	/** Whether nothing is left to lay out. */
	private static boolean isDone() {
		return LayoutPass.ASKED.isEmpty() && LayoutPass.UNTOLD.isEmpty();
	}

	private static void turn(final Window window, final List<Widget> asked, final List<Widget> done) {
		boolean layers = false;
		for (final Widget widget : asked) {
			if (!widget.layoutState.asked) {
				// measured since, with its parent
				continue;
			}
			if (widget == window) {
				whole(window);
				return;
			}
			layers |= enter(window, widget, done);
		}
		layers |= enterUntold(window, done);
		// the sizes, from the deepest widget up
		final List<Widget> places = new ArrayList<>();
		boolean content = false;
		for (Widget widget = LayoutPass.QUEUE.poll(); widget != null; widget = LayoutPass.QUEUE.poll()) {
			final State state = widget.layoutState;
			state.queued = false;
			if (widget == window) {
				content = true;
				continue;
			}
			final Widget parent = widget.getParentWidget();
			if (parent == null) {
				// taken out by the measure of another one
				continue;
			}
			final boolean changed = widget.propertyHide && !parent.measuresHidden() ? hide(widget) : run(widget);
			layers |= enterUntold(window, done);
			if (parent == window && !window.isContent(widget)) {
				// a pop-up or a floating panel computes its own rectangle
				layers = true;
				continue;
			}
			if (changed) {
				layers = true;
				push(parent, state.depth - 1);
				continue;
			}
			places.add(widget);
			int depth = state.depth - 1;
			for (Widget it = parent; it != null; it = it.getParentWidget()) {
				if (LayoutPass.OWN_LAYOUT.get(it.getClass()) || it.layoutState.failed
						|| it.getParentWidget() == window && !window.isContent(it)) {
					push(it, depth);
					break;
				}
				depth--;
			}
		}
		// the places, from the window down
		LayoutPass.container = window;
		if (content) {
			attempt(window::onLayout);
			layers = false;
		}
		final long before = LayoutPass.moves;
		for (int iii = places.size() - 1; iii >= 0; iii--) {
			final Widget widget = places.get(iii);
			if (widget.layoutState.toPlace && widget.isShownInTree()) {
				place(widget);
			}
		}
		if (layers || LayoutPass.moves != before) {
			// a menu, a popover, a tooltip follow the widget they belong to
			attempt(window::layoutLayers);
		} else if (!content) {
			attempt(window::layoutPopups);
		}
		LayoutPass.container = null;
	}

	/**
	 * Put a widget in the queue of the turn, when it is in the window.
	 * @param window the window shown
	 * @param widget the widget to measure
	 * @param done where the widgets of the frame are noted
	 * @return true when it is in what lies over the content (a popover, a toast): all of that is laid out
	 */
	private static boolean enter(final Window window, final Widget widget, final List<Widget> done) {
		if (widget.isDisposed()) {
			return false;
		}
		final Widget top = topOf(widget);
		if (top == window) {
			push(widget, widget.layoutState.depth);
			done.add(widget);
		} else if (top == null) {
			prepareNew(widget, 0);
		}
		return top != null && !(top instanceof Window);
	}

	/** Give their turn to the widgets that another one than their parent has just measured. */
	private static boolean enterUntold(final Window window, final List<Widget> done) {
		if (LayoutPass.UNTOLD.isEmpty()) {
			return false;
		}
		final List<Widget> untold = new ArrayList<>(LayoutPass.UNTOLD);
		LayoutPass.UNTOLD.clear();
		boolean layers = false;
		for (final Widget widget : untold) {
			layers |= enter(window, widget, done);
			if (!widget.layoutState.queued) {
				// hidden, or over the content: its parent measures it whatever it knows, when it shows or with its layer
				widget.layoutState.noteWanted(widget, true);
			}
		}
		return layers;
	}

	private static void push(final Widget widget, final int depth) {
		final State state = widget.layoutState;
		if (state.queued) {
			return;
		}
		state.queued = true;
		state.depth = depth;
		LayoutPass.QUEUE.add(widget);
	}

	/** What holds a widget and is in nothing, the depth of the widget noted; null when it is hidden, or gone. */
	private static Widget topOf(final Widget widget) {
		Widget it = widget;
		int depth = 0;
		for (Widget parent = it.getParentWidget(); parent != null; parent = it.getParentWidget()) {
			if (it != widget && it.propertyHide && !parent.measuresHidden() || ++depth > LayoutPass.MAX_DEPTH) {
				return null;
			}
			it = parent;
		}
		widget.layoutState.depth = depth;
		return it.detached ? null : it;
	}
}
