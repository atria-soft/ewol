/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeCap;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeJoin;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The header of a section: a chevron and a title, that folds the rows below it.
 */
final class PropertySectionHeader extends Widget {
	private final CompositingGC backgroundDraw = new CompositingGC();
	private final CompositingText textDraw = new CompositingText();
	private final String title;
	private final Runnable onToggle;
	private boolean collapsed;

	PropertySectionHeader(final String title, final boolean collapsed, final Runnable onToggle) {
		this.title = title;
		this.collapsed = collapsed;
		this.onToggle = onToggle;
		setStyleName("PropertyGrid");
		setFocusable(true);
		setTabStop(true);
	}

	void setCollapsed(final boolean collapsed) {
		if (this.collapsed != collapsed) {
			this.collapsed = collapsed;
			requestRedraw();
		}
	}

	boolean isCollapsed() {
		return this.collapsed;
	}

	String title() {
		return this.title;
	}

	private void toggle() {
		this.collapsed = !this.collapsed;
		requestRedraw();
		this.onToggle.run();
	}

	private void set(final boolean fold) {
		if (this.collapsed != fold) {
			toggle();
		}
	}

	private int fontSize() {
		return (int) getStyle().number("font-size", getStyleState(), 13.0f);
	}

	/** @return where the title starts: the room of the chevron, from the theme */
	private float indent() {
		return px(getStyle().number("text-indent", getStyleState(), 22.0f));
	}

	@Override
	protected void measure() {
		this.textDraw.setFontSize(fontSize());
		this.textDraw.setFontMode(FontMode.BOLD);
		final Vector2f size = this.textDraw.calculateSize(this.title);
		final float pad = px(getStyle().number("row-padding", getStyleState(), 2.0f));
		this.minSize = new Vector2f(size.x() + indent() + pad, size.y() + pad * 2);
		this.maxSize = new Vector2f(Float.MAX_VALUE, size.y() + pad * 2);
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		this.backgroundDraw.clear();
		this.textDraw.clear();
		this.textDraw.reset();
		this.backgroundDraw.setPaintFillColor(style.color("section-background", state, Color.NONE));
		this.backgroundDraw.setPaintStrokeColor(Color.NONE);
		this.backgroundDraw.addRectangle(new Vector2f(0, 0), this.size);
		// a stroke (lineTo, polyline) is drawn in the fill colour and, for lineTo, in the thickness: the stroke colour and
		// width of a rectangle do not apply to it. One polyline draws the two arms with a joint, and no seam.
		this.backgroundDraw.setPaintFillColor(style.color("section-chevron-color", state, Color.BLACK));
		final float unit = px(style.number("chevron-size", state, 4.0f));
		final float cx = px(style.number("chevron-x", state, 10.0f));
		final float cy = this.size.y() * 0.5f;
		final float width = px(style.number("chevron-width", state, 1.5f));
		final float[] path;
		if (this.collapsed) {
			path = new float[] { cx - unit * 0.5f, cy + unit, cx + unit * 0.5f, cy, cx - unit * 0.5f, cy - unit };
		} else {
			path = new float[] { cx - unit, cy + unit * 0.5f, cx, cy - unit * 0.5f, cx + unit, cy + unit * 0.5f };
		}
		this.backgroundDraw.polyline(path, width, StrokeJoin.ROUND, StrokeCap.ROUND);
		this.backgroundDraw.flush();
		this.textDraw.setFontSize(fontSize());
		this.textDraw.setFontMode(FontMode.BOLD);
		final Vector2f textSize = this.textDraw.calculateSize(this.title);
		this.textDraw.setColor(style.color("section-text-color", state, Color.BLACK));
		this.textDraw.setPos(new Vector2f(indent(), (this.size.y() - textSize.y()) * 0.5f));
		this.textDraw.print(this.title);
		this.textDraw.flush();
	}

	@Override
	protected void onDraw() {
		this.backgroundDraw.draw(true);
		this.textDraw.draw(true);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() == 1 && event.status() == KeyStatus.up) {
			requestFocus(FocusCause.POINTER);
			toggle();
			return true;
		}
		return event.inputId() == 1;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		if (event.type() == KeyKeyboard.CHARACTER) {
			final char typed = event.getChar();
			if (typed == '\n' || typed == '\r' || typed == ' ') {
				toggle();
				return true;
			}
			return false;
		}
		if (event.type() == KeyKeyboard.LEFT) {
			set(true);
			return true;
		}
		if (event.type() == KeyKeyboard.RIGHT) {
			set(false);
			return true;
		}
		return false;
	}
}
