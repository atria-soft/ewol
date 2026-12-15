/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import java.util.function.Supplier;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The name of a row, or the letter of an axis: a text cut with an ellipsis, shown whole in its tooltip, and that can be
 * dragged to change a number.
 */
final class PropertyName extends Widget {
	private static final String ELLIPSIS = "…";
	private final CompositingText textDraw = new CompositingText();
	private final String text;
	private final int axis;
	private boolean modified = false;
	private String help = null;
	private PropertyEditor.Scrub scrub = null;
	private boolean scrubEnabled = true;
	private boolean dragging = false;
	private double accumulated = 0.0;
	private double startValue = 0.0;
	private float lastX = 0.0f;
	private String shown = "";
	/** The widget that had the focus when the press came, null when none. */
	private Widget focusBefore = null;
	private Supplier<Widget> focusTarget = null;
	/** The grab of Escape at the window while a drag runs (Escape cancels it whatever has the focus), null when none. */
	private Subscription escapeGrab = null;

	/**
	 * @param text the name, or the letter of the axis
	 * @param axis -1 for a name, 0 to 2 for the letter of an axis
	 */
	PropertyName(final String text, final int axis) {
		this.text = text;
		this.axis = axis;
		setStyleName("PropertyGrid");
		setFocusable(false);
		setTooltip(text);
	}

	void setModified(final boolean modified) {
		if (this.modified != modified) {
			this.modified = modified;
			requestRedraw();
		}
	}

	/** @return whether the row differs from its default (the name is then drawn marked) */
	boolean isModified() {
		return this.modified;
	}

	void setHelp(final String help) {
		this.help = help;
		setTooltip(this.text, help == null ? "" : help);
	}

	void setScrub(final PropertyEditor.Scrub scrub) {
		this.scrub = scrub;
		// focusable, never a tab stop: while the name is dragged it holds the focus (Escape is grabbed at the window)
		setFocusable(scrub != null);
	}

	/**
	 * Let the name be dragged, or not (a row that is disabled or has no setter cannot be scrubbed). A drag in progress
	 * is cancelled.
	 * @param enabled whether a press on the name starts a drag
	 */
	void setScrubEnabled(final boolean enabled) {
		if (this.scrubEnabled == enabled) {
			return;
		}
		this.scrubEnabled = enabled;
		if (!enabled) {
			cancelScrub();
		}
	}

	private int fontSize() {
		return (int) getStyle().number("font-size", getStyleState(), 13.0f);
	}

	private void prepare() {
		this.textDraw.setFontSize(fontSize());
		this.textDraw.setFontMode(this.modified && this.axis < 0 ? FontMode.BOLD : FontMode.REGULAR);
	}

	@Override
	protected void measure() {
		prepare();
		final Vector2f size = this.textDraw.calculateSize(this.text);
		final float pad = px(getStyle().number("row-padding", getStyleState(), 2.0f));
		this.minSize = new Vector2f(this.axis >= 0 ? size.x() + pad * 2 : px(getStyle().number("name-min-width", getStyleState(), 24.0f)), size.y() + pad * 2);
		this.maxSize = new Vector2f(Float.MAX_VALUE, size.y() + pad * 2);
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.textDraw.clear();
		this.textDraw.reset();
		prepare();
		final Style style = getStyle();
		final int state = getStyleState();
		Color color = style.color("name-color", state, Color.BLACK);
		if (this.axis == 0) {
			color = style.color("axis-x-color", state, color);
		} else if (this.axis == 1) {
			color = style.color("axis-y-color", state, color);
		} else if (this.axis == 2) {
			color = style.color("axis-z-color", state, color);
		} else if (this.modified) {
			color = style.color("modified-color", state, color);
		}
		final float pad = px(style.number("row-padding", state, 2.0f));
		final float room = this.size.x() - pad;
		String out = this.text;
		if (this.textDraw.calculateSize(out).x() > room) {
			int end = out.length();
			while (end > 0 && this.textDraw.calculateSize(out.substring(0, end) + ELLIPSIS).x() > room) {
				end--;
			}
			out = out.substring(0, end) + ELLIPSIS;
		}
		this.shown = out;
		final Vector2f textSize = this.textDraw.calculateSize(out);
		this.textDraw.setColor(color);
		this.textDraw.setPos(new Vector2f(pad, (this.size.y() - textSize.y()) * 0.5f));
		this.textDraw.print(out);
		this.textDraw.flush();
	}

