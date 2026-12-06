package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;

/**
 * Section widget, equivalent to HTML {@code <fieldset>} with optional icon and checkbox.
 *
 * <p>Extends {@link Box} to provide a visual frame (border, padding, background color)
 * around a group of widgets, with a legend header.</p>
 *
 * <p>Its look comes from the theme's {@code Section} style: a card with the title at its
 * top (the built-in themes), or, when the style sets {@code "legend": true}, a frame whose
 * top line passes through the vertical center of the title, with a gap where the title
 * sits, like a classic HTML fieldset. The style's {@code gap} is the room under the title,
 * and the title takes the label style {@code Section.title} (its font and color).</p>
 *
 * <p>Structure:</p>
 * <pre>
 * Section (extends AbstractBox — provides border, padding, background)
 *   └── mainSizer (LinearLayout VERTICAL)
 *         ├── headerSizer (LinearLayout HORIZONTAL)
 *         │     ├── [tick] (CheckMark, optional)
 *         │     ├── [icon] (Icon, optional)
 *         │     └── titleLabel (Label)
 *         └── contentSizer (LinearLayout VERTICAL)
 *               └── [user widgets added via add()]
 * </pre>
 *
 * <p>When a CheckMark is present and unchecked, the content is hidden.</p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * Section.create("Lighting")
 *     .icon("light")
 *     .checkable(true)
 *     .checked(false)
 *     .add(intensitySlider)
 *     .add(colorPicker);
 * }</pre>
 */
public final class Section extends AbstractBox {

	private static final float GAP_PADDING = 4.0f;
	/** The label style of the title. */
	public static final String TITLE_STYLE = "Section.title";

	// ========================================================================
	// Events
	// ========================================================================

	/** The user checked or unchecked the box of a checkable section (never a setter): the new state. */
	public static final WidgetEvent<Boolean> CHECKED_CHANGE = WidgetEvent.of(Section.class, "CHECKED_CHANGE");

	// ========================================================================
	// Internal widgets
	// ========================================================================

	private final Label titleLabel;
	private final LinearLayout headerSizer;
	private final LinearLayout contentSizer;
	private final LinearLayout mainSizer;
	private CheckMark tick;
	/** The state of the box, kept before {@link #checkable(boolean)} adds it (checked by default). */
	private boolean propertyChecked = true;
	private Icon icon;

	// ========================================================================
	// Callbacks
	// ========================================================================

	/** The user checked or unchecked the box. */
	private void onTickChangedByUser(final boolean value) {
		this.propertyChecked = value;
		this.contentSizer.setVisible(value);
		emit(CHECKED_CHANGE, value);
	}

	// ========================================================================
	// Constructor
	// ========================================================================

	public Section(final String title) {
		// The frame (border, radius, padding, margin) comes from the theme ("Section" style).

		// the title takes the width of the header (a click on it reaches the header)
		this.titleLabel = Label.create(title).grow().align(Alignment.LEFT);
		this.titleLabel.setStyleName(TITLE_STYLE);

		this.headerSizer = Row.create();
		this.headerSizer.add(this.titleLabel);

		// the content takes the height the section is given past its header
		this.contentSizer = Column.create().grow();

		this.mainSizer = Column.create();
		this.mainSizer.add(this.headerSizer);
		this.mainSizer.add(this.contentSizer);

		setPart(this.mainSizer);
		// a section stretches across its parent's axis, like a layout
		this.propertyStretch = true;
	}

	/**
	 * Whether the theme draws the title in the top line of the frame (the classic fieldset): the
	 * style's {@code legend} flag, true when the style does not say (a theme of its own).
	 * @return true for the legend look, false for a card with its title inside
	 */
	protected boolean isLegend() {
		return getStyle().bool("legend", StyleState.NORMAL, true);
	}

	@Override
	protected void measure() {
		// The room under the title comes from the theme (it may change with it)
		this.mainSizer.setGap(getStyle().number("gap", StyleState.NORMAL, 0.0f));
		super.measure();
	}

	// ========================================================================
	// Custom rendering: border with gap at header center
	// ========================================================================

