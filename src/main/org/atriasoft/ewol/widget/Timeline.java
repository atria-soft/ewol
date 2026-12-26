package org.atriasoft.ewol.widget;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A timeline: events one after the other on a line, a dot each, with a title, as wanted a label (a date, an hour), a
 * description or a widget, an icon and a tone.
 * <pre>{@code
 * Timeline.create()
 *         .item("10:42", "Deployed", "Version 2.4 is live")
 *         .item(TimelineItem.create("Build failed").label("10:30").tone(TimelineTone.DANGER).icon("close"))
 *         .contentSide(TimelineSide.ALTERNATE)
 *         .pending("Review");                    // one more item to come, a hollow dot on a dashed line
 * Timeline.create().horizontal(true).item("2024", "Founded").item("2026", "Open");
 * Timeline.create().item("Step").onActivate(index -> open(index));   // the items can be clicked
 * }</pre>
 *
 * <p>The dots sit on one line that joins their centres (it stops at the first and the last dot). The dot is centred
 * on the first line of the title; an item with an icon has a bigger dot that holds it. The texts are on one side of
 * the line ({@link #setContentSide(TimelineSide)}: {@link TimelineSide#AFTER}, right of a vertical line and under a
 * horizontal one, by default), the labels on the other, in a column as wide as the widest label; without any label the
 * line hugs its side. {@link TimelineSide#ALTERNATE} puts the texts of one item on a side and those of the next on
 * the other, starting with AFTER, each label facing its own texts. A horizontal timeline puts its items in columns of
 * {@code item-width} where the texts wrap: a long one goes in a {@link ScrollView}. {@link #setReverse(boolean)
 * reverse(true)} shows the last item added first; an index is always the order of adding.</p>
 *
 * <p>{@link #pending(String)} adds one more item after the last, a hollow dot with a dashed line to it; the dot pulses
 * (it stays still when the animations are off, {@link ThemeManager#setAnimations(boolean)}). A reversed timeline shows
 * it first, as it is the next event.</p>
 *
 * <p>The items are read-only unless the timeline is {@link #setActivatable(boolean) activatable} (or has an
 * {@link #onActivate(IntConsumer)} listener): then the item under the pointer takes the hover look, a click activates
 * it ({@link #ACTIVATE}, with its index), and the timeline is one tab stop with a cursor on an item (the focus ring):
 * Up and Down (Left and Right when horizontal) move it, Home and End go to the first and last item shown, Enter and
 * Space activate. A timeline that is not activatable takes no focus, no hover, nothing to click.</p>
 *
 * <p>Theme: the {@code Timeline} style (metrics {@code dot-size}, {@code icon-dot-size}, {@code line-width},
 * {@code gap}, {@code item-gap}, {@code item-width}, {@code dash}), {@code Timeline.dot} with {@code .primary},
 * {@code .success}, {@code .warning}, {@code .danger} and {@code .pending}, {@code Timeline.line} ({@code .pending}),
 * {@code Timeline.label}, {@code Timeline.title}, {@code Timeline.description} and {@code Timeline.item} (the hover
 * look and the focus ring of an activatable item).</p>
 */
public final class Timeline extends MultiContainer {
	/** The user activated an item (a click, Enter or Space; never a setter): its index, in the order of adding. */
	public static final WidgetEvent<Integer> ACTIVATE = WidgetEvent.of(Timeline.class, "ACTIVATE");

	/** The style of the dot of the pending item. */
	public static final String PENDING_DOT_STYLE = "Timeline.dot.pending";
	/** The style of the line between two items. */
	public static final String LINE_STYLE = "Timeline.line";
	/** The style of the line that leads to the pending item. */
	public static final String PENDING_LINE_STYLE = "Timeline.line.pending";
	/** The style of the label (the date) of an item. */
	public static final String LABEL_STYLE = "Timeline.label";
	/** The style of the title of an item. */
	public static final String TITLE_STYLE = "Timeline.title";
	/** The style of the description of an item. */
	public static final String DESCRIPTION_STYLE = "Timeline.description";
	/** The style of an activatable item (the hover look, the focus ring). */
	public static final String ITEM_STYLE = "Timeline.item";

	private static final float DEFAULT_DOT_SIZE = 12.0f;
	private static final float DEFAULT_ICON_DOT_SIZE = 24.0f;
	private static final float DEFAULT_LINE_WIDTH = 2.0f;
	private static final float DEFAULT_GAP = 12.0f;
	private static final float DEFAULT_ITEM_GAP = 16.0f;
	private static final float DEFAULT_ITEM_WIDTH = 180.0f;
	private static final float DEFAULT_DASH = 4.0f;
	/** The icon takes this part of its dot. */
	private static final float ICON_RATIO = 0.6f;
	/** A pulse of the pending dot, in milliseconds. */
	private static final float PULSE_PERIOD = 1400.0f;

	/** One item as shown: its widgets and, after a layout, where they are (from the top left, y going down). */
	private static final class Entry {
		/** The item, null for the pending one. */
		final TimelineItem item;
		/** The index in the order of adding, -1 for the pending item. */
		int index;
		final Label label;
		final Label title;
		final Widget body;
		final boolean bodyIsText;
		final Icon icon;
		float iconApplied = -1.0f;
		float dotSize;
		float labelNatural;
		float titleNatural;
		float bodyNatural;
		float dotX;
		float dotY;
		float rowX;
		float rowY;
		float rowW;
		float rowH;
		float labelX;
		float labelY;
		float titleX;
		float titleY;
		float bodyX;
		float bodyY;
		float bodyW;
		boolean after;

		Entry(final TimelineItem item, final int index, final String pendingText) {
			this.item = item;
			this.index = index;
			if (item == null) {
				this.label = null;
				this.title = Label.create(pendingText).style(DESCRIPTION_STYLE);
				this.body = null;
				this.bodyIsText = false;
				this.icon = null;
				return;
			}
			this.label = item.getLabel() == null ? null : Label.create(item.getLabel()).style(LABEL_STYLE);
			this.title = Label.create(item.getTitle()).style(TITLE_STYLE);
			if (item.getContent() != null) {
				this.body = item.getContent();
				this.bodyIsText = false;
			} else if (item.getDescription() != null) {
				this.body = Label.create(item.getDescription()).style(DESCRIPTION_STYLE);
				this.bodyIsText = true;
			} else {
				this.body = null;
				this.bodyIsText = false;
			}
			this.icon = item.getIcon() == null ? null : Icon.create(item.getIcon()).secondaryTint(Color.NONE);
		}

		boolean isPending() {
			return this.item == null;
		}

		float textHeight() {
			float height = this.title.getMeasuredMinSize().y();
			if (this.body != null) {
				height += this.body.getMeasuredMinSize().y();
			}
			return height;
		}

		float textWidth() {
			float width = this.title.getMeasuredMinSize().x();
			if (this.body != null) {
				width = Math.max(width, this.body.getMeasuredMinSize().x());
			}
			return width;
		}
	}

	private final List<Entry> entries = new ArrayList<>();
	private Entry pendingEntry = null;
	private String pendingText = null;
	/** One line of each style a title can have: the dot is centred on the first line of the text it belongs to. */
	private final Label probe = Label.create("Ag").style(TITLE_STYLE);
	private final Label pendingProbe = Label.create("Ag").style(DESCRIPTION_STYLE);
	private float titleLine = 0.0f;
	private float pendingLine = 0.0f;
	private final CompositingGC shapes = new CompositingGC();
	/** The pieces of the line as the last drawing made them. */
	private final List<LineSegment> drawnSegments = new ArrayList<>();
	private boolean horizontal = false;
	private TimelineSide side = TimelineSide.AFTER;
	private boolean reverse = false;
	private boolean activatable = false;
	/** The item the pointer is over, in the order of adding, -1 for none. */
	private int hover = -1;
	/** The item of the cursor (the focus ring), in the order of adding, -1 until it is used. */
	private int cursor = -1;
	private float lastWidth = 0.0f;
	private float planHeight = 0.0f;
	private float planMinWidth = 0.0f;
	private float pulse = -1.0f;
	private Subscription timer = null;

	/** A timeline with no item, vertical, the texts after the line. */
	public Timeline() {
		super();
		setMaxClickCount(1);
		applyActivatable();
		ThemeManager.onAnimationsChange(this, (timeline, on) -> timeline.requestLayout());
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	/** An activatable timeline is a tab stop; one that is not takes no focus. */
	private void applyActivatable() {
		setFocusable(this.activatable);
		setTabStop(this.activatable);
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the number of items (the pending one is not counted) */
	public int getItemCount() {
		return this.entries.size();
	}

	/**
	 * @param index the index, in the order of adding
	 * @return the item
	 * @throws IndexOutOfBoundsException for an index out of the items
	 */
	public TimelineItem getItem(final int index) {
		checkIndex(index);
		return this.entries.get(index).item;
	}

	private void checkIndex(final int index) {
		if (index < 0 || index >= this.entries.size()) {
			throw new IndexOutOfBoundsException("Timeline item " + index + ": the timeline has " + this.entries.size() + " items");
		}
	}

	/**
	 * Add an item at the end (in the order of time: a reversed timeline shows it first).
	 * @param item the item (not null)
	 */
	public void addItem(final TimelineItem item) {
		if (item == null) {
			throw new IllegalArgumentException("Timeline.addItem(null): give an item (TimelineItem.create(title))");
		}
		final Entry entry = new Entry(item, this.entries.size(), null);
		this.entries.add(entry);
		applyTone(entry);
		refresh();
	}

	/**
	 * Take an item out; the indexes after it go down by one.
	 * @param index the index, in the order of adding
	 * @throws IndexOutOfBoundsException for an index out of the items
	 */
	public void removeItem(final int index) {
		checkIndex(index);
		this.entries.remove(index);
		renumber();
		this.hover = -1;
		if (this.cursor > index) {
			// the item of the cursor is the same one, one place down
			this.cursor--;
		} else if (this.cursor >= this.entries.size()) {
			this.cursor = this.entries.isEmpty() ? -1 : this.entries.size() - 1;
		}
		refresh();
	}

	/** Take every item out (the pending one stays). */
	public void clearItems() {
		this.entries.clear();
		this.hover = -1;
		this.cursor = -1;
		refresh();
	}

	private void renumber() {
		// the widgets of an item are the ones it had, only its number changes
		for (int position = 0; position < this.entries.size(); position++) {
			this.entries.get(position).index = position;
		}
	}

	/**
	 * Change the tone of the dot of an item.
	 * @param index the index, in the order of adding
	 * @param tone the tone (null: {@link TimelineTone#PRIMARY})
	 * @throws IndexOutOfBoundsException for an index out of the items
	 */
	public void setItemTone(final int index, final TimelineTone tone) {
		checkIndex(index);
		final Entry entry = this.entries.get(index);
		entry.item.tone(tone);
		applyTone(entry);
		requestRedraw();
	}

	/** The icon takes the color the tone gives to its dot. */
	private void applyTone(final Entry entry) {
		if (entry.icon != null) {
			final Color color = ThemeManager.style(entry.item.getTone().styleName()).color("text-color", StyleState.NORMAL, Color.NONE);
			entry.icon.tint(color);
		}
	}

	/** @return whether the timeline is horizontal (vertical by default) */
	public boolean isHorizontal() {
		return this.horizontal;
	}

	/**
	 * Set the direction of the line.
	 * @param horizontal true for a horizontal line, the items in columns of {@code item-width}
	 */
	public void setHorizontal(final boolean horizontal) {
		if (this.horizontal != horizontal) {
			this.horizontal = horizontal;
			this.lastWidth = 0.0f;
			requestLayout();
			requestRedraw();
		}
	}

	/** @return the side of the line where the texts go */
	public TimelineSide getContentSide() {
		return this.side;
	}

	/**
	 * Set the side of the line where the texts go, the labels go to the other one.
	 * @param side the side (null: {@link TimelineSide#AFTER})
	 */
	public void setContentSide(final TimelineSide side) {
		final TimelineSide next = side == null ? TimelineSide.AFTER : side;
		if (this.side != next) {
			this.side = next;
			requestLayout();
			requestRedraw();
		}
	}

	/** @return whether the last item added is shown first */
	public boolean isReverse() {
		return this.reverse;
	}

	/**
	 * Show the last item added first (an index stays the order of adding).
	 * @param reverse true to reverse the order shown
	 */
	public void setReverse(final boolean reverse) {
		if (this.reverse != reverse) {
			this.reverse = reverse;
			refresh();
		}
	}

	/** @return the text of the pending item, null for none */
	public String getPending() {
		return this.pendingText;
	}

	/**
	 * Add one more item at the end, a hollow dot that pulses with a dashed line to it; it has no index and is never
	 * activated.
	 * @param text the text of the pending item; null removes it
	 */
	public void setPending(final String text) {
		if (text == null) {
			if (this.pendingEntry == null) {
				return;
			}
			this.pendingEntry = null;
			this.pendingText = null;
			stopTimer();
			refresh();
			return;
		}
		if (text.equals(this.pendingText)) {
			return;
		}
		this.pendingText = text;
		this.pendingEntry = new Entry(null, -1, text);
		refresh();
	}

	/** @return whether the items can be activated (a listener, or {@link #setActivatable(boolean)}) */
	public boolean isActivatable() {
		return this.activatable;
	}

	/**
	 * Make the items activatable: hover look, a click, a tab stop with a cursor and the keys. {@link #onActivate}
	 * turns it on.
	 * @param activatable true for items the user can activate
	 */
	public void setActivatable(final boolean activatable) {
		if (this.activatable != activatable) {
			this.activatable = activatable;
			this.hover = -1;
			applyActivatable();
			requestRedraw();
		}
	}

	/** @return the item of the cursor, in the order of adding (the first shown until the user moves it), -1 for no item */
	public int getActiveItem() {
		final Entry entry = cursorEntry();
		return entry == null ? -1 : entry.index;
	}

	/** @return the item the pointer is over (an activatable timeline), in the order of adding, -1 for none */
	public int getHoverIndex() {
		return this.hover;
	}

	/**
	 * @return whether the pending dot pulses: it has a pending item, the animations are on and the timeline is in the
	 *         window that is displayed (a timer out of it waits, nothing moves)
	 */
	public boolean isPulsing() {
		return this.timer != null && isInDisplayedWindow();
	}

	/**
	 * @param index the index, in the order of adding, or {@link #getItemCount()} for the pending item
	 * @return the centre of the dot, in the coordinates of the window, as of the last layout
	 * @throws IndexOutOfBoundsException for an index out of the items
	 */
	public Vector2f getDotCenter(final int index) {
		final Entry entry = index == this.entries.size() && this.pendingEntry != null ? this.pendingEntry : null;
		if (entry == null) {
			checkIndex(index);
		}
		return dotCenter(entry != null ? entry : this.entries.get(index));
	}

	private Vector2f dotCenter(final Entry entry) {
		final Vector2f start = this.origin.add(this.offset);
		return new Vector2f(start.x() + entry.dotX, start.y() + this.size.y() - entry.dotY);
	}

	/**
	 * One stretch of the line between two dots, as the last drawing made it.
	 * @param from where it starts (the edge of a dot), in the coordinates of the window
	 * @param to where it ends (the edge of the next dot), in the coordinates of the window
	 * @param dashed whether it is the dashed stretch that leads to the pending item
	 * @param pieces the number of rectangles drawn (one for a solid stretch)
	 * @param color the colour it is drawn in
	 */
	public record LineSegment(Vector2f from, Vector2f to, boolean dashed, int pieces, Color color) {
	}

	/** @return the stretches of the line drawn by the last drawing, in the order shown (what is on screen, not what is planned) */
	public List<LineSegment> getLineSegments() {
		return List.copyOf(this.drawnSegments);
	}

	/** @return the centre of the first dot shown (where the line starts), in the coordinates of the window */
	public Vector2f getLineStart() {
		final List<Entry> order = shown();
		return order.isEmpty() ? this.origin.add(this.offset) : dotCenter(order.get(0));
	}

	/** @return the centre of the last dot shown (where the line ends), in the coordinates of the window */
	public Vector2f getLineEnd() {
		final List<Entry> order = shown();
		return order.isEmpty() ? this.origin.add(this.offset) : dotCenter(order.get(order.size() - 1));
	}

	// ========================================================================
	// Items shown
	// ========================================================================

	/** The items in the order they are shown, the pending one included. */
	private List<Entry> shown() {
		final List<Entry> order = new ArrayList<>(this.entries);
		if (this.pendingEntry != null) {
			order.add(this.pendingEntry);
		}
		if (this.reverse) {
			Collections.reverse(order);
		}
		return order;
	}

	/** The items the user can activate, in the order they are shown. */
	private List<Entry> shownItems() {
		final List<Entry> order = new ArrayList<>(this.entries);
		if (this.reverse) {
			Collections.reverse(order);
		}
		return order;
	}

	private Entry cursorEntry() {
		if (this.entries.isEmpty()) {
			return null;
		}
		if (this.cursor >= 0 && this.cursor < this.entries.size()) {
			return this.entries.get(this.cursor);
		}
		return shownItems().get(0);
	}

	/** Build the children again after a change of the items or of their order. */
	private void refresh() {
		final List<Widget> widgets = new ArrayList<>();
		for (final Entry entry : shown()) {
			if (entry.label != null) {
				widgets.add(entry.label);
			}
			widgets.add(entry.title);
			if (entry.body != null) {
				widgets.add(entry.body);
			}
			if (entry.icon != null) {
				widgets.add(entry.icon);
			}
		}
		setChildren(widgets);
		requestLayout();
		requestRedraw();
	}

	// ========================================================================
	// Layout
	// ========================================================================

	private float metric(final String key, final float fallback) {
		return px(getStyle().number(key, StyleState.NORMAL, fallback));
	}

	private boolean isAfter(final int position) {
		if (this.side == TimelineSide.ALTERNATE) {
			return position % 2 == 0;
		}
		return this.side == TimelineSide.AFTER;
	}

	private static void unwrap(final Widget widget) {
		if (widget instanceof final Label text) {
			text.setWrapWidth(0.0f);
		}
		LayoutPass.measure(widget);
	}

	private static void wrap(final Widget widget, final float natural, final float width) {
		if (widget instanceof final Label text && natural > width + 0.5f) {
			text.setWrapWidth(Math.max(1.0f, width));
			LayoutPass.measure(text);
		}
	}

	/** Measure the texts of an item without any wrap, and keep their widths. */
	private void measureNatural(final Entry entry) {
		if (entry.label != null) {
			unwrap(entry.label);
			entry.labelNatural = entry.label.getMeasuredMinSize().x();
		}
		unwrap(entry.title);
		entry.titleNatural = entry.title.getMeasuredMinSize().x();
		if (entry.body != null) {
			unwrap(entry.body);
			entry.bodyNatural = entry.body.getMeasuredMinSize().x();
		}
		if (entry.icon != null) {
			final float logical = getStyle().number("icon-dot-size", StyleState.NORMAL, DEFAULT_ICON_DOT_SIZE) * ICON_RATIO;
			if (entry.iconApplied != logical) {
				entry.iconApplied = logical;
				entry.icon.iconSize(logical);
			}
			LayoutPass.measure(entry.icon);
		}
	}

	/**
	 * Wrap the texts of an item: the title and the description at the width of the column of the texts, the label at the
	 * width of its own column (it is on the other side of the line).
	 */
	private static void wrapTexts(final Entry entry, final float width, final float labelWidth) {
		wrap(entry.title, entry.titleNatural, width);
		if (entry.bodyIsText) {
			wrap(entry.body, entry.bodyNatural, width);
		}
		if (entry.label != null) {
			wrap(entry.label, entry.labelNatural, labelWidth);
		}
	}

	/**
	 * Place the items (the texts are measured, the places kept in the items) for a width and compute the size the
	 * timeline asks for.
	 * @param width the width the timeline has, 0 when it is not known
	 */
	private void plan(final float width) {
		final List<Entry> order = shown();
		final float dot = metric("dot-size", DEFAULT_DOT_SIZE);
		final float iconDot = metric("icon-dot-size", DEFAULT_ICON_DOT_SIZE);
		this.probe.measure();
		this.pendingProbe.measure();
		this.titleLine = this.probe.getMeasuredMinSize().y();
		this.pendingLine = this.pendingProbe.getMeasuredMinSize().y();
		float dotColumn = 0.0f;
		for (final Entry entry : order) {
			entry.dotSize = entry.icon != null ? iconDot : dot;
			dotColumn = Math.max(dotColumn, entry.dotSize);
			measureNatural(entry);
		}
		if (this.horizontal) {
			planHorizontal(order, dotColumn);
		} else {
			planVertical(order, dotColumn, width);
		}
	}

	/** The height of the first line of the title of an item: the dot is centred on it (the pending text has its own style). */
	private float firstLine(final Entry entry) {
		return entry.isPending() ? this.pendingLine : this.titleLine;
	}

	private void planVertical(final List<Entry> order, final float dotColumn, final float width) {
		final float gap = metric("gap", DEFAULT_GAP);
		final float itemGap = metric("item-gap", DEFAULT_ITEM_GAP);
		final float cap = metric("item-width", DEFAULT_ITEM_WIDTH);
		float labelWidth = 0.0f;
		float contentNatural = 0.0f;
		// a content widget cannot wrap: its width is a floor of the column, the cap does not apply to it
		float widgetFloor = 0.0f;
		boolean hasLabels = false;
		for (final Entry entry : order) {
			if (entry.label != null) {
				hasLabels = true;
				labelWidth = Math.max(labelWidth, entry.labelNatural);
			}
			if (entry.body != null && !entry.bodyIsText) {
				widgetFloor = Math.max(widgetFloor, entry.body.getMeasuredMinSize().x());
			}
			contentNatural = Math.max(contentNatural, Math.max(entry.titleNatural, entry.bodyIsText ? entry.bodyNatural
					: entry.body != null ? entry.body.getMeasuredMinSize().x() : 0.0f));
		}
		final float least = Math.max(Math.min(contentNatural, cap), widgetFloor);
		final float labelColumn = hasLabels ? labelWidth : 0.0f;
		float leftWidth;
		float rightWidth;
		if (this.side == TimelineSide.AFTER) {
			leftWidth = labelColumn;
			rightWidth = least;
		} else if (this.side == TimelineSide.BEFORE) {
			rightWidth = labelColumn;
			leftWidth = least;
		} else {
			leftWidth = Math.max(least, labelColumn);
			rightWidth = leftWidth;
		}
		final float minTotal = columnsWidth(leftWidth, rightWidth, dotColumn, gap);
		if (width > minTotal) {
			final float extra = width - minTotal;
			if (this.side == TimelineSide.AFTER) {
				rightWidth += extra;
			} else if (this.side == TimelineSide.BEFORE) {
				leftWidth += extra;
			} else {
				leftWidth += extra / 2.0f;
				rightWidth += extra / 2.0f;
			}
		}
		final float total = columnsWidth(leftWidth, rightWidth, dotColumn, gap);
		final float lineX = leftWidth + (leftWidth > 0.0f ? gap : 0.0f) + dotColumn / 2.0f;
		final float rightStart = lineX + dotColumn / 2.0f + (rightWidth > 0.0f ? gap : 0.0f);
		float top = 0.0f;
		for (int position = 0; position < order.size(); position++) {
			final Entry entry = order.get(position);
			entry.after = isAfter(position);
			final float columnX = entry.after ? rightStart : 0.0f;
			final float columnWidth = entry.after ? rightWidth : leftWidth;
			// the label is in the column across the line: as wide as the widest label (AFTER, BEFORE), never narrower than its text
			wrapTexts(entry, columnWidth, entry.after ? leftWidth : rightWidth);
			final float blockWidth = entry.textWidth();
			final float blockX = entry.after ? columnX : columnX + columnWidth - blockWidth;
			final float firstLine = firstLine(entry);
			final float center = Math.max(firstLine / 2.0f, entry.dotSize / 2.0f);
			final float textTop = center - firstLine / 2.0f;
			// on the side before the line the texts hug the line: each one ends where the block ends
			entry.titleX = entry.after ? blockX : blockX + blockWidth - entry.title.getMeasuredMinSize().x();
			entry.titleY = top + textTop;
			entry.bodyY = entry.titleY + entry.title.getMeasuredMinSize().y();
			entry.bodyW = entry.body == null ? 0.0f : Math.min(entry.body.getMeasuredMinSize().x(), columnWidth);
			entry.bodyX = entry.after || !entry.bodyIsText ? blockX : blockX + blockWidth - entry.bodyW;
			float labelHeight = 0.0f;
			if (entry.label != null) {
				final float labelW = entry.label.getMeasuredMinSize().x();
				labelHeight = entry.label.getMeasuredMinSize().y();
				entry.labelX = entry.after ? leftWidth - labelW : rightStart;
				entry.labelY = top + Math.max(0.0f, center - labelHeight / 2.0f);
				labelHeight = entry.labelY - top + labelHeight;
			}
			final float rowHeight = Math.max(Math.max(textTop + entry.textHeight(), center + entry.dotSize / 2.0f), labelHeight);
			entry.dotX = lineX;
			entry.dotY = top + center;
			entry.rowX = 0.0f;
			entry.rowW = Math.max(total, width);
			entry.rowY = top - (position == 0 ? 0.0f : itemGap / 2.0f);
			entry.rowH = rowHeight + (position == 0 ? 0.0f : itemGap / 2.0f) + (position == order.size() - 1 ? 0.0f : itemGap / 2.0f);
			top += rowHeight + itemGap;
		}
		this.planHeight = order.isEmpty() ? 0.0f : top - itemGap;
		this.planMinWidth = minTotal;
	}

	private static float columnsWidth(final float left, final float right, final float dotColumn, final float gap) {
		return left + (left > 0.0f ? gap : 0.0f) + dotColumn + (right > 0.0f ? gap : 0.0f) + right;
	}

	private void planHorizontal(final List<Entry> order, final float dotColumn) {
		final float gap = metric("gap", DEFAULT_GAP);
		final float itemGap = metric("item-gap", DEFAULT_ITEM_GAP);
		final float column = metric("item-width", DEFAULT_ITEM_WIDTH);
		float topZone = 0.0f;
		float bottomZone = 0.0f;
		for (int position = 0; position < order.size(); position++) {
			final Entry entry = order.get(position);
			entry.after = isAfter(position);
			wrapTexts(entry, column, column);
			final float content = entry.textHeight();
			final float labelHeight = entry.label == null ? 0.0f : entry.label.getMeasuredMinSize().y();
			if (entry.after) {
				bottomZone = Math.max(bottomZone, content);
				topZone = Math.max(topZone, labelHeight);
			} else {
				topZone = Math.max(topZone, content);
				bottomZone = Math.max(bottomZone, labelHeight);
			}
		}
		final float lineY = topZone + (topZone > 0.0f ? gap : 0.0f) + dotColumn / 2.0f;
		final float bottomStart = lineY + dotColumn / 2.0f + (bottomZone > 0.0f ? gap : 0.0f);
		final float height = bottomStart + bottomZone;
		for (int position = 0; position < order.size(); position++) {
			final Entry entry = order.get(position);
			final float columnX = position * (column + itemGap);
			final float content = entry.textHeight();
			entry.dotX = columnX + entry.dotSize / 2.0f;
			entry.dotY = lineY;
			entry.titleX = columnX;
			entry.bodyX = columnX;
			entry.bodyW = entry.body == null ? 0.0f : Math.min(entry.body.getMeasuredMinSize().x(), column);
			final float titleY = entry.after ? bottomStart : topZone - content;
			entry.titleY = titleY;
			entry.bodyY = titleY + entry.title.getMeasuredMinSize().y();
			if (entry.label != null) {
				entry.labelX = columnX;
				entry.labelY = entry.after ? topZone - entry.label.getMeasuredMinSize().y() : bottomStart;
			}
			entry.rowX = columnX - (position == 0 ? 0.0f : itemGap / 2.0f);
			entry.rowW = column + (position == 0 ? 0.0f : itemGap / 2.0f) + (position == order.size() - 1 ? 0.0f : itemGap / 2.0f);
			entry.rowY = 0.0f;
			entry.rowH = height;
		}
		final float width = order.isEmpty() ? 0.0f : order.size() * column + (order.size() - 1) * itemGap;
		this.planHeight = order.isEmpty() ? 0.0f : height;
		this.planMinWidth = width;
	}

	@Override
	protected void onDispose() {
		stopTimer();
		super.onDispose();
	}

	@Override
	protected void removeParent() {
		// taken out of its parent, nothing shows it: the timer of a widget out of the window only waits, so drop it here
		// (added again, the layout it asks for starts a new one)
		stopTimer();
		super.removeParent();
	}

	@Override
	public void setVisible(final boolean visible) {
		super.setVisible(visible);
		if (!visible) {
			// shown again, the layout it asks for starts the timer
			stopTimer();
		}
	}

	@Override
	protected void measure() {
		syncTimer();
		plan(this.horizontal ? 0.0f : this.lastWidth);
		this.minSize = new Vector2f(this.planMinWidth, this.planHeight);
		this.maxSize = Vector2f.MAX_VALUE;
	}

	@Override
	protected void onLayout() {
		final float width = this.size.x();
		plan(this.horizontal ? 0.0f : width);
		final Vector2f start = this.origin.add(this.offset);
		final float top = start.y() + this.size.y();
		for (final Entry entry : shown()) {
			if (entry.label != null) {
				put(entry.label, start.x() + entry.labelX, top, entry.labelY, entry.label.getMeasuredMinSize().x());
			}
			put(entry.title, start.x() + entry.titleX, top, entry.titleY, entry.title.getMeasuredMinSize().x());
			if (entry.body != null) {
				put(entry.body, start.x() + entry.bodyX, top, entry.bodyY, entry.bodyW);
			}
			if (entry.icon != null) {
				final Vector2f iconSize = entry.icon.getMeasuredMinSize();
				placeChild(entry.icon, new Vector2f(start.x() + entry.dotX - iconSize.x() / 2.0f, top - entry.dotY - iconSize.y() / 2.0f),
						iconSize);
			}
		}
		if (!this.horizontal && Math.abs(width - this.lastWidth) > 0.5f) {
			this.lastWidth = width;
			if (Math.abs(this.planHeight - this.minSize.y()) > 0.5f) {
				// the texts wrap at this width: the height the parent knows is the one of the last width
				requestLayout();
			}
		}
		requestRedraw();
	}

	private void put(final Widget widget, final float x, final float top, final float yFromTop, final float width) {
		final Vector2f min = widget.getMeasuredMinSize();
		placeChild(widget, new Vector2f(x, top - yFromTop - min.y()), new Vector2f(width, min.y()));
	}

	// ========================================================================
	// The pulse of the pending dot
	// ========================================================================

	/** Start the timer when there is a pending item, the animations are on and the timeline is shown; stop it otherwise. */
	private void syncTimer() {
		final boolean wanted = this.pendingEntry != null && ThemeManager.isAnimations() && isShownInTree();
		if (wanted && this.timer == null) {
			this.timer = every(Duration.ZERO, this::tick);
		} else if (!wanted) {
			stopTimer();
		}
	}

	private void stopTimer() {
		final Subscription running = this.timer;
		this.timer = null;
		if (this.pulse >= 0.0f) {
			this.pulse = -1.0f;
			requestRedraw();
		}
		if (running != null) {
			running.unsubscribe();
		}
	}

	/** One frame: the dot is where the clock of the animations says it is; it asks for a drawing only, never a layout. */
	private void tick() {
		try {
			if (this.pendingEntry == null || !ThemeManager.isAnimations() || !isShownInTree()) {
				stopTimer();
				return;
			}
			final double elapsed = ThemeManager.animationTime() / 1_000_000.0;
			this.pulse = (float) ((elapsed % PULSE_PERIOD) / PULSE_PERIOD);
			requestRedraw();
		} catch (final Throwable ex) {
			// the loop stops the timer of an action that throws: forget it, the next layout starts a new one
			this.timer = null;
			requestLayout();
			throw ex;
		}
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onThemeChange() {
		super.onThemeChange();
		for (final Entry entry : this.entries) {
			applyTone(entry);
			entry.iconApplied = -1.0f;
		}
		requestLayout();
	}

	private float fy(final float fromTop) {
		return this.size.y() - fromTop;
	}

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		if (!consumeRedraw()) {
			return;
		}
		this.shapes.clear();
		this.shapes.setPaintStrokeWidth(0.0f);
		this.drawnSegments.clear();
		final List<Entry> order = shown();
		drawHover();
		drawLines(order);
		for (final Entry entry : order) {
			drawDot(entry);
		}
		this.shapes.flush();
	}

	private void drawHover() {
		if (!this.activatable || this.hover < 0 || this.hover >= this.entries.size()) {
			return;
		}
		final Style style = ThemeManager.style(ITEM_STYLE);
		final Color color = style.color("background", StyleState.HOVER, Color.NONE);
		if (color.a() <= 0.0f) {
			return;
		}
		final Entry entry = this.entries.get(this.hover);
		this.shapes.setPaintFillColor(color);
		this.shapes.setPaintStrokeColor(Color.NONE);
		this.shapes.addRectangle(new Vector2f(entry.rowX, fy(entry.rowY + entry.rowH)), new Vector2f(entry.rowW, entry.rowH), Insets.ZERO,
				style.radius("border-radius", StyleState.NORMAL, BorderRadius.ZERO));
	}

	private void drawLines(final List<Entry> order) {
		final float lineWidth = metric("line-width", DEFAULT_LINE_WIDTH);
		final float dash = metric("dash", DEFAULT_DASH);
		for (int iii = 0; iii + 1 < order.size(); iii++) {
			final Entry from = order.get(iii);
			final Entry to = order.get(iii + 1);
			final boolean pendingSegment = from.isPending() || to.isPending();
			final Color color = ThemeManager.style(pendingSegment ? PENDING_LINE_STYLE : LINE_STYLE).color("background", StyleState.NORMAL,
					Color.NONE);
			this.shapes.setPaintFillColor(color);
			this.shapes.setPaintStrokeColor(Color.NONE);
			final float begin;
			final float end;
			final float across;
			if (this.horizontal) {
				begin = from.dotX + from.dotSize / 2.0f;
				end = to.dotX - to.dotSize / 2.0f;
				across = from.dotY;
			} else {
				begin = from.dotY + from.dotSize / 2.0f;
				end = to.dotY - to.dotSize / 2.0f;
				across = from.dotX;
			}
			final int pieces = segment(begin, end, across, lineWidth, dash, pendingSegment, this.horizontal);
			if (pieces > 0) {
				final Vector2f start = this.origin.add(this.offset);
				final Vector2f first = this.horizontal ? new Vector2f(start.x() + begin, start.y() + this.size.y() - across)
						: new Vector2f(start.x() + across, start.y() + this.size.y() - begin);
				final Vector2f last = this.horizontal ? new Vector2f(start.x() + end, start.y() + this.size.y() - across)
						: new Vector2f(start.x() + across, start.y() + this.size.y() - end);
				this.drawnSegments.add(new LineSegment(first, last, pendingSegment, pieces, color));
			}
		}
	}

	/**
	 * A piece of the line, solid or dashed, from one distance to another along the line.
	 * @return the number of rectangles drawn (one for a solid piece)
	 */
	private int segment(final float begin, final float end, final float across, final float lineWidth, final float dash,
			final boolean dashed, final boolean alongX) {
		if (end - begin <= 0.0f) {
			return 0;
		}
		int pieces = 0;
		final float step = dashed ? Math.max(1.0f, dash) : end - begin;
		for (float at = begin; at < end; at += dashed ? step * 2.0f : step) {
			pieces++;
			final float length = Math.min(step, end - at);
			if (alongX) {
				this.shapes.addRectangle(new Vector2f(at, fy(across) - lineWidth / 2.0f), new Vector2f(length, lineWidth), Insets.ZERO,
						BorderRadius.ZERO);
			} else {
				this.shapes.addRectangle(new Vector2f(across - lineWidth / 2.0f, fy(at + length)), new Vector2f(lineWidth, length),
						Insets.ZERO, BorderRadius.ZERO);
			}
		}
		return pieces;
	}

	private void drawDot(final Entry entry) {
		final Style style = ThemeManager.style(entry.isPending() ? PENDING_DOT_STYLE : entry.item.getTone().styleName());
		final Color fill = style.color("background", StyleState.NORMAL, Color.NONE);
		final Color border = style.color("border-color", StyleState.NORMAL, Color.NONE);
		final float borderWidth = px(style.number("border-width", StyleState.NORMAL, 0.0f));
		final float radius = entry.dotSize / 2.0f;
		final Vector2f position = new Vector2f(entry.dotX - radius, fy(entry.dotY) - radius);
		this.shapes.setPaintFillColor(fill);
		this.shapes.setPaintStrokeColor(border);
		this.shapes.addRectangle(position, new Vector2f(entry.dotSize, entry.dotSize), new Insets(borderWidth), new BorderRadius(radius));
		if (entry.isPending() && this.pulse >= 0.0f) {
			// the dot breathes: a disc inside the ring, fading in and out
			final float wave = 0.5f - 0.5f * (float) Math.cos(2.0 * Math.PI * this.pulse);
			final float inset = borderWidth + (radius - borderWidth) * 0.4f;
			this.shapes.setPaintFillColor(new Color(border.r(), border.g(), border.b(), border.a() * (0.15f + 0.85f * wave)));
			this.shapes.setPaintStrokeColor(Color.NONE);
			this.shapes.addRectangle(position.add(inset, inset), new Vector2f(entry.dotSize - 2.0f * inset, entry.dotSize - 2.0f * inset),
					Insets.ZERO, new BorderRadius(radius - inset));
		}
	}

	@Override
	protected void onDraw() {
		this.shapes.draw(true);
	}

	/** The focus ring of the theme around the item of the cursor. */
	@Override
	protected void onRegenerateFocusRing(final CompositingGC target) {
		final Entry entry = cursorEntry();
		if (entry == null || !this.activatable) {
			return;
		}
		final Style style = ThemeManager.style(ITEM_STYLE);
		final float width = px(style.number("outline-width", StyleState.FOCUSED, 0.0f));
		final Color color = style.color("outline-color", StyleState.FOCUSED, Color.NONE);
		if (width <= 0.0f || color.a() <= 0.0f) {
			return;
		}
		final float offset = px(style.number("outline-offset", StyleState.FOCUSED, 0.0f));
		final Vector2f start = new Vector2f(entry.rowX - offset, fy(entry.rowY + entry.rowH) - offset);
		target.setPaintFillColor(Color.NONE);
		target.setPaintStrokeColor(color);
		target.addRectangle(start, new Vector2f(entry.rowW + 2.0f * offset, entry.rowH + 2.0f * offset), new Insets(width),
				AbstractBox.ringRadius(style.radius("border-radius", StyleState.NORMAL, BorderRadius.ZERO), offset));
	}

	@Override
	protected float focusRingOverflow() {
		if (!isFocusRingShown()) {
			return 0.0f;
		}
		return Math.max(0.0f, px(ThemeManager.style(ITEM_STYLE).number("outline-offset", StyleState.FOCUSED, 0.0f)));
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	private boolean isText(final Widget widget) {
		for (final Entry entry : shown()) {
			if (widget == entry.label || widget == entry.title || widget == entry.icon || entry.bodyIsText && widget == entry.body) {
				return true;
			}
		}
		return false;
	}

	/** The item under a position of the window, null for none (the pending item is not one). */
	private Entry entryAt(final Vector2f position) {
		final Vector2f relative = relativePosition(position);
		final float x = relative.x();
		final float y = this.size.y() - relative.y();
		for (final Entry entry : this.entries) {
			if (x >= entry.rowX && x <= entry.rowX + entry.rowW && y >= entry.rowY && y <= entry.rowY + entry.rowH) {
				return entry;
			}
		}
		return null;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		final Widget found = super.getWidgetAtPos(pos);
		if (!this.activatable || this.propertyHide) {
			return found;
		}
		if ((found == null || isText(found)) && entryAt(pos) != null) {
			return this;
		}
		return found;
	}

	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		if (!hovered) {
			setHover(-1);
		}
	}

	private void setHover(final int index) {
		if (this.hover != index) {
			this.hover = index;
			requestRedraw();
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (!this.activatable || isDisabled()) {
			return false;
		}
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			setHover(-1);
			return true;
		}
		final Entry over = entryAt(event.pos());
		if (event.inputId() == 0 || event.inputId() == 1 && KeyStatus.move == event.status()) {
			setHover(over == null ? -1 : over.index);
			return over != null;
		}
		if (event.inputId() != 1 || over == null) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status()) {
			requestFocus(FocusCause.POINTER);
			activate(over.index);
			return true;
		}
		return KeyStatus.down == event.status() || KeyStatus.up == event.status();
	}

	private void activate(final int index) {
		this.cursor = index;
		requestRedraw();
		emit(ACTIVATE, index);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (!this.activatable || isDisabled() || event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final List<Entry> items = shownItems();
		if (items.isEmpty()) {
			return false;
		}
		final KeyKeyboard type = event.type();
		if (type == KeyKeyboard.CHARACTER && event.getChar() != null && (event.getChar() == ' ' || event.isEnter())) {
			activate(cursorEntry().index);
			return true;
		}
		final KeyKeyboard previous = this.horizontal ? KeyKeyboard.LEFT : KeyKeyboard.UP;
		final KeyKeyboard next = this.horizontal ? KeyKeyboard.RIGHT : KeyKeyboard.DOWN;
		final int position = items.indexOf(cursorEntry());
		int target;
		if (type == previous) {
			target = Math.max(0, position - 1);
		} else if (type == next) {
			target = Math.min(items.size() - 1, position + 1);
		} else if (type == KeyKeyboard.START) {
			target = 0;
		} else if (type == KeyKeyboard.END) {
			target = items.size() - 1;
		} else {
			return false;
		}
		this.cursor = items.get(target).index;
		requestRedraw();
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

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a timeline with no item, vertical, the texts after the line.
	 * @return a new Timeline
	 */
	public static Timeline create() {
		return new Timeline();
	}

	/**
	 * Fluent {@link #addItem(TimelineItem)}.
	 * @param item the item
	 * @return this timeline
	 */
	public Timeline item(final TimelineItem item) {
		addItem(item);
		return this;
	}

	/**
	 * Add an item with a title.
	 * @param title the title
	 * @return this timeline
	 */
	public Timeline item(final String title) {
		addItem(TimelineItem.create(title));
		return this;
	}

	/**
	 * Add an item with a label and a title.
	 * @param label the label (a date, an hour)
	 * @param title the title
	 * @return this timeline
	 */
	public Timeline item(final String label, final String title) {
		addItem(TimelineItem.create(title).label(label));
		return this;
	}

	/**
	 * Add an item with a label, a title and a description.
	 * @param label the label (a date, an hour)
	 * @param title the title
	 * @param description the description
	 * @return this timeline
	 */
	public Timeline item(final String label, final String title, final String description) {
		addItem(TimelineItem.create(title).label(label).description(description));
		return this;
	}

	/**
	 * Fluent {@link #setHorizontal(boolean)}.
	 * @param horizontal true for a horizontal line
	 * @return this timeline
	 */
	public Timeline horizontal(final boolean horizontal) {
		setHorizontal(horizontal);
		return this;
	}

	/**
	 * Fluent {@link #setContentSide(TimelineSide)}.
	 * @param side the side of the texts
	 * @return this timeline
	 */
	public Timeline contentSide(final TimelineSide side) {
		setContentSide(side);
		return this;
	}

	/**
	 * Fluent {@link #setReverse(boolean)}.
	 * @param reverse true to show the last item first
	 * @return this timeline
	 */
	public Timeline reverse(final boolean reverse) {
		setReverse(reverse);
		return this;
	}

	/**
	 * Fluent {@link #setPending(String)}.
	 * @param text the text of the pending item; null removes it
	 * @return this timeline
	 */
	public Timeline pending(final String text) {
		setPending(text);
		return this;
	}

	/**
	 * Fluent {@link #setActivatable(boolean)}.
	 * @param activatable true for items the user can activate
	 * @return this timeline
	 */
	public Timeline activatable(final boolean activatable) {
		setActivatable(activatable);
		return this;
	}

	/**
	 * Add a listener of {@link #ACTIVATE}, called when the user activates an item, with its index in the order of
	 * adding; it makes the timeline activatable. A null listener removes the previous one (the timeline stays
	 * activatable until {@link #setActivatable(boolean)}).
	 * @param listener the listener
	 * @return this timeline
	 */
	public Timeline onActivate(final IntConsumer listener) {
		subscribe(ACTIVATE, listener == null ? null : (final Integer index) -> listener.accept(index));
		if (listener != null) {
			setActivatable(true);
		}
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from MultiContainer
	@Override
	public Timeline add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}

	@Override
	public Timeline insert(final int index, final Widget widget) {
		super.insert(index, widget);
		return this;
	}

	// from Widget
	@Override
	public Timeline onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Timeline onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Timeline id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Timeline tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Timeline tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Timeline shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Timeline visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Timeline grow() {
		super.grow();
		return this;
	}

	@Override
	public Timeline grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Timeline stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Timeline stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Timeline align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Timeline minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Timeline minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Timeline minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Timeline maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Timeline maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Timeline maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Timeline width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Timeline height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Timeline widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Timeline heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Timeline clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Timeline clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Timeline focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Timeline tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Timeline style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Timeline disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Timeline cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
