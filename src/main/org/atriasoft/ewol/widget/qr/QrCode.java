/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.qr;

import java.util.Objects;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;

/**
 * A QR code of a text ({@link QrEncoder}): dark modules on a light square that holds the quiet zone, always dark on light
 * whatever the theme. A module is a whole number of pixels of the screen and the code sits on whole pixels, so that a
 * reader sees sharp modules; it grows with the room it is given, its modules square. The text is encoded when it or the
 * level changes, never at a layout or a frame. A text too long for a code ({@link #getMatrix()} null) shows "Too long
 * for a QR code" in the language of the application; a widget too small for the code (under one pixel a module) draws
 * no code and shows "Too small for this QR code" ({@link #getMatrix()} still returns the code). It takes no focus and no
 * input.
 *
 * <p>Theme style {@code QrCode}: {@code dark-color}, {@code light-color}, {@code module-size} (the side of a module at
 * the least size, in logical pixels), {@code quiet-zone} (in modules, when {@link #quietZone(int)} is not set),
 * {@code radius} (the corners of the light square; 0 when the quiet zone is 0), {@code message-color} and
 * {@code font-size} (the messages: text too long, widget too small).</p>
 */
public final class QrCode extends Widget {
	private String text;
	private QrErrorCorrection errorCorrection = QrErrorCorrection.MEDIUM;
	private int quietZone = -1;
	private QrMatrix matrix;
	private int encodeCount = 0;
	// what the last drawing used, for the tests: the side of a module (pixels of the screen) and the light square
	private int drawnModule = 0;
	private Vector2f drawnOrigin = Vector2f.ZERO;
	private float drawnRadius = 0.0f;
	private boolean tooSmall = false;

	private final CompositingGC shapes = new CompositingGC();
	private final CompositingText message = new CompositingText();

	public QrCode() {
		this("");
	}

	private QrCode(final String text) {
		this.text = text;
		setFocusable(false);
		setTabStop(false);
		encode();
	}

	/**
	 * A QR code of a text, at level MEDIUM (encoded once).
	 * @param text the text (null is the empty text)
	 * @return the widget
	 */
	public static QrCode create(final String text) {
		return new QrCode(text == null ? "" : text);
	}

	private void encode() {
		this.encodeCount++;
		QrMatrix encoded;
		try {
			encoded = QrEncoder.encode(this.text, this.errorCorrection);
		} catch (final QrDataTooLongException ex) {
			encoded = null;
		}
		this.matrix = encoded;
		requestLayout();
		requestRedraw();
	}

	/**
	 * Set the text of the code; it is encoded at once (the level may be raised while the data still fits its version).
	 * @param text the text (null is the empty text)
	 */
	public void setText(final String text) {
		final String value = text == null ? "" : text;
		if (value.equals(this.text)) {
			return;
		}
		this.text = value;
		encode();
	}

	/**
	 * @param text the text of the code (null is the empty text)
	 * @return this widget for chaining
	 */
	public QrCode text(final String text) {
		setText(text);
		return this;
	}

	public String getText() {
		return this.text;
	}

	/**
	 * Set the error correction level asked, at least (MEDIUM by default); the code is encoded again.
	 * @param level the level (not null)
	 */
	public void setErrorCorrection(final QrErrorCorrection level) {
		Objects.requireNonNull(level, "level");
		if (level == this.errorCorrection) {
			return;
		}
		this.errorCorrection = level;
		encode();
	}

	/**
	 * @param level the error correction level asked, at least (not null)
	 * @return this widget for chaining
	 */
	public QrCode errorCorrection(final QrErrorCorrection level) {
		setErrorCorrection(level);
		return this;
	}

	/** @return the error correction level asked (the code's own is {@code getMatrix().getErrorCorrection()}) */
	public QrErrorCorrection getErrorCorrection() {
		return this.errorCorrection;
	}

	/**
	 * Set the quiet zone, the light margin around the code, in modules (the standard asks for 4).
	 * @param modules the margin in modules, or a negative value for the theme's ({@code quiet-zone}, 4)
	 */
	public void setQuietZone(final int modules) {
		final int value = Math.max(-1, modules);
		if (value == this.quietZone) {
			return;
		}
		this.quietZone = value;
		requestLayout();
		requestRedraw();
	}

	/**
	 * @param modules the quiet zone in modules, or a negative value for the theme's
	 * @return this widget for chaining
	 */
	public QrCode quietZone(final int modules) {
		setQuietZone(modules);
		return this;
	}

	/** @return the quiet zone in modules: the one set, else the theme's */
	public int getQuietZone() {
		if (this.quietZone >= 0) {
			return this.quietZone;
		}
		return Math.max(0, Math.round(getStyle().number("quiet-zone", getStyleState(), 4.0f)));
	}

	/** @return the code of the text, null when the text is too long for a QR code at the level asked */
	public QrMatrix getMatrix() {
		return this.matrix;
	}

	/** The number of encodings done, for the tests (an encoding only when the text or the level changes). */
	int getEncodeCount() {
		return this.encodeCount;
	}

	/** The side of a module in the last drawing, in pixels of the screen (0 when no code was drawn). */
	int getDrawnModule() {
		return this.drawnModule;
	}

	/** The lower left corner of the light square in the last drawing, in the widget, pixels of the screen. */
	Vector2f getDrawnOrigin() {
		return this.drawnOrigin;
	}