	@Override
	protected void regenerateDisplay() {
		if (!isLegend()) {
			// A card: the frame of a Box, the title inside it
			super.regenerateDisplay();
			return;
		}
		// its transition and its sounds, as the frame of a Box follows them
		followState();
		// The legend frame is a rectangle: no contour left from a card look
		resetShape();
		// Recompute positions exactly as Box does
		final Insets localMargin = getMarginPx();
		Vector2f renderSize = this.size;
		this.overPositionStart = localMargin.getOrigin();
		renderSize = renderSize.less(localMargin.toVector2f());
		this.overPositionStart = this.overPositionStart.clipInteger();
		this.overPositionStop = this.overPositionStart.add(renderSize.clipInteger());
		final Insets offsetSubWidget = getBorderInsideAggregation();
		this.insidePositionStart = this.overPositionStart.add(offsetSubWidget.getOrigin());
		this.insidePositionStop = this.overPositionStop.less(offsetSubWidget.getEnd());

		this.vectorialDraw.clear();

		// Draw fill (if any)
		final Gradient fillGradient = getBackgroundGradient();
		if (getBackground().a() != 0 || fillGradient != null) {
			this.vectorialDraw.setPaintFillColor(getBackground());
			this.vectorialDraw.setPaintFillGradient(fillGradient);
			// Fill uses the shifted top Y (at header center)
			final float borderTopY = computeBorderTopY();
			final Vector2f fillStop = this.overPositionStop.withY(borderTopY);
			this.vectorialDraw.setPos(this.overPositionStart);
			this.vectorialDraw.rectangleRadius(fillStop, getBorderWidthPx(),
					getCornerRadiusPx());
		}

		// Draw border with gap at header
		final Insets thickness = getBorderWidthPx();
		if (!thickness.isZero()) {
			drawBorderWithGap(thickness);
		}

		this.vectorialDraw.flush();
	}

	/**
	 * Compute the Y coordinate for the top border line (vertical center of header).
	 * Returns a coordinate in local (drawing) space, relative to this widget's origin.
	 */
	private float computeBorderTopY() {
		final Vector2f headerOrigin = this.headerSizer.getOrigin().less(this.origin);
		final Vector2f headerSize = this.headerSizer.getSize();
		return headerOrigin.y() + headerSize.y() * 0.5f;
	}

	/**
	 * Draw the border with the top edge at the vertical center of the header, open where the header sits: from its
	 * box or icon to the end of the text of the title (the label grows to the whole width, its text does not).
	 */
	private void drawBorderWithGap(final Insets thickness) {
		final Vector2f headerOrigin = this.headerSizer.getOrigin().less(this.origin);
		final float titleX = this.titleLabel.getOrigin().x() - this.origin.x();
		final float titleWidth = Math.min(this.titleLabel.getSize().x(), this.titleLabel.getMeasuredMinSize().x());
		final float gapStartX = headerOrigin.x() - px(GAP_PADDING);
		final float gapEndX = titleX + titleWidth + px(GAP_PADDING);
		this.vectorialDraw.setPos(this.overPositionStart);
		this.vectorialDraw.setPaintStrokeColor(getBorderColor());
		this.vectorialDraw.setPaintStrokeGradient(getBorderGradient());
		this.vectorialDraw.rectangleBorderRadius(this.overPositionStop.withY(computeBorderTopY()), thickness,
				getCornerRadiusPx(), gapStartX, gapEndX);
	}

	// ========================================================================
	// Header management
	// ========================================================================

	private void rebuildHeader() {
		this.headerSizer.clear();
		if (this.tick != null) {
			this.headerSizer.add(this.tick);
		}
		if (this.icon != null) {
			this.headerSizer.add(this.icon);
		}
		this.headerSizer.add(this.titleLabel);
	}

	// ========================================================================
	// Public API
	// ========================================================================

	/**
	 * Set the title text.
	 * @param title the new title
	 */
	public void setTitle(final String title) {
		this.titleLabel.setText(title);
	}

	/**
	 * Get the title text.
	 * @return the current title
	 */
	public String getTitle() {
		return this.titleLabel.getText();
	}

