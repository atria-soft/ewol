package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A tag: a short text on a pill, with an optional close cross, that can be a toggle. A filter of a list, a person
 * invited, a keyword of a document.
 * <pre>{@code
 * Chip.create("Spring").removable(true).onRemove(() -> tags.remove("Spring"));
 * Chip.create("Free").selectable(true).onChange(on -> filter.setFree(on));
 * }</pre>
 *
 * <p><b>The chip does not remove itself</b>: the cross, Delete and Backspace emit {@link #REMOVE}
 * ({@link #onRemove}), and the application takes the chip out of its container. A chip that is neither
 * {@link #setSelectable(boolean) selectable} nor {@link #setRemovable(boolean) removable} is a plain label on a pill
 * (no tab stop, no focus).</p>
 *
 * <p>The keyboard: a tab stop when it is selectable or removable. Space or Enter toggles a selectable chip; Delete or
 * Backspace removes a removable one. The mouse: a click on the chip (its text or its padding) toggles a selectable
 * chip; a click on the cross removes. The cross has a tooltip, the translated {@code ewol.chip.remove}.</p>
 *
 * <p>Events: {@link #CHANGE} ({@link #onChange}), when the user toggles a selectable chip, with the new state, and
 * {@link #REMOVE} ({@link #onRemove}); the setters ({@link #setChecked(boolean)}...) never emit. Theme: the
 * {@code Chip} style (a box; the {@code checked} state is the selected chip, {@code hover}, {@code focused},
 * {@code disabled}), {@code gap} between the text and the cross, {@code close-size}, and the {@code Chip.close} style
 * of the cross (its {@code text-color}). There is no group nor flow layout: put chips in a {@link Row}.</p>
 */
public final class Chip extends AbstractBox {
	/** The user toggled a selectable chip (never a setter): the new state. */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(Chip.class, "CHANGE");
	/** The user asked to remove the chip (the cross, Delete, Backspace): the application takes it away. */
	public static final WidgetEvent<Void> REMOVE = WidgetEvent.of(Chip.class, "REMOVE");

	private static final String CLOSE_STYLE = "Chip.close";
	private static final String LEAD_STYLE = "Chip.icon";
	private static final float DEFAULT_GAP = 4.0f;
	private static final float DEFAULT_CLOSE_SIZE = 14.0f;
	private static final char DELETE = 0x7F;
	private static final char BACKSPACE = 0x08;

	private final LinearLayout layout;
	private final Label label;
	private final Icon cross;
	private final Icon lead;
	private boolean selectable = false;
	private boolean removable = false;
	private boolean checked = false;
	private float closeSize = -1.0f;
	/** The tooltip the chip put itself (the whole text of a cut chip), null when it put none or the application took over. */
	private String cutTooltip = null;

	/** An empty chip. */
	public Chip() {
		this("");
	}

	/**
	 * A chip with its text.
	 * @param text a plain text or a {@code _T{key}}
	 */
	public Chip(final String text) {
		this.layout = new LinearLayout(DisplayMode.HORIZONTAL);
		this.layout.setAlign(Alignment.CENTER);
		setPart(this.layout);

		this.lead = Icon.create("close").secondaryTint(Color.NONE);
		this.lead.setStyleName(LEAD_STYLE);
		this.lead.setAlign(Alignment.CENTER);
		this.lead.setVisible(false);
		this.layout.add(this.lead);

		this.label = new Label(text == null ? "" : text);
		this.label.setAlign(Alignment.CENTER);
		this.label.setGrow(1.0f);
		this.layout.add(this.label);

		this.cross = Icon.create("close").secondaryTint(Color.NONE);
		this.cross.setStyleName(CLOSE_STYLE);
		this.cross.setAlign(Alignment.CENTER);
		this.cross.setVisible(false);
		this.cross.setTooltip("_T{ewol.chip.remove}");
		this.layout.add(this.cross);

		setMaxClickCount(1);
		applyMetrics();
		updateFocus();
	}

	/** The gap and the size of the cross: metrics of the theme, read again after a theme switch. */
	private void applyMetrics() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
		final float size = getStyle().number("close-size", StyleState.NORMAL, DEFAULT_CLOSE_SIZE);
		if (size != this.closeSize) {
			this.closeSize = size;
			this.cross.setIconSize(size);
			this.cross.minSize(size, size);
			this.lead.setIconSize(size);
			this.lead.minSize(size, size);
		}
	}

	@Override
	protected void measure() {
		applyMetrics();
		super.measure();
	}

	/** A chip given less width than it needs (its line is full) gives its text the room that is left: it is cut there. */
	@Override
	protected void onLayout() {
		super.onLayout();
		final float excess = getMeasuredMinSize().x() - this.size.x();
		final float room = this.label.getMeasuredMinSize().x() - excess;
		this.label.setCutWidth(excess > 0.5f && room > 0.0f ? room : 0.0f);
	}

	/**
	 * A text too long for the chip (its line is full) ends with an ellipsis, and the chip gets the whole text as its
	 * tooltip, as long as the application did not set one of its own.
	 */
	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final boolean cut = this.label.isEllipsized();
		if (this.cutTooltip != null && !this.cutTooltip.equals(getTooltip())) {
			// the application set a tooltip of its own since: it is its, the chip manages nothing of it any more
			this.cutTooltip = null;
			return;
		}
		if (cut) {
			final String whole = this.label.getDisplayedText();
			if (this.cutTooltip == null ? !hasTooltip() : !whole.equals(this.cutTooltip)) {
				this.cutTooltip = whole;
				setTooltip(whole);
			}
		} else if (this.cutTooltip != null) {
			this.cutTooltip = null;
			setTooltip(null);
		}
	}

	/** @return whether the text shows cut with an ellipsis (the chip is narrower than its text) */
	public boolean isTextCut() {
		return this.label.isEllipsized();
	}

	/** A chip is a tab stop when the user can do something to it. */
	private void updateFocus() {
		final boolean active = this.selectable || this.removable;
		setFocusable(active);
		setTabStop(active);
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.checked) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the text, as given (a {@code _T{key}} stays one) */
	public String getText() {
		return this.label.getText();
	}

	/**
	 * Set the text.
	 * @param text a plain text or a {@code _T{key}}
	 */
	public void setText(final String text) {
		this.label.setText(text == null ? "" : text);
	}

	/** @return the name of the icon before the text, null for none */
	public String getIcon() {
		return this.lead.isVisible() ? this.lead.getIcon() : null;
	}

	/**
	 * Show an icon before the text.
	 * @param iconName the name of an icon of the theme (for instance {@code "star"}), null or empty for none
	 */
	public void setIcon(final String iconName) {
		final boolean shown = iconName != null && !iconName.isEmpty();
		if (shown) {
			this.lead.setIcon(iconName);
		}
		this.lead.setVisible(shown);
		requestRedraw();
		requestLayout();
	}

	/** @return the tooltip of the close cross */
	public String getCloseTooltip() {
		return this.cross.getTooltip();
	}

	/**
	 * Change the tooltip of the close cross (the translated {@code ewol.chip.remove} by default): a chip of a list
	 * can say what it removes.
	 * @param text a plain text or a {@code _T{key}}
	 */
	public void setCloseTooltip(final String text) {
		this.cross.setTooltip(text);
	}

	/** @return whether the chip shows a close cross and takes Delete and Backspace */
	public boolean isRemovable() {
		return this.removable;
	}

	/**
	 * Show the close cross, and take Delete and Backspace as a request to remove the chip.
	 * @param removable true for a removable chip
	 */
	public void setRemovable(final boolean removable) {
		this.removable = removable;
		this.cross.setVisible(removable);
		updateFocus();
		requestRedraw();
		requestLayout();
	}

	/** @return whether the user can toggle the chip */
	public boolean isSelectable() {
		return this.selectable;
	}

	/**
	 * Make the chip a toggle: a click, Space or Enter selects it or not.
	 * @param selectable true for a toggle
	 */
	public void setSelectable(final boolean selectable) {
		this.selectable = selectable;
		updateFocus();
	}

	/** @return whether the chip is selected (the {@code checked} state of its style) */
	public boolean isChecked() {
		return this.checked;
	}

	/**
	 * Select the chip or not, from the code: {@link #CHANGE} is not emitted.
	 * @param checked true for selected
	 */
	public void setChecked(final boolean checked) {
		if (this.checked != checked) {
			this.checked = checked;
			requestRedrawTree();
		}
	}

	/** Toggle the chip, from the code: {@link #CHANGE} is not emitted. */
	public void toggle() {
		setChecked(!this.checked);
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	/** A click on the chip: it takes the focus, and a selectable one toggles. */
	private void clickByUser() {
		if (isDisabled()) {
			return;
		}
		if (isFocusable()) {
			requestFocus(FocusCause.POINTER);
		}
		if (this.selectable) {
			toggleByUser();
		}
	}

	private void toggleByUser() {
		this.checked = !this.checked;
		requestRedrawTree();
		emit(CHANGE, this.checked);
	}

	private void removeByUser() {
		if (isDisabled() || !this.removable) {
			return;
		}
		emit(REMOVE);
	}

	/** @return whether a point of the window is on the cross, shown */
	boolean overCross(final Vector2f pos) {
		if (!this.cross.isVisible()) {
			return false;
		}
		final Vector2f origin = this.cross.getOrigin();
		final Vector2f size = this.cross.getSize();
		return pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean over = isInside(relativePosition(event.pos()));
		if (event.inputId() == 0 || event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			return over;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status() && over) {
			// the chip is the first to see the click (a parent comes before the widget under the pointer): the
			// cross removes, the rest of the chip toggles a selectable one
			if (overCross(event.pos())) {
				removeByUser();
			} else {
				clickByUser();
			}
			return true;
		}
		return over && (KeyStatus.down == event.status() || KeyStatus.up == event.status());
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.type() != KeyKeyboard.CHARACTER || event.status() != KeyStatus.down || event.getChar() == null) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final char key = event.getChar();
		if (this.selectable && (key == ' ' || event.isEnter())) {
			if (!event.repeat()) {
				toggleByUser();
			}
			return true;
		}
		if (this.removable && (key == DELETE || key == BACKSPACE)) {
			if (!event.repeat()) {
				removeByUser();
			}
			return true;
		}
		return false;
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
	 * Create a chip with its text.
	 * @param text a plain text or a {@code _T{key}}
	 * @return a new Chip
	 */
	public static Chip create(final String text) {
		return new Chip(text);
	}

	/**
	 * Create an empty chip.
	 * @return a new Chip
	 */
	public static Chip create() {
		return new Chip();
	}

	/**
	 * Fluent {@link #setText(String)}.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this chip
	 */
	public Chip text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent {@link #setIcon(String)}.
	 * @param iconName the name of an icon of the theme, null for none
	 * @return this chip
	 */
	public Chip icon(final String iconName) {
		setIcon(iconName);
		return this;
	}

	/**
	 * Fluent {@link #setCloseTooltip(String)}.
	 * @param text the tooltip of the cross
	 * @return this chip
	 */
	public Chip closeTooltip(final String text) {
		setCloseTooltip(text);
		return this;
	}

	/**
	 * Fluent {@link #setRemovable(boolean)}.
	 * @param removable true for a close cross
	 * @return this chip
	 */
	public Chip removable(final boolean removable) {
		setRemovable(removable);
		return this;
	}

	/**
	 * Fluent {@link #setSelectable(boolean)}.
	 * @param selectable true for a toggle
	 * @return this chip
	 */
	public Chip selectable(final boolean selectable) {
		setSelectable(selectable);
		return this;
	}

	/**
	 * Fluent {@link #setChecked(boolean)}.
	 * @param checked true for selected
	 * @return this chip
	 */
	public Chip checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called when the user selects or unselects the chip, with the new state.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Chip onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #REMOVE}, called when the user asks to remove the chip (the cross, Delete,
	 * Backspace). The chip stays where it is: the listener takes it out.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Chip onRemove(final Runnable listener) {
		subscribe(REMOVE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Chip borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Chip borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Chip background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Chip transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Chip border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Chip cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Chip padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Chip padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Chip padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Chip margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Chip margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Chip margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Chip onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Chip onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Chip id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Chip tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Chip tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Chip shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Chip visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Chip grow() {
		super.grow();
		return this;
	}

	@Override
	public Chip grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Chip stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Chip stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Chip align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Chip minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Chip minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Chip minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Chip maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Chip maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Chip maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Chip width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Chip height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Chip widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Chip heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Chip clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Chip clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Chip focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Chip tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Chip style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Chip disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Chip cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
