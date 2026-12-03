package org.atriasoft.ewol.widget;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Padding;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RadioMark widget — circular indicator for radio button selection.
 * Displays an empty circle when unselected and a filled dot inside when selected.
 *
 * <p>Unlike {@link CheckMark}, clicking this widget always sets the value to {@code true}
 * (deselection is managed by {@link RadioGroup}).</p>
 *
 * Signals emitted:
 * - signalDown: when indicator is pressed down
 * - signalUp: when indicator is released
 * - signalClick: when indicator is clicked
 * - signalValue: when value changes (emits the new boolean value)
 */
public class RadioMark extends Box {
	private static final Logger LOGGER = LoggerFactory.getLogger(RadioMark.class);

	private final CompositingGC compositingCircle = new CompositingGC();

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
	public RadioMark() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		markToRedraw();
		setMouseLimit(1);
		minSize(16f, 16f);
		// The ring and the dot take their colors from the theme ("RadioMark" style:
		// ring-color, ring-fill, dot-color; "checked" state when selected).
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

	public boolean isChecked() {
		return this.propertyValue;
	}

	public void setChecked(final boolean checked) {
		if (this.propertyValue == checked) {
			return;
		}
		this.propertyValue = checked;
		this.signalValue.emit(this.propertyValue);
		markToRedraw();
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.compositingCircle.draw(true);
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		final boolean over = isInside(relPos);

		if (event.status() == KeyStatus.leave) {
			this.isDown = false;
			this.mouseHover = false;
			markToRedraw();
			return true;
		}

		if (event.inputId() == 0) {
			if (over != this.mouseHover) {
				this.mouseHover = over;
				markToRedraw();
			}
			return over;
		}

		if (event.inputId() != 1) {
			return false;
		}

		if (KeyStatus.pressSingle == event.status() && over) {
			keepFocus();
			this.signalClick.emit();
			// Radio: always set to true (deselection is managed by RadioGroup)
			if (!this.propertyValue) {
				setChecked(true);
			}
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
		this.compositingCircle.clear();

		final Vector2f areaStart = this.overPositionStart;
		final Vector2f areaStop = this.overPositionStop;
		final Vector2f areaSize = areaStop.less(areaStart);
		final float side = Math.min(areaSize.x(), areaSize.y());
		final float centerX = areaStart.x() + areaSize.x() * 0.5f;
		final float centerY = areaStart.y() + areaSize.y() * 0.5f;
		final float outerRadius = side * 0.5f - px(1.0f);
		final float borderThickness = px(1.5f);

		final Style style = getStyle();
		final int state = getStyleState();
		final Color dotColor = style.color("dot-color", state, Color.BLUE);
		// Draw outer circle border
		this.compositingCircle.setColor(style.color("ring-color", state, Color.BLACK));
		this.compositingCircle.setPos(new Vector2f(centerX, centerY));
		this.compositingCircle.setThickness(borderThickness);
		this.compositingCircle.setColorBg(style.color("ring-fill", state, Color.WHITE));
		this.compositingCircle.circle(outerRadius);

		// Draw inner filled dot when selected
		if (this.propertyValue) {
			final float innerRadius = outerRadius * 0.5f;
			this.compositingCircle.setColor(dotColor);
			this.compositingCircle.setColorBg(dotColor);
			this.compositingCircle.setThickness(0);
			this.compositingCircle.setPos(new Vector2f(centerX, centerY));
			this.compositingCircle.circle(innerRadius);
		}

		this.compositingCircle.flush();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static RadioMark create() {
		return new RadioMark();
	}

	public RadioMark checked(final boolean checked) {
		setChecked(checked);
		return this;
	}

	public RadioMark onValueChange(final java.util.function.Consumer<Boolean> callback) {
		keepConnection(this.signalValue.connect(callback::accept));
		return this;
	}

	public RadioMark onClick(final Runnable callback) {
		keepConnection(this.signalClick.connect(callback));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public RadioMark borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public RadioMark borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public RadioMark background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public RadioMark border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public RadioMark cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public RadioMark padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public RadioMark padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public RadioMark padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public RadioMark margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public RadioMark margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public RadioMark margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from SingleContainer
	@Override
	public RadioMark child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
	@Override
	public RadioMark tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public RadioMark tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public RadioMark visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public RadioMark grow() {
		super.grow();
		return this;
	}

	@Override
	public RadioMark grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public RadioMark stretch() {
		super.stretch();
		return this;
	}

	@Override
	public RadioMark stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public RadioMark align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public RadioMark minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public RadioMark minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public RadioMark minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public RadioMark maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public RadioMark maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public RadioMark maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public RadioMark width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public RadioMark height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public RadioMark widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public RadioMark heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public RadioMark clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public RadioMark clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public RadioMark focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public RadioMark tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public RadioMark style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public RadioMark disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