	/**
	 * Check or uncheck the box of the section, from the code ({@link #CHECKED_CHANGE} is not emitted): unchecked, the
	 * content of a checkable section is hidden. The state is kept when the section is not checkable yet, and given to
	 * the box {@link #checkable(boolean)} adds: {@code checked(false).checkable(true)} and
	 * {@code checkable(true).checked(false)} give the same section.
	 * @param checked true to check the box
	 */
	public void setChecked(final boolean checked) {
		this.propertyChecked = checked;
		if (this.tick != null) {
			this.tick.setChecked(checked);
		}
		updateContentVisibility();
	}

	/**
	 * @return the state of the box (true by default; the state set when the section is not checkable)
	 */
	public boolean isChecked() {
		return this.propertyChecked;
	}

	/**
	 * @return whether the section has a box in its header
	 */
	public boolean isCheckable() {
		return this.tick != null;
	}

	/** The content shows unless the section is checkable and unchecked. */
	private void updateContentVisibility() {
		this.contentSizer.setVisible(this.tick == null || this.propertyChecked);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new Section with the given title.
	 * @param title the legend text
	 * @return a new Section
	 */
	public static Section create(final String title) {
		return new Section(title);
	}

	/**
	 * Fluent method to set an icon in the header.
	 * @param iconName the icon name (resolved from THEME)
	 * @return this Section for chaining
	 */
	public Section icon(final String iconName) {
		if (this.icon != null) {
			return this;
		}
		this.icon = Icon.create(iconName).align(Alignment.CENTER);
		rebuildHeader();
		return this;
	}

	/**
	 * Fluent method to add a box (CheckMark) to the header, or take it away. Checked, the content is visible;
	 * unchecked, it is hidden. The box takes the state set by {@link #setChecked(boolean)} (checked by default).
	 * @param checkable true to add a box, false to take it away (the content shows again)
	 * @return this Section for chaining
	 */
	public Section checkable(final boolean checkable) {
		if (checkable == (this.tick != null)) {
			return this;
		}
		if (checkable) {
			this.tick = CheckMark.create().checked(this.propertyChecked);
			this.tick.setAlign(Alignment.CENTER);
			this.tick.onChange(this::onTickChangedByUser);
		} else {
			this.tick = null;
		}
		rebuildHeader();
		updateContentVisibility();
		return this;
	}

	/**
	 * Fluent method to check or uncheck the box, from the code (see {@link #setChecked(boolean)}): before or after
	 * {@link #checkable(boolean)}.
	 * @param checked true for checked (content visible), false for unchecked (content hidden)
	 * @return this Section for chaining
	 */
	public Section checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	/**
	 * Fluent method to set the title.
	 * @param title the legend text
	 * @return this Section for chaining
	 */
	public Section title(final String title) {
		setTitle(title);
		return this;
	}

	/**
	 * Add widgets at the end of the body, in a column. A widget is in one place: one that has a parent leaves it.
	 * @param widgets the widgets (none null: IllegalArgumentException, checked before the first is added)
	 * @return this Section for chaining
	 */
	public Section add(final Widget... widgets) {
		if (widgets == null) {
			throw new IllegalArgumentException("Section.add(null): the body takes widgets, not null");
		}
		for (int iii = 0; iii < widgets.length; iii++) {
			if (widgets[iii] == null) {
				throw new IllegalArgumentException("Section.add(...): the widget at " + iii + " is null, the body takes widgets (nothing was added)");
			}
		}
		this.contentSizer.add(widgets);
		return this;
	}

	/**
	 * Add a listener of {@link #CHECKED_CHANGE}, called for each change the user makes to the box, with the new state.
	 * It lives as long as the widget, with nothing to keep; {@code subscribe(CHECKED_CHANGE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Section onCheckedChange(final Consumer<Boolean> listener) {
		subscribe(CHECKED_CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Section borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Section borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Section background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Section transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Section border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Section cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Section padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Section padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Section padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Section margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Section margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Section margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Section onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Section onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Section id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Section tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Section tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Section shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Section visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Section grow() {
		super.grow();
		return this;
	}

	@Override
	public Section grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Section stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Section stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Section align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Section minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Section minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Section minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Section maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Section maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Section maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Section width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Section height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Section widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Section heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Section clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Section clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Section focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Section tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Section style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Section disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Section cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
