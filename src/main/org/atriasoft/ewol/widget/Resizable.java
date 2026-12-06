/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A container of one widget that the user resizes by dragging its edge or its corner: the size it keeps is the fixed
 * width and height of the widget ({@link #getWidth()}, {@link #getHeight()}), which a drag writes.
 * <pre>{@code
 * Resizable.of(editor).edges(Resizable.Edge.RIGHT, Resizable.Edge.BOTTOM)   // the grip is the bottom right corner
 *         .minSize(160, 100).maxSize(640, 480)                               // the drag stays within
 *         .onResize(size -> settings.setEditorSize(size.width(), size.height()));  // the user dragged
 * }</pre>
 *
 * <p><b>Edges and corners.</b> {@link #edges(Edge...)} says which edges the user can drag (the right and the bottom
 * by default). A corner is active when both of its edges are: dragging it resizes both ways, and the pointer shows the
 * diagonal arrow; an edge alone shows the column or the row arrow. The band that takes the pointer lies inside the
 * widget along each active edge ({@code grip-size} of the theme, 8 logical pixels; twice that at a corner), over the
 * content: the content does not get the pointer there.</p>
 *
 * <p><b>Size.</b> The drag keeps the size within the least and the largest the widget is given ({@link #minSize}
 * and {@link #maxSize}, the content's least size too), and writes it as the fixed size of the widget. The size of
 * the code ({@code width(...)}, {@code height(...)}, which win over the least and the largest sizes, as for any
 * widget) emits nothing: {@link #RESIZE} is the user's, as the {@code CHANGE} of the other widgets. Put it where its
 * parent does not stretch it ({@code grow()} and {@code stretch()} would give it the room anyway).</p>
 *
 * <p><b>Grip.</b> Visible ({@link #gripVisible(boolean)}, the default): a bar on each active edge and three dots in
 * each active corner, in the {@code grip} color of the theme, {@code grip-hover} under the pointer or with the focus,
 * {@code grip-drag} while dragged. Invisible: nothing is drawn, the cursor alone says where to drag (the focus still
 * shows).</p>
 *
 * <p><b>Keyboard.</b> It takes the focus with Tab or a click on an edge: Right and Left grow and shrink the width, Down
 * and Up the height, by {@value #KEY_STEP} logical pixels (ten times that with Page Down and Page Up for the height);
 * Home goes to the least size, End to the largest. It does not read a key meant for its content: only its own focus
 * does.</p>
 *
 * <p>A widget that moves when its left or top edge is dragged (a floating panel) reads {@link Resize#edges()}: the
 * size is the one of the drag, the widget around it places its origin.</p>
 */
public final class Resizable extends SingleContainer {
	/** What an arrow key resizes by, in logical pixels. */
	static final int KEY_STEP = 16;

	/** An edge of the widget, as the user sees it (the top is at the top of the window). */
	public enum Edge {
		LEFT,
		RIGHT,
		TOP,
		BOTTOM
	}

	/**
	 * The size after a step of the user.
	 * @param width the width, in logical pixels
	 * @param height the height, in logical pixels
	 * @param edges the edges the user drags (two for a corner, a copy)
	 */
	public record Resize(float width, float height, Set<Edge> edges) {}

	/** The user dragged an edge or a corner, or used the keys (never a setter): the new size. */
	public static final WidgetEvent<Resize> RESIZE = WidgetEvent.of(Resizable.class, "RESIZE");

	private final EnumSet<Edge> propertyEdges = EnumSet.of(Edge.RIGHT, Edge.BOTTOM);
	private boolean propertyGripVisible = true;

	private final CompositingDrawing drawing = new CompositingGC();
	/** The edges under the pointer (nothing while a drag goes on). */
	private final EnumSet<Edge> hovered = EnumSet.noneOf(Edge.class);
	/** The edges being dragged, empty when no drag goes on. */
	private final EnumSet<Edge> dragged = EnumSet.noneOf(Edge.class);
	private Vector2f dragStartPointer = Vector2f.ZERO;
	private float dragStartWidth = 0.0f;
	private float dragStartHeight = 0.0f;

	/** A resizable container without content yet. */
	public Resizable() {
		setMaxClickCount(1);
		// the keys resize it (Tab reaches it, a click on an edge too)
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setKeyboardRepeat(true);
	}

	/**
	 * A resizable container around a widget: the right and the bottom edges are active.
	 * @param content the content (not null)
	 * @throws IllegalArgumentException when the content is null
	 */
	public Resizable(final Widget content) {
		super(content);
		setMaxClickCount(1);
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setKeyboardRepeat(true);
	}

	/**
	 * A resizable container without content yet ({@code content(widget)} gives it).
	 * @return the container
	 */
	public static Resizable create() {
		return new Resizable();
	}

	/**
	 * A resizable container around a widget.
	 * @param content the content (not null)
	 * @return the container
	 */
	public static Resizable of(final Widget content) {
		return new Resizable(content);
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/**
	 * The edges the user can drag.
	 * @return a copy of the active edges (the right and the bottom by default)
	 */
	public Set<Edge> getEdges() {
		return Collections.unmodifiableSet(EnumSet.copyOf(this.propertyEdges));
	}

	/**
	 * Say which edges the user can drag, from the code (nothing is emitted); a drag in progress is cancelled. A corner is
	 * active when both of its edges are.
	 * @param edges the edges (none: the user cannot resize it)
	 */
	public void setEdges(final Collection<Edge> edges) {
		final EnumSet<Edge> next = EnumSet.noneOf(Edge.class);
		next.addAll(edges);
		if (next.equals(this.propertyEdges)) {
			return;
		}
		this.propertyEdges.clear();
		this.propertyEdges.addAll(next);
		cancelDrag();
		this.hovered.clear();
		requestRedraw();
	}

	/**
	 * Fluent method to say which edges the user can drag.
	 * @param edges the edges (none: the user cannot resize it)
	 * @return this widget for chaining
	 */
	public Resizable edges(final Edge... edges) {
		final EnumSet<Edge> next = EnumSet.noneOf(Edge.class);
		Collections.addAll(next, edges);
		setEdges(next);
		return this;
	}

	/**
	 * Whether the grip is drawn.
	 * @return true when a bar shows each active edge (the default), false for the invisible band
	 */
	public boolean isGripVisible() {
		return this.propertyGripVisible;
	}

	/**
	 * Show or hide the grip (the band that takes the pointer is there either way).
	 * @param visible true to draw it
	 */
	public void setGripVisible(final boolean visible) {
		if (this.propertyGripVisible == visible) {
			return;
		}
		this.propertyGripVisible = visible;
		requestRedraw();
	}

	/**
	 * Fluent method to show or hide the grip.
	 * @param visible true to draw it (the default), false for the invisible band
	 * @return this widget for chaining
	 */
	public Resizable gripVisible(final boolean visible) {
		setGripVisible(visible);
		return this;
	}

	/**
	 * Whether the user is dragging an edge now.
	 * @return true during a drag
	 */
	public boolean isResizing() {
		return !this.dragged.isEmpty();
	}

	/**
	 * Add a listener of {@link #RESIZE}, called for each step of the user (a drag or a key), with the new size. It lives
	 * as long as the widget; {@code subscribe(RESIZE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Resizable onResize(final Consumer<Resize> listener) {
		subscribe(RESIZE, listener);
		return this;
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	/** The thickness of the band along an edge, in pixels of the screen. */
	private float bandPx() {
		return px(getStyle().number("grip-size", getStyleState(), 8.0f));
	}

	/**
	 * The active edges whose band holds a position.
	 * @param local the position in the coordinates of the widget (the origin at the bottom left)
	 * @return the edges, none outside the widget or the bands; two in a corner whose two edges are active
	 */
	private EnumSet<Edge> edgesAt(final Vector2f local) {
		final EnumSet<Edge> out = EnumSet.noneOf(Edge.class);
		if (this.propertyEdges.isEmpty() || local.x() < 0.0f || local.y() < 0.0f || local.x() > this.size.x()
				|| local.y() > this.size.y()) {
			return out;
		}
		final float band = bandPx();
		final float corner = band * 2.0f;
		final boolean nearLeft = local.x() <= corner;
		final boolean nearRight = local.x() >= this.size.x() - corner;
		final boolean nearBottom = local.y() <= corner;
		final boolean nearTop = local.y() >= this.size.y() - corner;
		// a corner is a square of twice the band, where both of its edges are active
		if (nearLeft && nearBottom && has(Edge.LEFT, Edge.BOTTOM)) {
			return EnumSet.of(Edge.LEFT, Edge.BOTTOM);
		}
		if (nearRight && nearBottom && has(Edge.RIGHT, Edge.BOTTOM)) {
			return EnumSet.of(Edge.RIGHT, Edge.BOTTOM);
		}
		if (nearLeft && nearTop && has(Edge.LEFT, Edge.TOP)) {
			return EnumSet.of(Edge.LEFT, Edge.TOP);
		}
		if (nearRight && nearTop && has(Edge.RIGHT, Edge.TOP)) {
			return EnumSet.of(Edge.RIGHT, Edge.TOP);
		}
		if (this.propertyEdges.contains(Edge.LEFT) && local.x() <= band) {
			out.add(Edge.LEFT);
		} else if (this.propertyEdges.contains(Edge.RIGHT) && local.x() >= this.size.x() - band) {
			out.add(Edge.RIGHT);
		}
		if (this.propertyEdges.contains(Edge.BOTTOM) && local.y() <= band) {
			out.add(Edge.BOTTOM);
		} else if (this.propertyEdges.contains(Edge.TOP) && local.y() >= this.size.y() - band) {
			out.add(Edge.TOP);
		}
		return out;
	}

	private boolean has(final Edge first, final Edge second) {
		return this.propertyEdges.contains(first) && this.propertyEdges.contains(second);
	}

	/** The arrow of a set of edges: a column or a row for one edge, a diagonal for a corner. */
	private static Cursor cursorOf(final Set<Edge> edges) {
		final boolean horizontal = edges.contains(Edge.LEFT) || edges.contains(Edge.RIGHT);
		final boolean vertical = edges.contains(Edge.TOP) || edges.contains(Edge.BOTTOM);
		if (horizontal && vertical) {
			// the top left and the bottom right corners are on the same diagonal
			return edges.contains(Edge.LEFT) == edges.contains(Edge.TOP) ? Cursor.resizeNwSe : Cursor.resizeNeSw;
		}
		return horizontal ? Cursor.resizeColumn : Cursor.resizeRow;
	}

	// ========================================================================
	// Input
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (!isDisabled() && !edgesAt(relativePosition(pos)).isEmpty()) {
			return this;
		}
		return super.getWidgetAtPos(pos);
	}

	/** The arrow of the edge under the pointer, and the one of the edge dragged wherever the pointer goes. */
	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (!isDisabled()) {
			final Set<Edge> over = isResizing() ? this.dragged : edgesAt(relativePosition(pos));
			if (!over.isEmpty()) {
				return cursorOf(over);
			}
		}
		return super.getCursorAt(pos);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f pos = event.pos();
		final KeyStatus status = event.status();
		if (isResizing()) {
			if (event.inputId() == 1 && status == KeyStatus.move) {
				dragTo(pos);
				return true;
			}
			if (event.inputId() == 1 && (status == KeyStatus.up || status == KeyStatus.upAfter)) {
				cancelDrag();
				return true;
			}
			if (status == KeyStatus.abort) {
				cancelDrag();
			}
			return false;
		}
		if (event.inputId() == 1 && status == KeyStatus.down) {
			final EnumSet<Edge> hit = edgesAt(relativePosition(pos));
			if (!hit.isEmpty()) {
				requestFocus(FocusCause.POINTER);
				this.dragged.addAll(hit);
				this.dragStartPointer = pos;
				this.dragStartWidth = currentWidth();
				this.dragStartHeight = currentHeight();
				grabEvents();
				requestRedraw();
				return true;
			}
		}
		if (status == KeyStatus.move || status == KeyStatus.enter || status == KeyStatus.leave) {
			final EnumSet<Edge> over = status == KeyStatus.leave ? EnumSet.noneOf(Edge.class)
					: edgesAt(relativePosition(pos));
			if (!over.equals(this.hovered)) {
				this.hovered.clear();
				this.hovered.addAll(over);
				requestRedraw();
			}
		}
		return false;
	}

	private void cancelDrag() {
		if (this.dragged.isEmpty()) {
			return;
		}
		this.dragged.clear();
		unGrabEvents();
		requestRedraw();
	}

	private void dragTo(final Vector2f pos) {
		final float scale = px(1.0f);
		float width = this.dragStartWidth;
		float height = this.dragStartHeight;
		final float dx = (pos.x() - this.dragStartPointer.x()) / scale;
		// the y axis of the window goes up: the top edge follows the pointer upward, the bottom one downward
		final float dy = (pos.y() - this.dragStartPointer.y()) / scale;
		if (this.dragged.contains(Edge.RIGHT)) {
			width += dx;
		} else if (this.dragged.contains(Edge.LEFT)) {
			width -= dx;
		}
		if (this.dragged.contains(Edge.TOP)) {
			height += dy;
		} else if (this.dragged.contains(Edge.BOTTOM)) {
			height -= dy;
		}
		resizeByUser(width, height);
	}

	// ========================================================================
	// Size
	// ========================================================================

	/** The width now, in logical pixels: the one kept, else the one the layout gave. */
	private float currentWidth() {
		return getWidth() > 0.0f ? getWidth() : this.size.x() / px(1.0f);
	}

	private float currentHeight() {
		return getHeight() > 0.0f ? getHeight() : this.size.y() / px(1.0f);
	}

	/** The least width a user can give, in logical pixels: the one asked for, and the content's. */
	private float leastWidth() {
		final Widget content = getContent();
		final float contentLeast = content == null ? 0.0f : content.getMeasuredMinSize().x() / px(1.0f);
		return Math.max(1.0f, Math.max(getMinWidth(), contentLeast));
	}

	private float leastHeight() {
		final Widget content = getContent();
		final float contentLeast = content == null ? 0.0f : content.getMeasuredMinSize().y() / px(1.0f);
		return Math.max(1.0f, Math.max(getMinHeight(), contentLeast));
	}

	/**
	 * The user asks for a size (the pointer or a key): it is kept within the least and the largest, written as the
	 * fixed size of the widget, and {@link #RESIZE} is emitted when it changed. Only an axis that has an active edge
	 * changes.
	 * @param wantedWidth the width wanted, in logical pixels
	 * @param wantedHeight the height wanted, in logical pixels
	 */
	private void resizeByUser(final float wantedWidth, final float wantedHeight) {
		final boolean horizontal = this.propertyEdges.contains(Edge.LEFT) || this.propertyEdges.contains(Edge.RIGHT);
		final boolean vertical = this.propertyEdges.contains(Edge.TOP) || this.propertyEdges.contains(Edge.BOTTOM);
		final float before = currentWidth();
		final float beforeHeight = currentHeight();
		final float width = horizontal ? Math.max(leastWidth(), Math.min(getMaxWidth(), wantedWidth)) : before;
		final float height = vertical ? Math.max(leastHeight(), Math.min(getMaxHeight(), wantedHeight)) : beforeHeight;
		final boolean widthChanged = horizontal && Math.abs(width - before) >= 0.01f;
		final boolean heightChanged = vertical && Math.abs(height - beforeHeight) >= 0.01f;
		if (!widthChanged && !heightChanged) {
			return;
		}
		if (widthChanged) {
			setWidth(width);
		}
		if (heightChanged) {
			setHeight(height);
		}
		final Set<Edge> edges = this.dragged.isEmpty() ? EnumSet.copyOf(this.propertyEdges) : EnumSet.copyOf(this.dragged);
		emit(RESIZE, new Resize(currentWidth(), currentHeight(), Collections.unmodifiableSet(edges)));
	}

	// ========================================================================
	// Keyboard
	// ========================================================================

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		requestRedraw();
	}

	private boolean resizeByKey(final float wantedWidth, final float wantedHeight) {
		resizeByUser(wantedWidth, wantedHeight);
		return true;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		// the keys of a widget in the content pass through here first: only the focus of the container resizes it
		if (event.status() != KeyStatus.down || isDisabled() || !isFocused() || this.propertyEdges.isEmpty()) {
			return false;
		}
		final float width = currentWidth();
		final float height = currentHeight();
		// a key of an axis without an active edge is not taken: it goes on to a scroll view around the box
		final boolean horizontal = this.propertyEdges.contains(Edge.LEFT) || this.propertyEdges.contains(Edge.RIGHT);
		final boolean vertical = this.propertyEdges.contains(Edge.TOP) || this.propertyEdges.contains(Edge.BOTTOM);
		switch (event.type()) {
			case RIGHT:
				return horizontal && resizeByKey(width + KEY_STEP, height);
			case LEFT:
				return horizontal && resizeByKey(width - KEY_STEP, height);
			case DOWN:
				return vertical && resizeByKey(width, height + KEY_STEP);
			case UP:
				return vertical && resizeByKey(width, height - KEY_STEP);
			case PAGE_DOWN:
				return vertical && resizeByKey(width, height + KEY_STEP * 10.0f);
			case PAGE_UP:
				return vertical && resizeByKey(width, height - KEY_STEP * 10.0f);
			case START:
				return resizeByKey(0.0f, 0.0f);
			case END:
				return resizeByKey(getMaxWidth() == Float.MAX_VALUE ? width : getMaxWidth(),
						getMaxHeight() == Float.MAX_VALUE ? height : getMaxHeight());
			default:
				return false;
		}
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			return;
		}
		// the grip lies over the content, as the scrollbars of a scroll view
		final Widget content = getContent();
		if (content != null) {
			content.systemDraw(clipOf(displayProp));
		}
		systemDrawWidget(displayProp);
	}

	@Override
	protected void onDraw() {
		this.drawing.draw();
	}

	@Override
	protected void onLayout() {
		// the content always fills the box: the size of the box is what the user drags
		if (this.propertyHide || this.subWidget == null) {
			return;
		}
		placeChildInSlot(this.subWidget, this.origin.add(this.offset), this.size, true, true, getChildAlign());
	}

	@Override
	protected void onRegenerateDisplay() {
		regenerateDisplay();
		if (!consumeRedraw()) {
			return;
		}
		this.drawing.clear();
		final boolean focus = isFocusRingShown();
		if (!this.propertyEdges.isEmpty() && (this.propertyGripVisible || focus || isResizing())) {
			drawGrip(focus);
		}
		this.drawing.flush();
	}

	private void drawGrip(final boolean focus) {
		final Style style = getStyle();
		final int state = getStyleState();
		final float band = bandPx();
		final float thick = Math.max(1.0f, px(style.number("grip-thickness", state, 3.0f)));
		final float inset = Math.max(0.0f, (band - thick) * 0.5f);
		final float length = Math.min(px(style.number("grip-length", state, 28.0f)),
				Math.min(this.size.x(), this.size.y()) - 4.0f * band);
		final boolean visible = this.propertyGripVisible;
		for (final Edge edge : this.propertyEdges) {
			final Color color = colorOf(style, state, this.dragged.contains(edge), this.hovered.contains(edge) || focus);
			if (!visible && !focus && !this.dragged.contains(edge)) {
				continue;
			}
			this.drawing.setColor(color);
			if (length > 0.0f) {
				drawBar(edge, thick, inset, length);
			}
		}
		// the corners: three dots along the diagonal
		for (final Edge horizontal : new Edge[] { Edge.LEFT, Edge.RIGHT }) {
			for (final Edge vertical : new Edge[] { Edge.TOP, Edge.BOTTOM }) {
				if (!has(horizontal, vertical)) {
					continue;
				}
				final boolean active = this.dragged.contains(horizontal) && this.dragged.contains(vertical);
				final boolean over = (this.hovered.contains(horizontal) && this.hovered.contains(vertical)) || focus;
				if (!visible && !focus && !active) {
					continue;
				}
				this.drawing.setColor(colorOf(style, state, active, over));
				drawDots(horizontal, vertical, thick, inset);
			}
		}
	}

	private static Color colorOf(final Style style, final int state, final boolean dragging, final boolean over) {
		final Color rest = style.color("grip", state, Color.GRAY);
		if (dragging) {
			return style.color("grip-drag", state, rest);
		}
		return over ? style.color("grip-hover", state, rest) : rest;
	}

	/** A bar along an edge, centered on it, inside the widget. */
	private void drawBar(final Edge edge, final float thick, final float inset, final float length) {
		final float radius = thick * 0.5f;
		final float w = this.size.x();
		final float h = this.size.y();
		final float x0;
		final float y0;
		final float x1;
		final float y1;
		switch (edge) {
			case LEFT:
				x0 = inset;
				x1 = inset + thick;
				y0 = (h - length) * 0.5f;
				y1 = y0 + length;
				break;
			case RIGHT:
				x1 = w - inset;
				x0 = x1 - thick;
				y0 = (h - length) * 0.5f;
				y1 = y0 + length;
				break;
			case BOTTOM:
				y0 = inset;
				y1 = inset + thick;
				x0 = (w - length) * 0.5f;
				x1 = x0 + length;
				break;
			default:
				y1 = h - inset;
				y0 = y1 - thick;
				x0 = (w - length) * 0.5f;
				x1 = x0 + length;
				break;
		}
		this.drawing.setPos(new Vector2f(x0, y0));
		this.drawing.rectangleRadius(new Vector2f(x1, y1), radius);
	}

	/** Three dots along the diagonal of a corner, the nearest at the grip's inset. */
	private void drawDots(final Edge horizontal, final Edge vertical, final float thick, final float inset) {
		for (int dot = 0; dot < 3; dot++) {
			final float shift = inset + thick * 0.5f + dot * thick * 2.0f;
			final float cx = horizontal == Edge.LEFT ? shift : this.size.x() - shift;
			final float cy = vertical == Edge.BOTTOM ? shift : this.size.y() - shift;
			this.drawing.setPos(new Vector2f(cx - thick * 0.5f, cy - thick * 0.5f));
			this.drawing.rectangleRadius(new Vector2f(cx + thick * 0.5f, cy + thick * 0.5f), thick * 0.5f);
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from SingleContainer
	@Override
	public Resizable content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from Widget
	@Override
	public Resizable onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Resizable onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Resizable id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Resizable tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Resizable tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Resizable shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Resizable visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Resizable grow() {
		super.grow();
		return this;
	}

	@Override
	public Resizable grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Resizable stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Resizable stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Resizable align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Resizable minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Resizable minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Resizable minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Resizable maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Resizable maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Resizable maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Resizable width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Resizable height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Resizable widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Resizable heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Resizable clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Resizable clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Resizable focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Resizable tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Resizable style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Resizable disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Resizable cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
