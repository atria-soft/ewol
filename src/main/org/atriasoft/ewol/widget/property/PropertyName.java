/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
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
	private boolean dragging = false;
	private double accumulated = 0.0;
	private double startValue = 0.0;
	private float lastX = 0.0f;
	private String shown = "";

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

	void setHelp(final String help) {
		this.help = help;
		setTooltip(this.text, help == null ? "" : help);
	}

	void setScrub(final PropertyEditor.Scrub scrub) {
		this.scrub = scrub;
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
		this.minSize = new Vector2f(this.axis >= 0 ? size.x() + pad * 2 : px(24.0f), size.y() + pad * 2);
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
		return this.scrub != null ? Cursor.resizeColumn : null;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (this.scrub == null || event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			requestFocus(FocusCause.POINTER);
			this.dragging = true;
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
			this.scrub.commit(this.accumulated);
			return true;
		}
		return false;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (this.dragging && event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down
				&& event.getChar() == 0x1B) {
			this.dragging = false;
			this.scrub.cancel();
			return true;
		}
		return false;
	}
}
