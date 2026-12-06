package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Color;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.Uris;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.function.Consumer;

/**
 * CheckMark widget (checkbox indicator) that can be toggled on/off.
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user toggles it (a click); {@link #setChecked(boolean)}
 * and {@link #toggle()} never emit.</p>
 */
public final class CheckMark extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(CheckMark.class);
	
	private final CompositingSVG compositingTick = new CompositingSVG();
	/** The check mark of the theme, read again when the theme changes ({@link #onThemeChange()}). */
	private Uri uriCheckIcon = ThemeManager.iconUri("check");
	private String cachedSvgData = null;
	/** The check mark colored with {@link #coloredWith} (the style's {@code check-color}). */
	private String cachedColoredSvgData = null;
	private Color coloredWith = null;
	
	private boolean propertyValue = false;
	private boolean isDown = false;
	



	/** The user checked or unchecked the mark (never a setter): the new state. */
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(CheckMark.class, "CHANGE");
	
	/**
	 * Default constructor.
	 */
	public CheckMark() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		requestRedraw();
		setMaxClickCount(1);
		// a 16 px square inside the padding and the border of the theme
		setLeastInside(16.0f, 16.0f);
		// Frame and colors come from the theme ("CheckMark" style, "checked" state when ticked).
	}

	/** The check mark of the new theme ({@code "icons"} of the theme file). */
	@Override
	protected void onThemeChange() {
		final Uri next = ThemeManager.iconUri("check");
		if (!Uris.same(next, this.uriCheckIcon)) {
			this.uriCheckIcon = next;
			this.cachedSvgData = null;
			this.cachedColoredSvgData = null;
		}
	}

	/** The mark is in a field the user must correct (a form says so): the danger state of the theme. */
	private boolean invalid = false;

	/** @return whether the mark takes the danger state */
	boolean isInvalid() {
		return this.invalid;
	}

	/** @param invalid whether the mark takes the danger state of its style */
	void setInvalid(final boolean invalid) {
		if (this.invalid != invalid) {
			this.invalid = invalid;
			followSound();
			requestRedraw();
		}
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		if (this.isDown) {
			state |= StyleState.PRESSED;
		}
		if (this.propertyValue) {
			state |= StyleState.CHECKED;
		}
		return state;
	}
	
	public boolean isChecked() {
		return this.propertyValue;
	}
	
	protected void onChangePropertyValue() {
		requestRedraw();
	}
	
	@Override
	protected void onDraw() {
		super.onDraw();
		if (this.propertyValue) {
			this.compositingTick.draw(true);
		}
	}
	
	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		final boolean over = isInside(relPos);
		
		// the pointer leaves, or its state is reset (a popup opens): the press is over (hover is the base widget's)
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			if (this.isDown) {
				this.isDown = false;
				requestRedraw();
			}
			return true;
		}

		// a move of the pointer without a button down: hover is followed by the base widget
		if (event.inputId() == 0) {
			return over;
		}
		
		// Only handle primary mouse button (inputId == 1)
		if (event.inputId() != 1) {
			return false;
		}
		
		if (KeyStatus.pressSingle == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			toggleByUser();
			return true;
		}
		
		if (KeyStatus.down == event.status() && over) {
			requestFocus(FocusCause.POINTER);
			this.isDown = true;
			requestRedraw();
			return true;
		}
		
		if (KeyStatus.move == event.status()) {
			if (this.isDown) {
				requestRedraw();
			}
			return over;
		}
		
		if (KeyStatus.up == event.status() && this.isDown) {
			requestFocus(FocusCause.POINTER);
			this.isDown = false;
			requestRedraw();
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
		this.isDown = false;
		requestRedraw();
	}
	
	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		regenerateDisplay();
	}
	
	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		if (this.cachedSvgData == null) {
			this.cachedSvgData = Uri.getAllDataString(this.uriCheckIcon);
		}
		final Color checkColor = getStyle().color("check-color", getStyleState(), getInheritedTextColor());
		if (this.cachedColoredSvgData == null || !checkColor.equals(this.coloredWith)) {
			this.cachedColoredSvgData = this.cachedSvgData == null ? null
					: this.cachedSvgData.replace("#000000", String.format("#%02X%02X%02X",
							(int) (checkColor.r() * 255), (int) (checkColor.g() * 255), (int) (checkColor.b() * 255)));
			this.coloredWith = checkColor;
		}
		final Vector2f tickSize = this.overPositionStop.less(this.overPositionStart);
		this.compositingTick.setSource(this.cachedColoredSvgData, tickSize.toVector2i());
		this.compositingTick.setPos(this.overPositionStart.add(px(2.0f)));
		this.compositingTick.print(tickSize.less(px(4.0f)));
		this.compositingTick.flush();
	}
	
	/**
	 * Check or uncheck the mark, from the code: {@link #CHANGE} is not emitted.
	 * @param checked the new state
	 */
	public void setChecked(final boolean checked) {
		if (this.propertyValue == checked) {
			return;
		}
		this.propertyValue = checked;
		onChangePropertyValue();
	}

	/**
	 * Toggle the tick value, from the code: {@link #CHANGE} is not emitted.
	 */
	public void toggle() {
		setChecked(!this.propertyValue);
	}

	/** The user toggled the mark (a click on it, or on the label of its check box): {@link #CHANGE} is emitted. */
	void toggleByUser() {
		setChecked(!this.propertyValue);
		emit(CHANGE, this.propertyValue);
	}
	
	/**
	 * Check if the tick is currently pressed.
	 * @return true if pressed
	 */
	public boolean isPressed() {
		return this.isDown;
	}
	
	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================
	
	/**
	 * Create a new CheckMark.
	 * @return a new CheckMark
	 */
	public static CheckMark create() {
		return new CheckMark();
	}
	
	/**
	 * Fluent method to set checked state.
	 * @param checked true to check
	 * @return this tick for chaining
	 */
	public CheckMark checked(final boolean checked) {
		setChecked(checked);
		return this;
	}
	
	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new state. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public CheckMark onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public CheckMark borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public CheckMark borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public CheckMark background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public CheckMark transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public CheckMark border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public CheckMark cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public CheckMark padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public CheckMark padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public CheckMark padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public CheckMark margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public CheckMark margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public CheckMark margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public CheckMark onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public CheckMark onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public CheckMark id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public CheckMark tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public CheckMark tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public CheckMark shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public CheckMark visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public CheckMark grow() {
		super.grow();
		return this;
	}

	@Override
	public CheckMark grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public CheckMark stretch() {
		super.stretch();
		return this;
	}

	@Override
	public CheckMark stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public CheckMark align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public CheckMark minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public CheckMark minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public CheckMark minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public CheckMark maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public CheckMark maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public CheckMark maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public CheckMark width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public CheckMark height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public CheckMark widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public CheckMark heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public CheckMark clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public CheckMark clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public CheckMark focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public CheckMark tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public CheckMark style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public CheckMark disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public CheckMark cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
