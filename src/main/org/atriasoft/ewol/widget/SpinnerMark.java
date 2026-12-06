package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;

/**
 * The ring and the arc of a {@link Spinner}: a faint full ring ({@code track-color}) and over it an arc of
 * {@code arc-length} degrees ({@code arc-color}), both {@code stroke-width} thick, in a square of {@code size}. The
 * widget draws what its {@link Spinner} tells it ({@link #setAngle(float)}): the clock is the spinner's.
 *
 * <p>It takes the style of its spinner ({@code spinner.style("MySpinner")} restyles it) and never takes the focus.</p>
 */
final class SpinnerMark extends Widget {
	/** The size of the square when the theme gives none, in logical pixels. */
	static final float DEFAULT_SIZE = 24.0f;
	static final float DEFAULT_STROKE = 3.0f;
	static final float DEFAULT_ARC_LENGTH = 100.0f;

	/**
	 * The length of the arc of a style, in degrees, kept between 1 and 359 (a full or an empty arc would not read as a
	 * busy sign): the one reading of the key, for the drawing and for the still arc.
	 * @param style the style of the spinner
	 * @return the length of the arc, 1 to 359
	 */
	static float arcLength(final Style style) {
		return Math.max(1.0f, Math.min(359.0f, style.number("arc-length", StyleState.NORMAL, DEFAULT_ARC_LENGTH)));
	}

	private final Spinner owner;
	private final CompositingGC drawing = new CompositingGC();
	/** Where the arc starts, in degrees (counter-clockwise from the right, as the drawing does). */
	private float angle = 0.0f;

	SpinnerMark(final Spinner owner) {
		this.owner = owner;
		setFocusable(false);
		setTabStop(false);
	}

	@Override
	public Style getStyle() {
		return this.owner.getStyle();
	}

	/** @return where the arc starts at the last frame, in degrees */
	float getAngle() {
		return this.angle;
	}

	/**
	 * Turn the arc.
	 * @param degrees where the arc starts, in degrees
	 */
	void setAngle(final float degrees) {
		if (this.angle != degrees) {
			this.angle = degrees;
			requestRedraw();
		}
	}

	@Override
	protected void measure() {
		final float side = px(getStyle().number("size", StyleState.NORMAL, DEFAULT_SIZE));
		final Vector2f asked = getAskedMinSize();
		this.minSize = new Vector2f(Math.max(asked.x(), side), Math.max(asked.y(), side));
		requestRedraw();
	}

	@Override
	protected void onDraw() {
		this.drawing.draw();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.drawing.clear();
		final Style style = getStyle();
		final float side = Math.min(this.size.x(), this.size.y());
		final float radius = side * 0.5f;
		final float stroke = Math.min(radius, px(style.number("stroke-width", StyleState.NORMAL, DEFAULT_STROKE)));
		final float arc = arcLength(style);
		final Vector2f center = new Vector2f(this.size.x() * 0.5f, this.size.y() * 0.5f);
		this.drawing.setThickness(stroke);
		this.drawing.setColorBg(Color.NONE);
		this.drawing.setPos(center);
		// the faint full ring first, so that what is not yet or no more animated still reads as a spinner
		this.drawing.setColor(style.color("track-color", StyleState.NORMAL, Color.NONE));
		this.drawing.circle(radius);
		final float start = (float) Math.toRadians(this.angle);
		this.drawing.setColor(style.color("arc-color", StyleState.NORMAL, Color.NONE));
		this.drawing.circle(radius, start, start + (float) Math.toRadians(arc));
		this.drawing.flush();
	}
}
