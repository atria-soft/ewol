package org.atriasoft.ewol.widget.meta;

import java.lang.ref.WeakReference;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The tooltips of a window: one small card at a time, in a layer of its own above the popups, the popovers and
 * the toasts. A widget gets one with {@code widget.tooltip("text")} (see {@link Widget#setTooltip}); it
 * only keeps the text, the card is built when it is shown.
 *
 * <p>The behaviour is the one of a desktop:</p>
 * <ul>
 *   <li>the card shows once the pointer rested {@link #SHOW_DELAY_SECONDS} on a widget with a tooltip;</li>
 *   <li>after one was shown, the next widget with a tooltip shows its card at once (warm mode), until
 *   {@link #WARM_SECONDS} pass with none;</li>
 *   <li>it goes when the pointer leaves the widget, on a mouse press or the wheel, on a key, when the widget is
 *   hidden, disabled, removed or destroyed, and when the keyboard focus moves. After a press or a key it does
 *   not come back until the pointer left the widget;</li>
 *   <li>a focus given on behalf of the keyboard ({@link Widget#requestFocus(FocusCause.KEYBOARD)}) shows it at once;</li>
 *   <li>it is placed under the pointer (under the widget for a small one), above when there is no room, and
 *   kept inside the window;</li>
 *   <li>it takes no focus and no event: a click goes to what is under it.</li>
 * </ul>
 *
 * <p>Look: the styles {@code Tooltip} (the card; {@code max-width} is the width at which the text wraps) and
 * {@code Tooltip.text} (the text) of the theme.</p>
 */
public class TooltipManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(TooltipManager.class);

	/** How long the pointer rests on a widget before its tooltip shows. */
	public static final float SHOW_DELAY_SECONDS = 0.6f;
	/** How long after a tooltip the next one still shows at once. */
	public static final float WARM_SECONDS = 0.5f;
	/** The name of the style of the card. */
	public static final String STYLE = "Tooltip";
	/** The name of the style of its text. */
	public static final String TEXT_STYLE = "Tooltip.text";
	/** How far the pointer may move and still count as resting, in pixels. */
	static final float MOVE_TOLERANCE = 2.0f;
	/** The room between the card and what it is under (or over). */
	static final float GAP = 4.0f;
	/** The height of the pointer image under its hot spot: the card goes under it. */
	static final float POINTER_HEIGHT = 16.0f;
	/** A widget up to this size is the anchor of its card (centered under it), a larger one anchors it on the pointer. */
	static final float COMPACT_WIDTH = 160.0f;
	static final float COMPACT_HEIGHT = 80.0f;
	/** The width at which the text wraps when the theme says none. */
	static final float DEFAULT_MAX_WIDTH = 320.0f;

	/** A label of the card: it is not in the tree, a change of it needs no layout of the window. */
	private static final class QuietLabel extends Label {
		@Override
		public void requestLayout() {
		}
	}

	/** The card: the same, its content is laid out by the manager. */
	private static final class QuietBox extends Box {
		@Override
		public void requestLayout() {
		}
	}

	private enum Phase {
		/** Nothing: no tooltip is waiting or shown. */
		IDLE,
		/** The pointer is on a widget with a tooltip, the delay runs. */
		PENDING,
		/** The card is shown. */
		SHOWN
	}

	/** Nobody: a reference is immutable, this one is shared instead of one allocated per mouse move. */
	private static final WeakReference<Widget> NONE = new WeakReference<>(null);

	private final Window windows;
	private Vector2f windowSize = Vector2f.ZERO;

	private Phase phase = Phase.IDLE;
	/** The widget whose tooltip is waiting or shown. */
	private WeakReference<Widget> owner = NONE;
	/** A widget whose tooltip a press or a key closed: it does not come back until the pointer left it. */
	private WeakReference<Widget> suppressed = NONE;
	/** Shown for the keyboard focus: the pointer has nothing to do with it. */
	private boolean fromFocus = false;
	private float elapsed = 0.0f;
	/** Where the pointer rested last (the hot spot of the pointer the card is placed under). */
	private Vector2f pointer = Vector2f.ZERO;
	/** What is left of the warm mode (the next tooltip shows at once while it is positive). */
	private float warmRemaining = 0.0f;
	/** The card, null until a tooltip is shown. */
	private Box frame = null;
	private Connection tickConnection = null;

	/**
	 * @param windows the window the tooltips are shown in
	 */
	public TooltipManager(final Window windows) {
		this.windows = windows;
	}

	// ========================================================================
	// What tells the manager
	// ========================================================================

	/**
	 * The pointer moves over a widget (called by {@link Widget#systemEventInput}). It starts the delay of
	 * the tooltip of the widget, or of the widget it is in, or shows it at once in warm mode.
	 * @param target the widget under the pointer
	 * @param position the position of the pointer
	 */
	public void onHover(final Widget target, final Vector2f position) {
		final Widget widget = target == null ? null : WidgetInternals.getTooltipOwner(target);
		if (widget == null) {
			// a place without tooltip: the one waiting or shown (not for the focus) goes
			if (this.suppressed != NONE) {
				this.suppressed = NONE;
			}
			if (this.phase != Phase.IDLE && !this.fromFocus) {
				hide(true);
			}
			return;
		}
		if (!widget.canShowTooltip()) {
			if (this.phase != Phase.IDLE && !this.fromFocus) {
				hide(true);
			}
			return;
		}
		if (this.suppressed != NONE) {
			if (widget == this.suppressed.get()) {
				return;
			}
			this.suppressed = NONE;
		}
		if (this.phase != Phase.IDLE && widget == this.owner.get()) {
			// the pointer takes over from the keyboard focus: the card goes when the pointer leaves
			if (this.fromFocus) {
				this.fromFocus = false;
				startTick();
			}
			if (this.phase == Phase.PENDING && hasMoved(position)) {
				this.elapsed = 0.0f;
				this.pointer = position;
			}
			return;
		}
		final boolean warm = this.phase == Phase.SHOWN || this.warmRemaining > 0.0f;
		removeFrame();
		this.owner = new WeakReference<>(widget);
		this.fromFocus = false;
		this.pointer = position;
		this.elapsed = 0.0f;
		if (warm) {
			show();
		} else {
			this.phase = Phase.PENDING;
			this.warmRemaining = 0.0f;
			startTick();
		}
	}

	/**
	 * The pointer left a widget (called by {@link Widget#systemEventInput}): the tooltip of the widget it left
	 * goes if the pointer is not on it any more (it may only have gone from a part of it to another), and a
	 * widget whose tooltip a click closed may show it again.
	 */
	public void onPointerLeave() {
		final Vector2f position = Ewol.getContext().getMousePosition();
		final Widget closed = this.suppressed.get();
		if (closed != null && (position == null || !isPointerOn(closed, position))) {
			this.suppressed = NONE;
		}
		if (this.phase != Phase.IDLE && !this.fromFocus) {
			step(0.0f, position);
		}
	}

	/**
	 * A widget got the keyboard focus: its tooltip, or the one of the widget it is in, shows at once.
	 * @param widget the widget that got it
	 */
	public void onKeyboardFocus(final Widget widget) {
		final Widget tipOwner = widget == null ? null : WidgetInternals.getTooltipOwner(widget);
		if (tipOwner == null || !tipOwner.canShowTooltip()) {
			return;
		}
		removeFrame();
		// no clock for a focus: it is checked when the focus or the tree changes
		stopTick();
		this.owner = new WeakReference<>(tipOwner);
		this.fromFocus = true;
		this.elapsed = 0.0f;
		show();
	}

	/**
	 * A widget lost the keyboard focus: the tooltip it showed goes.
	 * @param widget the widget that lost it
	 */
	public void onFocusLost(final Widget widget) {
		if (this.phase != Phase.IDLE && this.fromFocus && widget != null && WidgetInternals.getTooltipOwner(widget) == this.owner.get()) {
			hide(false);
		}
	}

	/**
	 * A mouse press, the wheel, a key: the tooltip goes, and does not come back before the pointer left its
	 * widget. Called by the context for each such input.
	 */
	public void dismiss() {
		if (this.phase == Phase.IDLE) {
			return;
		}
		if (!this.fromFocus) {
			this.suppressed = this.owner;
		}
		hide(false);
	}

	/** The pointer left the window: nothing stays. */
	public void onPointerLeftWindow() {
		this.suppressed = NONE;
		if (this.phase != Phase.IDLE && !this.fromFocus) {
			hide(false);
		}
	}

	/**
	 * A widget with a tooltip changed its text, was hidden or disabled: one shown for it follows or goes.
	 * @param widget the widget
	 */
	public void onOwnerChanged(final Widget widget) {
		if (this.phase == Phase.IDLE || widget != this.owner.get()) {
			return;
		}
		if (!widget.hasTooltip() || !widget.canShowTooltip()) {
			hide(false);
		} else if (this.phase == Phase.SHOWN) {
			// the same widget with another text: the card is made again
			removeFrame();
			show();
		}
	}

	/**
	 * A widget with a tooltip was destroyed or taken out of its parent: the tooltip goes.
	 * @param widget the widget
	 */
	public void onOwnerRemoved(final Widget widget) {
		if (this.phase != Phase.IDLE && widget == this.owner.get()) {
			hide(false);
		}
	}

	/**
	 * The tree changed (a widget hidden, disabled, destroyed or taken out of its parent): a waiting or shown
	 * tooltip is checked again, so that one for the focus does not stay up over a part that is gone.
	 */
	public void onTreeChanged() {
		if (this.phase == Phase.IDLE) {
			return;
		}
		final Widget widget = this.owner.get();
		if (widget == null || !widget.hasTooltip() || !widget.canShowTooltip()
				|| this.fromFocus && !isFocused(widget)) {
			hide(false);
		}
	}

	/** Whether the widget with the keyboard focus is this one, or a widget in it. */
	private static boolean isFocused(final Widget widget) {
		final WidgetManager manager = Ewol.getContext().getWidgetManager();
		final Widget focused = manager == null ? null : manager.focusGet();
		return focused != null && WidgetInternals.getTooltipOwner(focused) == widget;
	}

	/**
	 * The window changed size: a shown card is placed again.
	 * @param size the size of the window
	 */
	public void onWindowChangeSize(final Vector2f size) {
		this.windowSize = size;
		if (this.phase == Phase.SHOWN && this.frame != null) {
			// only placed again: building a card asks the window for a layout, which would come back here
			final Widget widget = this.owner.get();
			if (widget != null) {
				layOut(widget);
			} else {
				hide(false);
			}
		}
	}

	// ========================================================================
	// State
	// ========================================================================

	/** @return true while a card is shown */
	public boolean isShown() {
		return this.phase == Phase.SHOWN;
	}

	/** @return true while the delay of a tooltip runs (the pointer rests on a widget that has one) */
	public boolean isPending() {
		return this.phase == Phase.PENDING;
	}

	/** @return true when the next tooltip would show at once */
	public boolean isWarm() {
		return this.phase == Phase.SHOWN || this.warmRemaining > 0.0f;
	}

	/** @return the widget whose tooltip is waiting or shown, null for none */
	public Widget getOwner() {
		return this.phase == Phase.IDLE ? null : this.owner.get();
	}

	/** @return the card, null while no tooltip is shown (nothing is built before) */
	public Box getFrame() {
		return this.frame;
	}

	/** @return the bottom-left corner of the card (its box without the margin of its shadow), the origin when none */
	public Vector2f getFrameOrigin() {
		if (this.frame == null) {
			return Vector2f.ZERO;
		}
		final Insets margin = this.frame.getMarginPx();
		return this.frame.getOrigin().add(margin.left(), margin.bottom());
	}

	/** @return the size of the card (its box without the margin of its shadow), zero when none */
	public Vector2f getFrameSize() {
		if (this.frame == null) {
			return Vector2f.ZERO;
		}
		final Insets margin = this.frame.getMarginPx();
		return Vector2f.max(Vector2f.ZERO, this.frame.getSize().less(margin.toVector2f()));
	}

	// ========================================================================
	// The delay and the watch
	// ========================================================================

	private void startTick() {
		if (this.tickConnection == null || !this.tickConnection.isConnected()) {
			this.tickConnection = UiLoop.FRAME.connect(this::onPeriodicCall);
		}
	}

	private void stopTick() {
		if (this.tickConnection != null) {
			this.tickConnection.close();
			this.tickConnection = null;
		}
	}

	private void onPeriodicCall(final EventTime event) {
		step(event.getTimeDeltaCallSecond(), Ewol.getContext().getMousePosition());
	}

	/**
	 * One step of the clock: the delay runs while the pointer rests on the widget, the card goes when the
	 * pointer left it or the widget cannot have one any more, the warm mode runs out.
	 * @param deltaSeconds the time since the previous step
	 * @param pointerNow the position of the pointer in the window, null when it never moved
	 */
	void step(final float deltaSeconds, final Vector2f pointerNow) {
		if (this.phase == Phase.IDLE) {
			this.warmRemaining -= deltaSeconds;
			if (this.warmRemaining <= 0.0f) {
				this.warmRemaining = 0.0f;
				stopTick();
			}
			return;
		}
		final Widget widget = this.owner.get();
		if (widget == null || !widget.canShowTooltip() || !widget.hasTooltip()) {
			hide(false);
			return;
		}
		if (this.fromFocus) {
			if (!isFocused(widget)) {
				hide(false);
			}
			return;
		}
		if (pointerNow == null || !isPointerOn(widget, pointerNow)) {
			this.suppressed = NONE;
			hide(true);
			return;
		}
		if (this.phase == Phase.PENDING) {
			if (hasMoved(pointerNow)) {
				this.elapsed = 0.0f;
				this.pointer = pointerNow;
				return;
			}
			this.elapsed += deltaSeconds;
			if (this.elapsed >= SHOW_DELAY_SECONDS) {
				show();
			}
		}
	}

	private boolean hasMoved(final Vector2f position) {
		return Math.abs(position.x() - this.pointer.x()) > MOVE_TOLERANCE
				|| Math.abs(position.y() - this.pointer.y()) > MOVE_TOLERANCE;
	}

	/**
	 * Whether the pointer is inside the widget. A widget that something covers is not told here: a press
	 * closes the tooltip, and the next move over what covers it replaces it.
	 */
	private static boolean isPointerOn(final Widget widget, final Vector2f position) {
		final Vector2f origin = widget.getOrigin();
		final Vector2f size = widget.getSize();
		return position.x() >= origin.x() && position.y() >= origin.y() && position.x() <= origin.x() + size.x()
				&& position.y() <= origin.y() + size.y();
	}

	// ========================================================================
	// The card
	// ========================================================================

	private void show() {
		final Widget widget = this.owner.get();
		if (widget == null || !widget.hasTooltip() || !widget.canShowTooltip()) {
			hide(false);
			return;
		}
		removeFrame();
		this.frame = buildFrame(widget.getTooltipTitle(), widget.getTooltip());
		layOut(widget);
		this.phase = Phase.SHOWN;
		this.warmRemaining = 0.0f;
		this.elapsed = 0.0f;
		if (!this.fromFocus) {
			startTick();
		}
		markGlobalRedraw();
		LOGGER.debug("Tooltip shown: {}", widget.getTooltip());
	}

	/**
	 * Build the card: a box of the style {@code Tooltip} with a label of the style {@code Tooltip.text}. The
	 * texts are plain, translated when the application has a translation of them, wrapped at the
	 * {@code max-width} of the style; the title, if any, is a bold line above the text.
	 */
	private static Box buildFrame(final String title, final String text) {
		final Box box = new QuietBox();
		box.setStyleName(STYLE);
		final float maxWidth = scaled(box.getStyle().number("max-width", StyleState.NORMAL, DEFAULT_MAX_WIDTH));
		// the width of the text: the card's, less its border and padding (the margin holds the shadow, outside)
		final float width = Math.max(scaled(16.0f), maxWidth - box.getBorderInsideAggregation().toVector2f().x());
		final Label label = new QuietLabel();
		label.setAutoTranslate(false);
		label.setStyleName(TEXT_STYLE);
		final StringBuilder markup = new StringBuilder();
		if (title != null) {
			markup.append(wrap(ETranslate.get(title), width, true));
		}
		if (text != null) {
			if (title != null) {
				markup.append("<br/>");
			}
			markup.append(wrap(ETranslate.get(text), width, false));
		}
		label.setMarkup(markup.toString());
		box.setContent(label);
		return box;
	}

	/**
	 * The markup of a plain text wrapped at a width: the lines are cut at the spaces (a label measures a text
	 * in one line), a word wider than the width is cut where it stops fitting, a line feed ("\n", "\r\n" or
	 * "\r") starts a new line.
	 * @param raw the plain text
	 * @param maxWidth the width of the widest line, in pixels
	 * @param bold true to measure and write the lines in bold
	 * @return the markup to give to a label of the style {@link #TEXT_STYLE}
	 */
	static String wrap(final String raw, final float maxWidth, final boolean bold) {
		final String text = raw.replace("\r\n", "\n").replace('\r', '\n');
		final Label probe = new QuietLabel();
		probe.setAutoTranslate(false);
		probe.setStyleName(TEXT_STYLE);
		if (text.indexOf('\n') < 0 && widthOf(probe, text, bold) <= maxWidth) {
			return line(text, bold);
		}
		final StringBuilder out = new StringBuilder();
		final String[] paragraphs = text.split("\n", -1);
		for (int iii = 0; iii < paragraphs.length; iii++) {
			if (iii > 0) {
				out.append("<br/>");
			}
			String current = "";
			for (final String word : paragraphs[iii].split(" +")) {
				if (word.isEmpty()) {
					continue;
				}
				final String candidate = current.isEmpty() ? word : current + " " + word;
				if (widthOf(probe, candidate, bold) <= maxWidth) {
					current = candidate;
					continue;
				}
				if (!current.isEmpty()) {
					out.append(line(current, bold)).append("<br/>");
				}
				// the word alone: cut where it stops fitting, as many times as needed
				current = word;
				while (current.codePointCount(0, current.length()) > 1 && widthOf(probe, current, bold) > maxWidth) {
					final int cut = fittingPrefix(probe, current, maxWidth, bold);
					out.append(line(current.substring(0, cut), bold)).append("<br/>");
					current = current.substring(cut);
				}
			}
			out.append(line(current, bold));
		}
		return out.toString();
	}

	/** The length of the longest start of a word that fits the width, one character at least. */
	private static int fittingPrefix(final Label probe, final String word, final float maxWidth, final boolean bold) {
		final int first = word.offsetByCodePoints(0, 1);
		int cut = first;
		int next = first;
		while (next < word.length()) {
			next = word.offsetByCodePoints(next, 1);
			if (widthOf(probe, word.substring(0, next), bold) > maxWidth) {
				break;
			}
			cut = next;
		}
		return cut;
	}

	/** A plain line as markup. */
	private static String line(final String plain, final boolean bold) {
		if (plain.isEmpty()) {
			return "";
		}
		return bold ? "<b>" + TextBase.escapeMarkup(plain) + "</b>" : TextBase.escapeMarkup(plain);
	}

	private static float widthOf(final Label probe, final String plain, final boolean bold) {
		probe.setMarkup(line(plain, bold));
		WidgetInternals.measure(probe);
		return probe.getMeasuredMinSize().x();
	}

	/**
	 * A length in logical pixels in pixels of the screen (the UI scale).
	 * @param logical the length in logical pixels
	 * @return the length in pixels of the screen
	 */
	private static float scaled(final float logical) {
		return logical * Ewol.getUiScale();
	}

	/** Size the card and place it. */
	private void layOut(final Widget widget) {
		final Box box = this.frame;
		final Insets margin = box.getMarginPx();
		WidgetInternals.measure(box);
		final Vector2f boxSize = box.getMeasuredMinSize();
		final Vector2f frameSize = Vector2f.max(Vector2f.ZERO, boxSize.less(margin.toVector2f()));
		final Vector2f window = currentWindowSize();
		final Vector2f frameOrigin = placeFrame(anchorOrigin(widget), anchorSize(widget), frameSize, window, scaled(GAP));
		WidgetInternals.setOrigin(box, frameOrigin.less(margin.left(), margin.bottom()));
		WidgetInternals.setSize(box, boxSize);
		WidgetInternals.onLayout(box);
	}

	private boolean isCompact(final Widget widget) {
		return widget.getSize().x() <= scaled(COMPACT_WIDTH) && widget.getSize().y() <= scaled(COMPACT_HEIGHT);
	}

	/** Under what the card goes: a small widget, or the pointer. */
	private Vector2f anchorOrigin(final Widget widget) {
		if (this.fromFocus || isCompact(widget)) {
			return widget.getOrigin();
		}
		return new Vector2f(this.pointer.x(), this.pointer.y() - POINTER_HEIGHT);
	}

	private Vector2f anchorSize(final Widget widget) {
		if (this.fromFocus || isCompact(widget)) {
			return widget.getSize();
		}
		return new Vector2f(0.0f, POINTER_HEIGHT);
	}

	private Vector2f currentWindowSize() {
		return this.windowSize.equals(Vector2f.ZERO) ? this.windows.getSize() : this.windowSize;
	}

	/**
	 * Where a card goes: under the anchor, centered on it, above it when there is no room below, then kept
	 * inside the window. In ewol the y axis goes up.
	 * @param anchorOrigin the bottom-left corner of what the card is placed against
	 * @param anchorSize the size of that (a pointer is a thin one)
	 * @param frameSize the size of the card, without the margin of its shadow
	 * @param window the size of the window
	 * @param gap the room between the card and the anchor
	 * @return the bottom-left corner of the card, in whole pixels
	 */
	public static Vector2f placeFrame(final Vector2f anchorOrigin, final Vector2f anchorSize, final Vector2f frameSize,
			final Vector2f window, final float gap) {
		final float centerX = anchorOrigin.x() + anchorSize.x() * 0.5f;
		final float belowY = anchorOrigin.y() - gap - frameSize.y();
		final float aboveY = anchorOrigin.y() + anchorSize.y() + gap;
		final float spaceBelow = anchorOrigin.y();
		final float spaceAbove = window.y() - (anchorOrigin.y() + anchorSize.y());
		float yyy;
		if (belowY >= 0.0f) {
			yyy = belowY;
		} else if (aboveY + frameSize.y() <= window.y()) {
			yyy = aboveY;
		} else {
			// neither side has room for the whole card: the one with more, then kept inside
			yyy = spaceBelow >= spaceAbove ? belowY : aboveY;
		}
		float xxx = centerX - frameSize.x() * 0.5f;
		xxx = Math.max(0.0f, Math.min(xxx, window.x() - frameSize.x()));
		yyy = Math.max(0.0f, Math.min(yyy, window.y() - frameSize.y()));
		return new Vector2f(Math.round(xxx), Math.round(yyy));
	}

	private void removeFrame() {
		if (this.frame != null) {
			this.frame = null;
			markGlobalRedraw();
		}
	}

	/**
	 * The card goes and nothing waits.
	 * @param warm true when the next tooltip shows at once for a short while (the pointer just left)
	 */
	private void hide(final boolean warm) {
		removeFrame();
		final boolean wasShown = this.phase == Phase.SHOWN;
		this.phase = Phase.IDLE;
		this.fromFocus = false;
		this.elapsed = 0.0f;
		this.warmRemaining = warm && wasShown ? WARM_SECONDS : 0.0f;
		if (this.warmRemaining <= 0.0f) {
			stopTick();
		}
	}

	// ========================================================================
	// Layer: drawing
	// ========================================================================

	/** Called by the window when it regenerates its display. */
	public void onRegenerateDisplay() {
		if (this.frame != null) {
			WidgetInternals.systemRegenerateDisplay(this.frame);
		}
	}

	/**
	 * Called by the window after everything else is drawn.
	 * @param displayProp the drawing area
	 */
	public void onDraw(final DrawProperty displayProp) {
		final Box card = this.frame;
		if (card != null) {
			WidgetInternals.systemDraw(card, displayProp.withLimit(card.getOrigin(), card.getSize()));
		}
	}

	private static void markGlobalRedraw() {
		final WidgetManager manager = Ewol.getContext().getWidgetManager();
		if (manager != null) {
			manager.markDrawingIsNeeded();
		}
	}
}
