/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.nio.file.Path;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.context.DragStatus;
import org.atriasoft.gale.context.DropData;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The drag and drop of a window: a press on a {@link DragSource} that moves past the threshold of the theme becomes a
 * drag, a ghost follows the pointer, the {@link DropTarget} under it shows whether it takes it, the release drops it or
 * sends the ghost back. Files and texts dragged from other programs reach the targets the same way
 * ({@link #onExternal}). The window owns it ({@link Window#getDragManager()}), its context feeds it the pointer.
 *
 * <p>Theme (style {@code DragGhost}, a {@link Box}): the chip of the ghost ({@code background}, {@code radius},
 * {@code padding}, its text in {@code DragGhost.text}), {@code ghost-gap} (logical pixels between the pointer and the
 * chip), and {@code threshold} (logical pixels the pointer moves before a
 * press becomes a drag), {@code opacity} (of the ghost), {@code return-time} (seconds the ghost takes to go back),
 * {@code ok-color} and {@code refused-color} (the frame around a target), {@code frame-width}, {@code line-color} and
 * {@code line-width} (where a list or a tree inserts the drop), {@code scroll-zone} (logical pixels from the edge of a
 * scrolled view where the drag scrolls it) and {@code scroll-speed} (logical pixels per second).</p>
 */
public final class DragManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(DragManager.class);
	/** The style of the chip and of the drag and drop. */
	public static final String STYLE = "DragGhost";
	/** The style of the text of the chip. */
	public static final String TEXT_STYLE = "DragGhost.text";

	/** A widget out of the tree: a change of it needs no layout of the window. */
	private static final class QuietLabel extends Label {
		@Override
		public void requestLayout() {
		}
	}

	/** The chip of the ghost. */
	private static final class QuietBox extends Box {
		@Override
		public void requestLayout() {
		}
	}

	/** The frame around a target, or the line where a list inserts. */
	private static final class MarkLayer extends Widget {
		private final CompositingDrawing drawing = new CompositingGC();
		private Color color = Color.NONE;
		private float thickness = 0.0f;
		private boolean filled = false;

		@Override
		public void requestLayout() {
		}

		void show(final Vector2f origin, final Vector2f size, final Color color, final float thickness,
				final boolean filled) {
			setOrigin(origin);
			setSize(size);
			this.color = color;
			this.thickness = thickness;
			this.filled = filled;
			requestRedraw();
		}

		@Override
		protected Widget getWidgetAtPos(final Vector2f pos) {
			return null;
		}

		@Override
		protected void onDraw() {
			this.drawing.draw();
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			this.drawing.clear();
			if (this.color.a() > 0) {
				final float w = this.size.x();
				final float h = this.size.y();
				this.drawing.setColor(this.color);
				if (this.filled) {
					this.drawing.setPos(Vector2f.ZERO);
					this.drawing.rectangleWidth(new Vector2f(w, h));
				} else {
					final float t = Math.min(this.thickness, Math.min(w, h) * 0.5f);
					this.drawing.setPos(Vector2f.ZERO);
					this.drawing.rectangleWidth(new Vector2f(w, t));
					this.drawing.setPos(new Vector2f(0.0f, h - t));
					this.drawing.rectangleWidth(new Vector2f(w, t));
					this.drawing.setPos(new Vector2f(0.0f, t));
					this.drawing.rectangleWidth(new Vector2f(t, h - 2 * t));
					this.drawing.setPos(new Vector2f(w - t, t));
					this.drawing.rectangleWidth(new Vector2f(t, h - 2 * t));
				}
			}
			this.drawing.flush();
		}
	}

	private final Window window;
	// a press on a source, not a drag yet
	private Widget armedWidget = null;
	private Vector2f armedAt = null;
	// the drag
	private boolean dragging = false;
	private DragPayload payload = null;
	private DragSource source = null;
	private Widget sourceWidget = null;
	private Vector2f pointer = Vector2f.ZERO;
	private boolean copy = false;
	// the target under the pointer
	private Widget hoverTarget = null;
	private boolean hoverTakes = false;
	// a drag of another program
	private DragPayload external = null;
	private boolean externalAccepted = false;
	// the drawing
	private Box chip = null;
	private Widget ghost = null;
	private Vector2f ghostSize = Vector2f.ZERO;
	private Vector2f ghostOrigin = Vector2f.ZERO;
	private final MarkLayer mark = new MarkLayer();
	private boolean markShown = false;
	private Widget markClip = null;
	// the ghost going back
	private boolean returning = false;
	private long returnStart = 0;
	private Vector2f returnFrom = Vector2f.ZERO;
	private Vector2f returnTo = Vector2f.ZERO;
	private Connection tickConnection = null;

	DragManager(final Window window) {
		this.window = window;
	}

	// ========================================================================
	// State
	// ========================================================================

	/** @return true while the user drags something of this window */
	public boolean isDragging() {
		return this.dragging;
	}

	/** @return what is dragged now (by the user or by another program), null when nothing is */
	public DragPayload getPayload() {
		return this.dragging ? this.payload : this.external;
	}

	/** @return where the pointer of the drag is, in the window */
	public Vector2f getPointer() {
		return this.pointer;
	}

	/** @return whether the window took the drag of another program at its last position (the answer to the system) */
	public boolean isExternalAccepted() {
		return this.externalAccepted;
	}

	/** @return whether the window draws the frame or the line of a drop target over it now */
	public boolean isMarkShown() {
		return this.markShown;
	}

	/** @return true while the ghost goes back to its source */
	public boolean isReturning() {
		return this.returning;
	}

	// ========================================================================
	// The pointer
	// ========================================================================

	/**
	 * A mouse event of the window (its context calls it first).
	 * @param special the modifier keys
	 * @param pointerID the button (0 for a move with none)
	 * @param pos where, in the window
	 * @param state what happened
	 * @return true when the drag takes the event (the widgets do not get it)
	 */
	public boolean onPointer(final KeySpecial special, final int pointerID, final Vector2f pos, final KeyStatus state) {
		if (this.dragging) {
			this.copy = special != null && special.getCtrl();
			if (state == KeyStatus.move || state == KeyStatus.enter) {
				moveTo(pos);
			} else if (state == KeyStatus.up && pointerID == 1) {
				release(pos);
			}
			return true;
		}
		if (state == KeyStatus.down && pointerID == 1) {
			arm(pos);
			return false;
		}
		if (state == KeyStatus.up && pointerID == 1) {
			disarm();
			return false;
		}
		if (state == KeyStatus.move && this.armedWidget != null) {
			if (pointerID != 1) {
				// a move with no button held (0): the release was missed, outside the window for instance
				disarm();
				return false;
			}
			final float threshold = scaled(style().number("threshold", StyleState.NORMAL, 4.0f));
			if (pos.less(this.armedAt).length() >= threshold) {
				return start(pos, special);
			}
		}
		return false;
	}

	/** Cancel the drag (Escape): the ghost goes back to its source. */
	public void cancel() {
		if (!this.dragging) {
			return;
		}
		final DragPayload dragged = this.payload;
		final DragSource from = this.source;
		hover(null, false);
		endDrag(false);
		from.fireEnd(new DragSource.End(dragged, false, null));
	}

	private void arm(final Vector2f pos) {
		disarm();
		if (this.returning) {
			finishReturn();
		}
		final Widget under = WidgetInternals.getWidgetAtPos(this.window, pos);
		for (Widget it = under; it != null; it = WidgetInternals.parentOf(it)) {
			if (it.dragSource != null) {
				if (it.isDisabled()) {
					return;
				}
				this.armedWidget = it;
				this.armedAt = pos;
				return;
			}
		}
	}

	private void disarm() {
		this.armedWidget = null;
		this.armedAt = null;
	}

	private boolean start(final Vector2f pos, final KeySpecial special) {
		final Widget widget = this.armedWidget;
		final DragSource from = widget.dragSource;
		final Vector2f at = this.armedAt;
		disarm();
		if (from == null) {
			return false;
		}
		DragPayload dragged;
		try {
			dragged = from.payloadAt(at);
		} catch (final Throwable error) {
			LOGGER.error("The payload of a drag failed: no drag", error);
			dragged = null;
		}
		if (dragged == null) {
			return false;
		}
		this.dragging = true;
		this.payload = dragged;
		this.source = from;
		this.sourceWidget = widget;
		this.copy = special != null && special.getCtrl();
		this.returnTo = at;
		buildGhost(from, dragged);
		from.fireStart(dragged);
		startTick();
		moveTo(pos);
		return true;
	}

	private void moveTo(final Vector2f pos) {
		this.pointer = pos;
		placeGhost(pos);
		final Widget target = targetAt(pos);
		final boolean takes = target != null && target.dropTarget.takes(this.payload, pos, this.sourceWidget);
		hover(target, takes);
		updateMark();
		setCursor(target != null && !takes ? Cursor.notAllowed : Cursor.grabbing);
		markGlobalRedraw();
	}

	private void release(final Vector2f pos) {
		moveTo(pos);
		final DragPayload dragged = this.payload;
		final DragSource from = this.source;
		final Widget target = this.hoverTarget;
		if (target != null && this.hoverTakes) {
			final DropTarget.Drop drop = new DropTarget.Drop(dragged, pos, this.sourceWidget, this.copy);
			final DropTarget into = target.dropTarget;
			target.setDropState(StyleState.NORMAL);
			this.hoverTarget = null;
			this.hoverTakes = false;
			endDrag(true);
			into.fireDrop(drop);
			from.fireEnd(new DragSource.End(dragged, true, target));
			return;
		}
		hover(null, false);
		endDrag(false);
		from.fireEnd(new DragSource.End(dragged, false, null));
	}

	/** The drag is over: the ghost goes away (dropped) or back to its source. */
	private void endDrag(final boolean dropped) {
		this.dragging = false;
		this.payload = null;
		this.source = null;
		this.sourceWidget = null;
		this.markShown = false;
		this.markClip = null;
		if (!dropped && ThemeManager.isAnimations() && this.ghost != null) {
			this.returning = true;
			this.returnStart = ThemeManager.animationTime();
			this.returnFrom = this.ghostOrigin;
		} else {
			finishReturn();
		}
		markGlobalRedraw();
	}

	private void finishReturn() {
		this.returning = false;
		this.ghost = null;
		if (!this.dragging) {
			stopTick();
		}
		markGlobalRedraw();
	}

	// ========================================================================
	// Drags from other programs
	// ========================================================================

	/**
	 * A drag of another program over the window: files or a text, routed to the drop target under the pointer.
	 * @param status where the drag stands
	 * @param pos where the pointer is
	 * @param data what it carries (only its kind before the drop)
	 * @return true when a drop there is taken
	 */
	public boolean onExternal(final DragStatus status, final Vector2f pos, final DropData data) {
		if (status == DragStatus.LEAVE) {
			hover(null, false);
			updateMark();
			this.external = null;
			this.externalAccepted = false;
			markGlobalRedraw();
			return false;
		}
		final DragPayload dragged = payloadOf(data);
		this.external = dragged;
		this.pointer = pos;
		final Widget target = dragged == null ? null : targetAt(pos);
		final boolean takes = target != null && target.dropTarget.takes(dragged, pos, null);
		hover(target, takes);
		updateMark();
		this.externalAccepted = takes;
		if (status == DragStatus.DROP) {
			if (takes) {
				final DropTarget into = target.dropTarget;
				target.setDropState(StyleState.NORMAL);
				this.hoverTarget = null;
				this.hoverTakes = false;
				into.fireDrop(new DropTarget.Drop(dragged, pos, null, false));
			} else {
				hover(null, false);
			}
			this.markShown = false;
			this.external = null;
		}
		markGlobalRedraw();
		return takes;
	}

	private static DragPayload payloadOf(final DropData data) {
		if (data == null) {
			return null;
		}
		if (data.isFiles()) {
			final List<Path> files = data.files() == null ? List.of() : data.files();
			return DragPayload.files(files);
		}
		if (data.isText()) {
			return DragPayload.text(data.text() == null ? "" : data.text());
		}
		return null;
	}

	// ========================================================================
	// Targets
	// ========================================================================

	/** The drop target under a point: the widget there or its nearest parent that is one (enabled). */
	private Widget targetAt(final Vector2f pos) {
		final Widget under = WidgetInternals.getWidgetAtPos(this.window, pos);
		for (Widget it = under; it != null; it = WidgetInternals.parentOf(it)) {
			if (it.dropTarget != null) {
				return it.isDisabled() ? null : it;
			}
		}
		return null;
	}

	private void hover(final Widget target, final boolean takes) {
		final DragPayload dragged = getPayload();
		if (target != this.hoverTarget) {
			final Widget old = this.hoverTarget;
			this.hoverTarget = target;
			if (old != null) {
				old.setDropState(StyleState.NORMAL);
				if (old.dropTarget != null && dragged != null) {
					old.dropTarget.fireLeave(dragged);
				}
			}
			if (target != null && dragged != null) {
				target.dropTarget.fireEnter(dragged);
			}
		}
		this.hoverTakes = takes;
		if (target != null) {
			target.setDropState(takes ? StyleState.DROP_OK : StyleState.DROP_REFUSED);
		}
	}

	private void updateMark() {
		final Widget target = this.hoverTarget;
		if (target == null) {
			this.markShown = false;
			this.markClip = null;
			return;
		}
		final Style style = style();
		final DropTarget.Place place = target.dropTarget.place();
		if (place != null && this.hoverTakes) {
			final DropTarget.Mark where = place.mark();
			if (where != null) {
				final Color color = where.line() ? style.color("line-color", StyleState.NORMAL, Color.NONE)
						: style.color("ok-color", StyleState.NORMAL, Color.NONE);
				final float thickness = where.line() ? lineWidth()
						: scaled(style.number("frame-width", StyleState.NORMAL, 2.0f));
				if (where.line()) {
					// a line has no height of its own: a bar of the line width, centered on it
					final Vector2f lineOrigin = new Vector2f(where.origin().x(), where.origin().y() - thickness * 0.5f);
					this.mark.show(lineOrigin, new Vector2f(where.size().x(), thickness), color, thickness, true);
				} else {
					this.mark.show(where.origin(), where.size(), color, thickness, false);
				}
				this.markShown = true;
				this.markClip = target;
				return;
			}
		}
		final Color color = this.hoverTakes ? style.color("ok-color", StyleState.NORMAL, Color.NONE)
				: style.color("refused-color", StyleState.NORMAL, Color.NONE);
		final float thickness = scaled(style.number("frame-width", StyleState.NORMAL, 2.0f));
		this.mark.show(target.getOrigin(), target.getSize(), color, thickness, false);
		this.markShown = true;
		this.markClip = target;
	}

	/** The thickness of the line where a list or a tree inserts, in pixels: for the places of the widgets. */
	float lineWidth() {
		return scaled(style().number("line-width", StyleState.NORMAL, 2.0f));
	}

	// ========================================================================
	// The ghost
	// ========================================================================

	private void buildGhost(final DragSource from, final DragPayload dragged) {
		Widget made = from.makeGhost();
		if (made == null) {
			final Box box = chip();
			final Label label = (Label) box.getContent();
			label.setText(ETranslate.get(from.labelFor(dragged)));
			made = box;
		}
		WidgetInternals.measure(made);
		this.ghostSize = made.getMeasuredMinSize();
		WidgetInternals.setSize(made, this.ghostSize);
		this.ghost = made;
	}

	private Box chip() {
		if (this.chip == null) {
			final Box box = new QuietBox();
			box.setStyleName(STYLE);
			final Label label = new QuietLabel();
			label.setStyleName(TEXT_STYLE);
			box.setContent(label);
			this.chip = box;
		}
		return this.chip;
	}

	private Style style() {
		return chip().getStyle();
	}

	/** The ghost's origin for a pointer: below and right of it, as a cursor carries a thing. */
	private Vector2f ghostOriginAt(final Vector2f pos) {
		final float gap = scaled(style().number("ghost-gap", StyleState.NORMAL, 12.0f));
		return new Vector2f(pos.x() + gap, pos.y() - gap - this.ghostSize.y());
	}

	private void placeGhost(final Vector2f pos) {
		if (this.ghost == null) {
			return;
		}
		moveGhost(ghostOriginAt(pos));
	}

	private void moveGhost(final Vector2f origin) {
		this.ghostOrigin = origin;
		WidgetInternals.setOrigin(this.ghost, origin);
		WidgetInternals.setSize(this.ghost, this.ghostSize);
		WidgetInternals.onLayout(this.ghost);
	}

	// ========================================================================
	// The frames: the ghost going back, the auto-scroll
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
		try {
			if (this.returning) {
				stepReturn();
			}
			if (this.dragging) {
				autoScroll(event.getTimeDeltaCallSecond());
			}
		} catch (final Throwable error) {
			LOGGER.error("The frame of a drag and drop failed", error);
		}
	}

	private void stepReturn() {
		final float duration = style().number("return-time", StyleState.NORMAL, 0.2f);
		final float elapsed = (ThemeManager.animationTime() - this.returnStart) / 1.0e9f;
		final float t = duration <= 0.0f ? 1.0f : Math.min(1.0f, elapsed / duration);
		if (t >= 1.0f) {
			finishReturn();
			return;
		}
		final float eased = 1.0f - (1.0f - t) * (1.0f - t);
		final Vector2f to = ghostOriginAt(this.returnTo);
		moveGhost(new Vector2f(this.returnFrom.x() + (to.x() - this.returnFrom.x()) * eased,
				this.returnFrom.y() + (to.y() - this.returnFrom.y()) * eased));
		markGlobalRedraw();
	}

	/**
	 * Scroll the view under the pointer when the drag is held near its top or bottom edge.
	 * @param seconds the time since the last frame
	 * @return true when a view scrolled
	 */
	boolean autoScroll(final float seconds) {
		final float zone = scaled(style().number("scroll-zone", StyleState.NORMAL, 24.0f));
		final float speed = scaled(style().number("scroll-speed", StyleState.NORMAL, 600.0f));
		final Vector2f pos = this.pointer;
		for (Widget it = WidgetInternals.getWidgetAtPos(this.window, pos); it != null; it = WidgetInternals.parentOf(it)) {
			if (!(it instanceof ScrollView) && !(it instanceof ScrollableWidget)) {
				continue;
			}
			final float bottom = it.getOrigin().y();
			final float top = bottom + it.getSize().y();
			float dy = 0.0f;
			if (pos.y() > top - zone) {
				dy = -speed * seconds * Math.min(1.0f, (pos.y() - (top - zone)) / zone);
			} else if (pos.y() < bottom + zone) {
				dy = speed * seconds * Math.min(1.0f, (bottom + zone - pos.y()) / zone);
			}
			if (dy == 0.0f) {
				continue;
			}
			boolean moved;
			if (it instanceof final ScrollView view) {
				final Vector2f before = view.getScrollOffset();
				view.setScrollOffset(before.add(0.0f, dy));
				moved = !view.getScrollOffset().equals(before);
			} else {
				moved = ((ScrollableWidget) it).autoScroll(dy);
			}
			if (moved) {
				moveTo(pos);
				return true;
			}
		}
		return false;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	/** Called by the window when it regenerates its display. */
	void onRegenerateDisplay() {
		if (this.markShown) {
			WidgetInternals.systemRegenerateDisplay(this.mark);
		}
		if (this.ghost != null) {
			WidgetInternals.systemRegenerateDisplay(this.ghost);
		}
	}

	/** Called by the window over everything but the inspector. */
	void onDraw(final DrawProperty displayProp) {
		final Widget clip = this.markClip;
		if (this.markShown && clip != null) {
			WidgetInternals.systemDraw(this.mark, displayProp.withLimit(clip.getOrigin(), clip.getSize()));
		}
		final Widget shown = this.ghost;
		if (shown != null) {
			final float alpha = style().number("opacity", StyleState.NORMAL, 0.75f);
			OverlayMotion.drawFaded(alpha,
					() -> WidgetInternals.systemDraw(shown, displayProp.withLimit(shown.getOrigin(), shown.getSize())));
		}
	}

	private static float scaled(final float logical) {
		return logical * Ewol.getUiScale();
	}

	private static void setCursor(final Cursor cursor) {
		if (Ewol.getContext() != null && Ewol.getContext().getCursor() != cursor) {
			Ewol.getContext().setCursor(cursor);
		}
	}

	private static void markGlobalRedraw() {
		final WidgetManager manager = Ewol.getContext() == null ? null : Ewol.getContext().getWidgetManager();
		if (manager != null) {
			manager.markDrawingIsNeeded();
		}
	}
}