	/** The corner radius of the light square in the last drawing, in pixels of the screen (0 without a quiet zone). */
	float getDrawnRadius() {
		return this.drawnRadius;
	}

	/** Whether the last drawing showed "too small" instead of the code (the widget is smaller than the code). */
	boolean isTooSmall() {
		return this.tooSmall;
	}

	/** The side of the light square in modules: the code and its quiet zone on both sides. */
	private int sideModules() {
		return this.matrix.getSize() + 2 * getQuietZone();
	}

	private String messageText() {
		return ETranslate.tr("ewol.qrcode.tooLong");
	}

	@Override
	protected void measure() {
		super.measure();
		final Style style = getStyle();
		final int state = getStyleState();
		final Vector2f natural;
		if (this.matrix != null) {
			final float module = Math.max(1, Math.round(px(style.number("module-size", state, 3.0f))));
			final float side = sideModules() * module;
			natural = new Vector2f(side, side);
		} else {
			this.message.setFontSize(Math.max(1, Math.round(style.number("font-size", state, 14.0f))));
			final Vector2f measured = this.message.calculateSize(messageText());
			natural = new Vector2f((float) Math.ceil(measured.x()), (float) Math.ceil(measured.y()));
		}
		this.minSize = Vector2f.max(this.minSize, natural);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		requestRedraw();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		this.shapes.clear();
		this.message.clear();
		this.drawnModule = 0;
		this.drawnOrigin = Vector2f.ZERO;
		this.drawnRadius = 0.0f;
		this.tooSmall = false;
		if (this.matrix == null) {
			drawMessage(style, state, "ewol.qrcode.tooLong");
		} else if (!drawCode(style, state)) {
			this.tooSmall = true;
			drawMessage(style, state, "ewol.qrcode.tooSmall");
		}
		this.shapes.flush();
		this.message.flush();
	}

	/** A message centred in the widget, in the theme's message style. */
	private void drawMessage(final Style style, final int state, final String key) {
		this.message.setFontSize(Math.max(1, Math.round(style.number("font-size", state, 14.0f))));
		final String text = ETranslate.tr(key);
		final Vector2f measured = this.message.calculateSize(text);
		this.message.setColor(style.color("message-color", state, Color.GRAY));
		this.message.setPos(new Vector2f(snap(this.origin.x(), (this.size.x() - measured.x()) * 0.5f),
				snap(this.origin.y(), (this.size.y() - measured.y()) * 0.5f)));
		this.message.print(text);
	}

	/** A local position that lands on a whole pixel of the screen once the origin of the widget is added. */
	private static float snap(final float origin, final float local) {
		return Math.round(origin + local) - origin;
	}

	/** @return false when the widget is smaller than the code at one pixel a module: nothing is drawn */
	private boolean drawCode(final Style style, final int state) {
		final int size = this.matrix.getSize();
		final int quiet = getQuietZone();
		final int side = sideModules();
		final int module = (int) Math.floor(Math.min(this.size.x(), this.size.y()) / side);
		if (module < 1) {
			return false;
		}
		final float extent = (float) side * module;
		final float left = snap(this.origin.x(), (this.size.x() - extent) * 0.5f);
		final float bottom = snap(this.origin.y(), (this.size.y() - extent) * 0.5f);
		this.drawnModule = module;
		this.drawnOrigin = new Vector2f(left, bottom);
		// the light square, quiet zone included
		this.shapes.setPaintStrokeWidth(0.0f);
		this.shapes.setPaintFillColor(style.color("light-color", state, Color.WHITE));
		// no rounded corners without a quiet zone: they would leave the square corners of the finder patterns out
		final float radius = quiet == 0 ? 0.0f : Math.max(0.0f, px(style.number("radius", state, 0.0f)));
		this.drawnRadius = radius;
		this.shapes.addRectangle(new Vector2f(left, bottom), new Vector2f(extent, extent), new Vector2f(radius, radius));
		// the dark modules: one plain rectangle (no antialiased fringe) for each horizontal run, row 0 at the top
		this.shapes.setPaintFillColor(style.color("dark-color", state, Color.BLACK));
		for (int row = 0; row < size; row++) {
			final float y = bottom + (float) (side - quiet - row - 1) * module;
			int column = 0;
			while (column < size) {
				if (!this.matrix.isDark(column, row)) {
					column++;
					continue;
				}
				final int start = column;
				while (column < size && this.matrix.isDark(column, row)) {
					column++;
				}
				this.shapes.addRectangle(new Vector2f(left + (float) (quiet + start) * module, y),
						new Vector2f((float) (column - start) * module, module));
			}
		}
		return true;
	}

	@Override
	protected void onThemeChange() {
		requestLayout();
		requestRedraw();
	}

	@Override
	protected void onDraw() {
		this.shapes.draw();
		this.message.draw();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public QrCode onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public QrCode onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public QrCode id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public QrCode tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public QrCode tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public QrCode shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public QrCode visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public QrCode grow() {
		super.grow();
		return this;
	}

	@Override
	public QrCode grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public QrCode stretch() {
		super.stretch();
		return this;
	}

	@Override
	public QrCode stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public QrCode align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public QrCode minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public QrCode minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public QrCode minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public QrCode maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public QrCode maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public QrCode maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public QrCode width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public QrCode height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public QrCode widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public QrCode heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public QrCode clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public QrCode clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public QrCode focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public QrCode tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public QrCode style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public QrCode disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public QrCode cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
