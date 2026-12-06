package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;

/**
 * A field with parts attached to it: a text before or after ({@code "https://"}, {@code "€"}), an {@link Icon}, a
 * {@link Button}. The parts share their borders and their corners (only the outer ones are round), and the focus ring
 * goes around the whole group.
 * <pre>{@code
 * InputGroup.of(TextField.create()).prefix("https://").suffix(".org");
 * InputGroup.of(NumberField.create()).suffix("€");
 * InputGroup.of(Icon.create("search"), TextField.create(), Button.create("Go"));
 * }</pre>
 *
 * <p>Any widget can be a part. A {@link TextField}, a {@link NumberField} and the other boxes ({@link Button},
 * {@link Select}) are joined as they are; a {@link Label}, an {@link Icon} or another widget is put on a quiet
 * <i>addon</i> (the {@code InputGroup.addon} style). The fields take the room that is left. The group owns the
 * corners, the margin and the focus ring of its parts: what the application set on them is replaced.</p>
 *
 * <p>The group has no event and no value: the parts keep theirs ({@code field.onChange(...)}). It is not a tab stop
 * itself: Tab goes from one part to the next, as it does outside a group. Theme ({@code InputGroup} style): the
 * {@code focused} state gives the ring ({@code outline-color}, {@code outline-width}, {@code outline-offset}), the
 * {@code invalid} state the ring of a group with an invalid field (danger color), and
 * {@code border-radius} the corners of the ring; {@code InputGroup.addon} is the style of an addon.</p>
 */
public final class InputGroup extends CompoundWidget {
	private static final String ADDON_STYLE = "InputGroup.addon";

	private final LinearLayout row = new LinearLayout(DisplayMode.HORIZONTAL);
	/** The parts, in order: what the application gave, or the addon around it. */
	private final List<Widget> parts = new ArrayList<>();
	private final CompositingGC ring = new CompositingGC();
	private int drawnState = 0;

	/** An empty group. */
	public InputGroup() {
		this.row.setAlign(Alignment.CENTER);
		setPart(this.row);
		setFocusable(false);
		setTabStop(false);
		this.propertyStretch = false;
	}

	/**
	 * A group of parts, in order.
	 * @param parts the widgets: a field, a text, an icon, a button
	 * @return a new InputGroup
	 */
	public static InputGroup of(final Widget... parts) {
		final InputGroup group = new InputGroup();
		for (final Widget part : parts) {
			group.add(part);
		}
		return group;
	}

	/**
	 * Add a part at the end.
	 * @param part a field, a text, an icon, a button...
	 * @return this group
	 * @throws IllegalArgumentException for a null part
	 */
	public InputGroup add(final Widget part) {
		if (part == null) {
			throw new IllegalArgumentException("InputGroup.add(null): give the widget to attach");
		}
		final Widget placed = isJoinable(part) ? part : addon(part);
		this.parts.add(placed);
		placed.setStretch(true);
		if (part instanceof TextField || part instanceof NumberField) {
			placed.setGrow(1.0f);
		}
		this.row.add(placed);
		requestLayout();
		return this;
	}

	/**
	 * Add a text before the first part.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this group
	 */
	public InputGroup prefix(final String text) {
		final Widget placed = addon(Label.create(text));
		this.parts.add(0, placed);
		placed.setStretch(true);
		this.row.insert(0, placed);
		requestLayout();
		return this;
	}

	/**
	 * Add a text after the last part.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this group
	 */
	public InputGroup suffix(final String text) {
		return add(Label.create(text));
	}

	/** @return the parts, in order: a text or an icon appears as its addon box */
	public List<Widget> getParts() {
		return List.copyOf(this.parts);
	}

	private static boolean isJoinable(final Widget part) {
		return part instanceof AbstractBox || part instanceof NumberField;
	}

	private static boolean isField(final Widget part) {
		return part instanceof TextField || part instanceof NumberField || part instanceof Select;
	}

	private static Widget addon(final Widget content) {
		final Box box = new Box(content);
		box.setStyleName(ADDON_STYLE);
		return box;
	}

	// ========================================================================
	// The join: corners, margins and borders
	// ========================================================================

	/**
	 * Take the corners and the margin of a box away on the sides it is joined on (the room of the ring is only
	 * needed outside the group), from the base values of its style.
	 * @param box the box
	 * @param left true when a part lies on its left
	 * @param right true when a part lies on its right
	 */
	static void join(final AbstractBox box, final boolean left, final boolean right) {
		final Style style = box.getStyle();
		final Insets margin = style.insets("margin", StyleState.NORMAL, Insets.ZERO);
		final BorderRadius radius = style.radius("border-radius", StyleState.NORMAL, BorderRadius.ZERO);
		box.setMargin(new Insets(margin.top(), right ? 0.0f : margin.right(), margin.bottom(), left ? 0.0f : margin.left()));
		box.setCornerRadius(new BorderRadius(left ? 0.0f : radius.topLeft(), right ? 0.0f : radius.topRight(),
				right ? 0.0f : radius.bottomRight(), left ? 0.0f : radius.bottomLeft()));
	}

