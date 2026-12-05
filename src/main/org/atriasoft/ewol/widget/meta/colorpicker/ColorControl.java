/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;

/**
 * What the square and the strips of the color picker have in common: a bar drawn in three layers (a
 * checkerboard if needed, the gradient, then the frame and the cursor), dragged with the mouse and moved
 * with the arrows, that works on a {@link HsvColor} and tells when the user changes it.
 *
 * <p>The gradient is rebuilt only when what it shows changes (size, theme, hue...); the frame and the
 * cursor are rebuilt at each change.</p>
 */
public abstract class ColorControl extends Widget {
	/** The user moved the control: the new color. */
	public static final WidgetEvent<HsvColor> CHANGE = WidgetEvent.of(ColorControl.class, "CHANGE");

	HsvColor model = HsvColor.WHITE;

	private final CompositingGC under = new CompositingGC();
	private final CompositingGC fill = new CompositingGC();
	private final CompositingGC top = new CompositingGC();
	private List<Object> cachedKey = null;
	private boolean dragging = false;

	protected ColorControl(final String styleName) {
		setFocusable(true);
		setTabStop(true);
		setMaxClickCount(1);
		setStyleName(styleName);
	}

	/**
	 * Show a color (nothing is emitted).
	 * @param color the color
	 */
	public void setModel(final HsvColor color) {
		if (this.model.equals(color)) {
			return;
		}
		this.model = color;
		requestRedraw();
	}

	public HsvColor getModel() {
		return this.model;
	}

	public boolean isDragging() {
		return this.dragging;
	}

	/**
	 * What the gradient depends on, besides the size and the theme: it is drawn again when this changes.
	 * @return the values (compared with equals)
	 */
	protected abstract Object[] gradientKey();

	/**
	 * Draw the layers under the gradient (a checkerboard).
	 * @param gc the layer
	 * @param style the style of the widget
	 * @param state its state
	 */
	protected void drawUnder(final CompositingGC gc, final Style style, final int state) {
		// nothing by default
	}

	/**
	 * Draw the gradient.
	 * @param gc the layer
	 * @param style the style of the widget
	 * @param state its state
	 */
	protected abstract void drawGradient(CompositingGC gc, Style style, int state);

	/**
	 * Draw the frame and the cursor.
	 * @param gc the layer
	 * @param style the style of the widget
	 * @param state its state
	 */
	protected abstract void drawTop(CompositingGC gc, Style style, int state);

	/**
	 * The user moves the cursor to a point of the widget.
	 * @param xxx the x in the widget
	 * @param yyy the y in the widget
	 * @return the new color, null for no change
	 */
	protected abstract HsvColor colorAt(float xxx, float yyy);

	/**
	 * The user presses an arrow.
	 * @param key the arrow
	 * @param big true if shift is held: a bigger step
	 * @return the new color, null if the key does nothing
	 */
	protected abstract HsvColor colorAfterKey(KeyKeyboard key, boolean big);

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.dragging) {
			state |= StyleState.PRESSED;
		}
		return state;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		stopDrag();
		requestRedraw();
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		requestRedraw();
	}

	private void stopDrag() {
		if (this.dragging) {
			this.dragging = false;
			unGrabEvents();
		}
	}

	private void moveTo(final Vector2f rel) {
		final HsvColor next = colorAt(rel.x(), rel.y());
		if (next != null && !next.equals(this.model)) {
			this.model = next;
			requestRedraw();
			emit(CHANGE, next);
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() != 1) {
			return false;
		}
		final Vector2f rel = relativePosition(event.pos());
		switch (event.status()) {
			case down:
				requestFocus(FocusCause.POINTER);
				this.dragging = true;
				grabEvents();
				requestRedraw();
				moveTo(rel);
				return true;
			case move:
				if (this.dragging) {
					moveTo(rel);
					return true;
				}
				return false;
			case up:
			case upAfter:
				if (this.dragging) {
					stopDrag();
					requestRedraw();
					moveTo(rel);
					return true;
				}
				return false;
			case leave:
				// with the events grabbed, leave does not come during a drag: a safety if it does anyway
				stopDrag();
				requestRedraw();
				return false;
			default:
				return false;
		}
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		switch (event.type()) {
			case LEFT:
			case RIGHT:
			case UP:
			case DOWN:
				break;
			default:
				return false;
		}
		final HsvColor next = colorAfterKey(event.type(), event.specialKey().getShift());
		if (next == null) {
			return false;
		}
		if (!next.equals(this.model)) {
			this.model = next;
			requestRedraw();
			emit(CHANGE, next);
		}
		return true;
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final List<Object> key = keyOf();
		if (!key.equals(this.cachedKey)) {
			this.under.clear();
			this.fill.clear();
			drawUnder(this.under, style, state);
			drawGradient(this.fill, style, state);
			this.under.flush();
			this.fill.flush();
			this.cachedKey = key;
		}
		this.top.clear();
		drawTop(this.top, style, state);
		this.top.flush();
	}

	private List<Object> keyOf() {
		final Object[] own = gradientKey();
		final Object[] all = new Object[own.length + 3];
		all[0] = this.size;
		all[1] = Long.valueOf(ThemeManager.generation());
		all[2] = Integer.valueOf(getStyleState() & ~(StyleState.PRESSED | StyleState.FOCUSED));
		System.arraycopy(own, 0, all, 3, own.length);
		return Arrays.asList(all);
	}

	@Override
	protected void onDraw() {
		this.under.draw();
		this.fill.draw();
		this.top.draw();
	}

	/**
	 * @param value a value
	 * @param low its lower limit
	 * @param high its upper limit
	 * @return the value kept between them
	 */
	protected static float clamp(final float value, final float low, final float high) {
		return FMath.clamp(value, low, high);
	}

	/**
	 * @param color a color
	 * @return the color seen as a hex code would give it
	 */
	protected static Color opaque(final Color color) {
		return new Color(color.r(), color.g(), color.b(), 1.0f);
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each move of the user, with the new color. It lives as long as the
	 * widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public ColorControl onChange(final Consumer<HsvColor> listener) {
		subscribe(CHANGE, listener);
		return this;
	}
}
