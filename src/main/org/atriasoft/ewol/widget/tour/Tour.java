/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.tour;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A tour: steps that point, one after the other, at the widgets of a window to show a user round (onboarding). The
 * window is dimmed with a hole around the target of the step, and a card beside it holds the title, the text, the
 * dots of the steps and the buttons (Skip, Previous, Next, then Finish on the last one). The tour is modal: the window
 * under it takes no key and no click, the focus stays in the card.
 * <pre>{@code
 * final Tour tour = Tour.create()
 *         .step(TourStep.centered().title("Welcome").text("A short visit of the window."))
 *         .step(TourStep.at(saveButton).title("Save").text("Your work is kept here."))
 *         .step(TourStep.at("search").title("Search").text("Type to filter the list."))
 *         .onFinish(() -> settings.setTourSeen(true));
 * tour.start();
 * }</pre>
 *
 * <p>The tour is a controller, not a widget: what it shows is a pop-up of its own. Left and Right go from a step to
 * another, Escape closes it (unless {@link #closeOnEscape(boolean)} is false). The events are the ones of the user:
 * {@link #onStepChange(IntConsumer)} (Next, Previous, Left, Right), {@link #onFinish(Runnable)} (Finish) and
 * {@link #onSkip(IntConsumer)} (Skip, the cross, Escape). {@link #next()}, {@link #previous()}, {@link #goTo(int)},
 * {@link #start()} and {@link #close()} called from the code tell nobody.
 *
 * <p>A step whose target is not found or not shown shows its card in the middle of the window, with no hole, and one
 * warning in the log. The target is scrolled into view first, and the hole follows it when the window or a scroll view
 * moves it. Between two steps the hole and the card glide ({@code move-animation} of the style {@code Tour}), at once
 * when the animations are off.
 */
public final class Tour {
	private static final Logger LOGGER = LoggerFactory.getLogger(Tour.class);

	private final List<TourStep> steps = new ArrayList<>();
	private final List<IntConsumer> stepListeners = new ArrayList<>();
	private final List<IntConsumer> skipListeners = new ArrayList<>();
	private final List<Runnable> finishListeners = new ArrayList<>();
	private boolean veil = true;
	private boolean closeOnEscape = true;
	private int current = -1;
	private TourOverlay overlay = null;

	private Tour() {}

	/**
	 * A tour with no step yet.
	 * @return the tour
	 */
	public static Tour create() {
		return new Tour();
	}

	/**
	 * Add a step at the end.
	 * @param step the step (not null)
	 * @return this tour
	 * @throws IllegalArgumentException when the step is null
	 */
	public Tour step(final TourStep step) {
		if (step == null) {
			throw new IllegalArgumentException("Tour.step(null): a step is a TourStep (TourStep.at(widget), TourStep.centered())");
		}
		this.steps.add(step);
		if (this.overlay != null) {
			this.overlay.stepsChanged();
		}
		return this;
	}

	/** @return the number of steps */
	public int getStepCount() {
		return this.steps.size();
	}

	/**
	 * Whether the window is dimmed around the target (the default). Without it only the edge of the hole is drawn.
	 * @param dim true to dim
	 * @return this tour
	 */
	public Tour veil(final boolean dim) {
		this.veil = dim;
		if (this.overlay != null) {
			this.overlay.styleChanged();
		}
		return this;
	}

	/**
	 * Whether Escape ends the tour (the default); when false the key does nothing.
	 * @param close true for Escape to close the tour
	 * @return this tour
	 */
	public Tour closeOnEscape(final boolean close) {
		this.closeOnEscape = close;
		return this;
	}

	/**
	 * Listen to the user going to another step (Next, Previous, Left, Right).
	 * @param listener the listener, given the index of the new step
	 * @return this tour
	 */
	public Tour onStepChange(final IntConsumer listener) {
		if (listener != null) {
			this.stepListeners.add(listener);
		}
		return this;
	}

	/**
	 * Listen to the user ending the tour with the Finish button of the last step.
	 * @param listener the listener
	 * @return this tour
	 */
	public Tour onFinish(final Runnable listener) {
		if (listener != null) {
			this.finishListeners.add(listener);
		}
		return this;
	}

	/**
	 * Listen to the user leaving the tour before its end (Skip, the cross, Escape).
	 * @param listener the listener, given the index of the step the tour was left at
	 * @return this tour
	 */
	public Tour onSkip(final IntConsumer listener) {
		if (listener != null) {
			this.skipListeners.add(listener);
		}
		return this;
	}

	/**
	 * Start at the first step, over the window of the context.
	 * @throws IllegalStateException when there is no step or no window
	 */
	public void start() {
		start(0, null);
	}

	/**
	 * Start at the first step, over a window.
	 * @param window the window (not null)
	 * @throws IllegalStateException when there is no step
	 */
	public void start(final Window window) {
		start(0, window);
	}

	/**
	 * Start at a step, over the window of the context.
	 * @param index the step to start at
	 * @throws IllegalArgumentException when there is no such step
	 */
	public void start(final int index) {
		start(index, null);
	}

	private void start(final int index, final Window window) {
		if (this.steps.isEmpty()) {
			throw new IllegalStateException("Tour.start(): the tour has no step (Tour.step(TourStep.at(widget)))");
		}
		checkIndex(index, "start");
		if (this.overlay != null) {
			close();
		}
		this.current = index;
		final TourOverlay shown = new TourOverlay(this);
		this.overlay = shown;
		try {
			if (window == null) {
				shown.show();
			} else {
				shown.show(window);
			}
		} catch (final RuntimeException ex) {
			this.overlay = null;
			this.current = -1;
			throw ex;
		}
	}

	/**
	 * Go to the next step (the last one stays: it ends with {@link #close()} or its Finish button). No event. Nothing
	 * when the tour is not running ({@link #isRunning()}: a tour whose window is not the one displayed stays where it is).
	 */
	public void next() {
		if (isRunning() && this.current + 1 < this.steps.size()) {
			goToStep(this.current + 1);
		}
	}

	/** Go to the previous step (the first one stays). No event. Nothing when the tour is not running. */
	public void previous() {
		if (isRunning() && this.current > 0) {
			goToStep(this.current - 1);
		}
	}

	/**
	 * Go to a step. No event. Nothing when the tour is not running ({@link #isRunning()}).
	 * @param index the step
	 * @throws IllegalArgumentException when there is no such step
	 */
	public void goTo(final int index) {
		checkIndex(index, "goTo");
		if (isRunning()) {
			goToStep(index);
		}
	}

	/** End the tour. No event; nothing when it is not running. */
	public void close() {
		final TourOverlay shown = this.overlay;
		if (shown != null) {
			this.overlay = null;
			this.current = -1;
			shown.close(CloseResult.CANCELLED);
		}
	}

	/**
	 * @return whether the tour is shown: its pop-up is on a window and that window is the one displayed (false while
	 *         another window is displayed, and once its window was destroyed)
	 */
	public boolean isRunning() {
		return this.overlay != null && this.overlay.isDisplayed();
	}

	/** @return the index of the step shown, -1 when the tour is not running */
	public int getCurrent() {
		return isRunning() ? this.current : -1;
	}

	/**
	 * What the tour drew in its last frame, in pixels of the window (bottom left origin, y up): for the tests of the
	 * geometry, not for an application. A rectangle is {left, bottom, right, top}.
	 * @param veil the rectangles of the dimming around the hole (they do not overlap; the corners of the hole are fans on top)
	 * @param hole the hole around the target, null when the card is centred
	 * @param spotRadius the radius of the corners of the hole
	 * @param card the frame of the card
	 * @param side the side of the target the card is on, null when centred
	 * @param arrow the tip then the two points of the base of the arrow of the card, empty when none
	 */
	public record Drawn(List<float[]> veil, float[] hole, float spotRadius, float[] card, PopoverPosition side, List<Vector2f> arrow) {
	}

	/** @return what the last frame drew, null when the tour is not running or nothing is placed yet (for the tests) */
	public Drawn getDrawn() {
		return isRunning() ? this.overlay.drawn() : null;
	}

	private void checkIndex(final int index, final String call) {
		if (index < 0 || index >= this.steps.size()) {
			throw new IllegalArgumentException("Tour." + call + "(" + index + "): the steps go from 0 to " + (this.steps.size() - 1));
		}
	}

	private void goToStep(final int index) {
		this.current = index;
		this.overlay.showStep(index);
	}

	// ========================================================================
	// What the overlay reads and the actions of the user
	// ========================================================================

	List<TourStep> steps() {
		return this.steps;
	}

	int current() {
		return this.current;
	}

	boolean hasVeil() {
		return this.veil;
	}

	boolean escapeCloses() {
		return this.closeOnEscape;
	}

	/** The overlay left the window by itself (a close of the pop-up): the tour is over, with no event. */
	void overlayClosed(final TourOverlay closed) {
		if (this.overlay == closed) {
			this.overlay = null;
			this.current = -1;
		}
	}

	/** @return whether the overlay is the one of the tour and it shows this step (a {@code beforeShow} may have closed the tour) */
	boolean owns(final TourOverlay shown, final int index) {
		return this.overlay == shown && this.current == index;
	}

	void warn(final String message) {
		LOGGER.warn(message);
	}

	/** Next or Right: the next step, and the event. */
	void userNext() {
		if (this.overlay != null && this.current + 1 < this.steps.size()) {
			final int index = this.current + 1;
			goToStep(index);
			// a beforeShow that closed the tour (or went elsewhere) ends the move: no event
			if (this.overlay != null && this.current == index) {
				emitStep(index);
			}
		}
	}

	/** Previous or Left: the previous step, and the event. */
	void userPrevious() {
		if (this.overlay != null && this.current > 0) {
			final int index = this.current - 1;
			goToStep(index);
			if (this.overlay != null && this.current == index) {
				emitStep(index);
			}
		}
	}

	/** Finish: the end of the tour, and the event. */
	void userFinish() {
		if (this.overlay == null) {
			return;
		}
		close();
		for (final Runnable listener : new ArrayList<>(this.finishListeners)) {
			run(listener);
		}
	}

	/** Skip, the cross or Escape: the end of the tour, and the event with the step left. */
	void userSkip() {
		if (this.overlay == null) {
			return;
		}
		final int left = this.current;
		close();
		for (final IntConsumer listener : new ArrayList<>(this.skipListeners)) {
			accept(listener, left);
		}
	}

	private void emitStep(final int index) {
		for (final IntConsumer listener : new ArrayList<>(this.stepListeners)) {
			accept(listener, index);
		}
	}

	private static void run(final Runnable listener) {
		try {
			listener.run();
		} catch (final Throwable ex) {
			LOGGER.error("A Tour listener threw", ex);
		}
	}

	private static void accept(final IntConsumer listener, final int index) {
		try {
			listener.accept(index);
		} catch (final Throwable ex) {
			LOGGER.error("A Tour listener threw", ex);
		}
	}
}