	private void joinParts() {
		final List<Widget> shown = new ArrayList<>();
		for (final Widget part : this.parts) {
			if (part.isVisible()) {
				shown.add(part);
			}
		}
		for (int iii = 0; iii < shown.size(); iii++) {
			final Widget part = shown.get(iii);
			final boolean left = iii > 0;
			final boolean right = iii < shown.size() - 1;
			if (part instanceof final NumberField number) {
				number.setRingByGroup(true);
				number.joinInGroup(left, right);
			} else if (part instanceof final AbstractBox box) {
				box.setRingByGroup(true);
				join(box, left, right);
				// a divider between two parts is drawn once, by one of them (dividerOwner)
				final boolean noLeft = left && dividerOwner(shown, iii - 1) == iii - 1;
				final boolean noRight = right && dividerOwner(shown, iii) == iii + 1;
				final Insets base = box.getStyle().insets("border-width", StyleState.NORMAL, Insets.ZERO);
				box.setBorderWidth(new Insets(base.top(), noRight ? 0.0f : base.right(), base.bottom(), noLeft ? 0.0f : base.left()));
			}
		}
	}

	/**
	 * @param shown the parts shown
	 * @param index the index of the part before the divider
	 * @return the index of the part that draws the divider between this one and the next: a field rather than another
	 *         part, a number field (which joins itself) rather than a text field, else the first
	 */
	private static int dividerOwner(final List<Widget> shown, final int index) {
		final Widget before = shown.get(index);
		final Widget after = shown.get(index + 1);
		if (after instanceof NumberField && !(before instanceof NumberField)) {
			return index + 1;
		}
		return !isField(before) && isField(after) ? index + 1 : index;
	}

	@Override
	protected void measure() {
		joinParts();
		super.measure();
	}

	// ========================================================================
	// The ring of the focus
	// ========================================================================

	/** @return whether a part of the group, or a widget inside one, has the focus */
	public boolean isFocusInside() {
		for (Widget widget = getWidgetManager().focusGet(); widget != null; widget = widget.getParentWidget()) {
			if (widget == this) {
				return true;
			}
		}
		return false;
	}

	/** The frame of the whole group, in the group: from its first part to its last (their margins left out). */
	private Vector2f[] getFrameBounds() {
		Vector2f start = null;
		Vector2f stop = null;
		for (final Widget part : this.parts) {
			if (!part.isVisible()) {
				continue;
			}
			final Vector2f partStart;
			final Vector2f partStop;
			if (part instanceof final NumberField number) {
				final Vector2f[] frame = number.getFrameBounds();
				if (frame == null) {
					continue;
				}
				final Vector2f shift = number.getOrigin().less(this.origin);
				partStart = frame[0].add(shift);
				partStop = frame[1].add(shift);
			} else if (part instanceof final AbstractBox box) {
				final Insets margin = box.getMarginPx();
				partStart = box.getOrigin().less(this.origin).add(margin.left(), margin.bottom());
				partStop = box.getOrigin().less(this.origin).add(box.getSize()).less(margin.right(), margin.top());
			} else {
				continue;
			}
			start = start == null ? partStart : Vector2f.min(start, partStart);
			stop = stop == null ? partStop : Vector2f.max(stop, partStop);
		}
		return start == null ? null : new Vector2f[] { start, stop };
	}

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final int state = ringState();
		if (!consumeRedraw() && state == this.drawnState) {
			return;
		}
		this.drawnState = state;
		this.ring.clear();
		if (state != 0) {
			drawRing(state);
		}
		this.ring.flush();
	}

	/**
	 * @return the state the ring is drawn in: focused when a part has the focus, invalid when a field of the group is
	 *         (the field draws no ring of its own in a group: the group's one shows it), 0 for no ring
	 */
	private int ringState() {
		int state = isFocusInside() ? StyleState.FOCUSED : 0;
		for (final Widget part : this.parts) {
			if (part.isVisible() && (part instanceof final TextField field && field.isInvalid()
					|| part instanceof final NumberField number && number.isInvalid())) {
				state |= StyleState.INVALID;
				break;
			}
		}
		return state;
	}

	private void drawRing(final int state) {
		final Style style = getStyle();
		final float width = px(style.number("outline-width", state, 0.0f));
		final Color color = style.color("outline-color", state);
		final Vector2f[] bounds = getFrameBounds();
		if (width <= 0.0f || color == null || color.a() <= 0.0f || bounds == null) {
			return;
		}
		final float offset = px(style.number("outline-offset", state, 0.0f));
		final BorderRadius radius = style.radius("border-radius", state, null);
		final BorderRadius frameRadius = radius == null ? new BorderRadius(0.0f) : px(radius);
		this.ring.setPaintFillColor(Color.NONE);
		this.ring.setPaintStrokeColor(color);
		final Vector2f ringStart = bounds[0].less(offset, offset);
		this.ring.addRectangle(ringStart, bounds[1].add(offset, offset).less(ringStart), new Insets(width),
				AbstractBox.ringRadius(frameRadius, offset));
	}

	@Override
	protected void onDraw() {
		this.ring.draw(true);
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public InputGroup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public InputGroup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public InputGroup id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public InputGroup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public InputGroup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public InputGroup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public InputGroup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public InputGroup grow() {
		super.grow();
		return this;
	}

	@Override
	public InputGroup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public InputGroup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public InputGroup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public InputGroup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public InputGroup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public InputGroup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public InputGroup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public InputGroup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public InputGroup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public InputGroup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public InputGroup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public InputGroup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public InputGroup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public InputGroup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public InputGroup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public InputGroup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public InputGroup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public InputGroup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public InputGroup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public InputGroup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public InputGroup cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
