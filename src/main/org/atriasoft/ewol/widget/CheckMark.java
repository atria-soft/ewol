package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Padding;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * CheckMark widget (checkbox indicator) that can be toggled on/off.
 *
 * Signals emitted:
 * - signalDown: when tick is pressed down
 * - signalUp: when tick is released
 * - signalClick: when tick is clicked
 * - signalValue: when tick value changes (emits the new boolean value)
 */
public class CheckMark extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(CheckMark.class);
	
	private final CompositingSVG compositingTick = new CompositingSVG();
	private final Uri uriCheckIcon = new Uri("THEME", "icon/check.svg", "ewol");
	private String cachedSvgData = null;
	/** The check mark colored with {@link #coloredWith} (the style's {@code check-color}). */
	private String cachedColoredSvgData = null;
	private Color coloredWith = null;
	
	/** Periodic call handle to remove it when needed */
	protected Connection periodicConnectionHandle = new Connection();
	
	private boolean propertyValue = false;
	private boolean isDown = false;
	private boolean mouseHover = false;
	
	public SignalEmpty signalDown = new SignalEmpty();

	public SignalEmpty signalUp = new SignalEmpty();

	public SignalEmpty signalClick = new SignalEmpty();

	public Signal<Boolean> signalValue = new Signal<>();
	
	/**
	 * Default constructor.
	 */
	public CheckMark() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		markToRedraw();
		setMouseLimit(1);
		minSize(16f, 16f);
		// Frame and colors come from the theme ("CheckMark" style, "checked" state when ticked).
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.mouseHover) {
			state |= StyleState.HOVER;
		}
		if (this.isDown) {
			state |= StyleState.PRESSED;
		}
		if (this.propertyValue) {
			state |= StyleState.CHECKED;
		}
		return state;
	}
	
	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
		final Padding padding = Padding.ZERO;
		final Vector2i minHeight = Vector2i.VALUE_16;

		Vector2f minimumSizeBase = new Vector2f(minHeight.x(), minHeight.y());
		minimumSizeBase = minimumSizeBase.add(padding.x(), padding.y());
		this.minSize = Vector2f.max(this.minSize, minimumSizeBase);
		LOGGER.trace("min size = {}", this.minSize);
	}

	@JsonProperty("value")
	@JacksonXmlProperty(isAttribute = true, localName = "value")
	public boolean isChecked() {
		return this.propertyValue;
	}
	
	protected void onChangePropertyValue() {
		markToRedraw();
	}
	
	@Override
	protected void onDraw() {
		super.onDraw();
		if (this.propertyValue) {
			this.compositingTick.draw(true);
		}
	}
	
	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		final boolean over = isInside(relPos);
		
		// Handle cursor leave
		if (event.status() == KeyStatus.leave) {
			this.isDown = false;
			this.mouseHover = false;
			markToRedraw();
			return true;
		}
		
		// Handle hover detection (inputId == 0 means cursor movement without button press)
		if (event.inputId() == 0) {
			if (over != this.mouseHover) {
				this.mouseHover = over;
				markToRedraw();
			}
			return over;
		}
		
		// Only handle primary mouse button (inputId == 1)
		if (event.inputId() != 1) {
			return false;
		}
		
		if (KeyStatus.pressSingle == event.status() && over) {
			keepFocus();
			this.signalClick.emit();
			setChecked(!this.propertyValue);
			return true;
		}
		
		if (KeyStatus.down == event.status() && over) {
			keepFocus();
			this.isDown = true;
			markToRedraw();
			this.signalDown.emit();
			return true;
		}
		
		if (KeyStatus.move == event.status()) {
			if (this.isDown) {
				markToRedraw();
			}
			return over;
		}
		
		if (KeyStatus.up == event.status() && this.isDown) {
			keepFocus();
			this.isDown = false;
			this.signalUp.emit();
			markToRedraw();
			return true;
		}
		
		return false;
	}
	
	@Override
	protected void onGetFocus() {
		markToRedraw();
	}

	@Override
	protected void onLostFocus() {
		this.isDown = false;
		markToRedraw();
	}
	
	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		regenerateDisplay();
	}
	
	@Override
	public void regenerateDisplay() {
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
	
	public void setChecked(final boolean checked) {
		if (this.propertyValue == checked) {
			return;
		}
		this.propertyValue = checked;
		this.signalValue.emit(this.propertyValue);
		onChangePropertyValue();
	}
	
	/**
	 * Toggle the tick value.
	 */
	public void toggle() {
		setChecked(!this.propertyValue);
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
	 * Fluent method to connect a value change callback.
	 * @param callback the callback to invoke when value changes
	 * @return this tick for chaining
	 */
	public CheckMark onValueChange(final java.util.function.Consumer<Boolean> callback) {
		keepConnection(this.signalValue.connect(callback::accept));
		return this;
	}
	
	/**
	 * Fluent method to connect a click callback.
	 * @param callback the callback to invoke when clicked
	 * @return this tick for chaining
	 */
	public CheckMark onClick(final Runnable callback) {
		keepConnection(this.signalClick.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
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

	// from SingleContainer
	@Override
	public CheckMark child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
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
	// END fluent overrides
}