	/** @return the text as it is drawn (cut with an ellipsis when it does not fit) */
	String shownText() {
		return this.shown;
	}

	@Override
	protected void onDraw() {
		this.textDraw.draw(true);
	}

	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		return this.scrub != null && this.scrubEnabled ? Cursor.resizeColumn : null;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	/** @return whether a drag of the name is in progress */
	boolean isScrubbing() {
		return this.dragging;
	}

	/**
	 * End a drag that is in progress without giving the value: the value of the object shows again, nobody is told.
	 * @return whether there was a drag to cancel
	 */
	boolean cancelScrub() {
		if (!this.dragging) {
			return false;
		}
		this.dragging = false;
		releaseEscape();
		if (this.scrub != null) {
			this.scrub.cancel();
		}
		dropFocus();
		return true;
	}

	private void releaseEscape() {
		if (this.escapeGrab != null) {
			this.escapeGrab.unsubscribe();
			this.escapeGrab = null;
		}
	}

	/**
	 * Say which widget of the row takes the focus after a drag, when the one that had it before the press is no longer
	 * shown.
	 * @param target gives the first editor part that is shown and enabled, null for none
	 */
	void setFocusTarget(final Supplier<Widget> target) {
		this.focusTarget = target;
	}

	/**
	 * The drag is over: the focus it took goes back to the widget that had it before the press (the keyboard position
	 * is kept, Tab goes on from there) if it is still shown and enabled, else to the first editor part of the row if it
	 * is shown and enabled, else nobody is focused.
	 */
	private void dropFocus() {
		final WidgetManager manager = getWidgetManager();
		final Widget before = this.focusBefore;
		this.focusBefore = null;
		if (manager.focusGet() != this) {
			return;
		}
		// the window holds the focus when nothing else does: that is no keyboard position to give back
		if (before != null && before != this && !(before instanceof Window) && isUsable(before)) {
			manager.focusKeepRestoring(before);
			return;
		}
		final Widget target = this.focusTarget == null ? null : this.focusTarget.get();
		if (target != null && target != this && target.isVisible() && !target.isDisabled()) {
			// a compound field (a number field) passes the request to its entry
			target.requestFocus(FocusCause.POINTER);
		}
		if (manager.focusGet() == this) {
			manager.focusClear();
		}
	}

	private static boolean isUsable(final Widget widget) {
		return widget.isVisible() && !widget.isDisabled() && widget.isFocusable();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.status() == KeyStatus.abort) {
			cancelScrub();
			return false;
		}
		if (this.scrub == null || !this.scrubEnabled || event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			this.focusBefore = getWidgetManager().focusGet();
			requestFocus(FocusCause.POINTER);
			this.dragging = true;
			// Escape cancels the drag wherever the focus went (a field of the row that kept it, a focus moved by code)
			releaseEscape();
			final Window window = getWindow();
			if (window != null) {
				this.escapeGrab = WidgetInternals.grabEscape(window, this, this::cancelScrub);
			}
			this.startValue = this.scrub.start();
			this.accumulated = this.startValue;
			this.lastX = event.pos().x();
			return true;
		}
		if (!this.dragging) {
			return false;
		}
		if (event.status() == KeyStatus.move) {
			final float dx = event.pos().x() - this.lastX;
			this.lastX = event.pos().x();
			double factor = 1.0;
			if (event.specialKey().getShift()) {
				factor = 0.1;
			} else if (event.specialKey().getCtrl()) {
				factor = 10.0;
			}
			this.accumulated += dx / px(1.0f) * this.scrub.step() * factor;
			this.accumulated = Math.max(this.scrub.min(), Math.min(this.scrub.max(), this.accumulated));
			this.scrub.preview(this.accumulated);
			return true;
		}
		if (event.status() == KeyStatus.up) {
			this.dragging = false;
			releaseEscape();
			dropFocus();
			this.scrub.commit(this.accumulated);
			return true;
		}
		return false;
	}
}
