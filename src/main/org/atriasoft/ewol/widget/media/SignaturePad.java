package org.atriasoft.ewol.widget.media;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A pad to sign with the pointer: freehand strokes, smoothed, kept as data and given back as an image.
 * <pre>{@code
 * final SignaturePad pad = SignaturePad.create().penWidth(2.5f).onStrokeEnd(stroke -> save.setDisabled(pad.isEmpty()));
 * final BufferedImage png = pad.toImage(2.0f);       // transparent, twice the size of the pad
 * pad.clear();                                       // the program: silent
 * }</pre>
 *
 * <p><b>Drawing.</b> A drag draws a stroke, a click a dot. A point is kept when it is {@link #MIN_SPACING} logical
 * pixels from the one before; the {@link #setSmoothing(boolean) smoothing} draws a Catmull-Rom curve through them
 * instead of straight segments, and {@link #setVariableWidth(boolean) the variable width} makes the line thinner where
 * the pen goes fast (it needs the time of the points). The pen color and width are the {@code pen-color} and
 * {@code pen-width} of the theme ({@code SignaturePad} style), or {@link #setPenColor(Color)} and
 * {@link #setPenWidth(float)}. The background shows a baseline ({@link #setBaseline(boolean)}) and, while nothing is
 * drawn, a hint ({@link #setHint(String)}: "Sign here" in the language of the application).</p>
 *
 * <p><b>Result.</b> {@link #getStrokes()} are the strokes as data (points in logical pixels from the top left of the
 * pad, with their time): keep them, then {@link #setStrokes(List)} draws them again, silently.
 * {@link #toImage(float)} draws the pad on a transparent image at a scale, {@link #toInkImage(float, float)} only
 * the ink and a margin. {@link #isEmpty()} tells whether there is something to save.</p>
 *
 * <p><b>Undo.</b> {@link #undo()} removes the last stroke, {@link #clear()} all of them: the program's; a focused pad
 * also takes Ctrl+Z (undo) and Delete or Backspace (clear) from the user. The events are the user's:
 * {@link #STROKE_END} ({@link #onStrokeEnd}: a stroke is done), {@link #UNDO} ({@link #onUndo}), {@link #CLEAR}
 * ({@link #onClear}); {@link #clear()}, {@link #undo()} and {@link #setStrokes(List)} emit nothing. A disabled pad
 * shows its strokes and takes no input.</p>
 */
public final class SignaturePad extends AbstractBox {
	/** The user lifted the pen: the stroke that is done. */
	public static final WidgetEvent<SignatureStroke> STROKE_END = WidgetEvent.of(SignaturePad.class, "STROKE_END");
	/** The user removed the last stroke (Ctrl+Z): the stroke removed. */
	public static final WidgetEvent<SignatureStroke> UNDO = WidgetEvent.of(SignaturePad.class, "UNDO");
	/** The user cleared the pad (Delete or Backspace). */
	public static final WidgetEvent<Void> CLEAR = WidgetEvent.of(SignaturePad.class, "CLEAR");

	/** The least distance between two points of a stroke, in logical pixels. */
	public static final float MIN_SPACING = 1.5f;
	/** The curve is cut in this number of pieces between two points. */
	private static final int SUBDIVISIONS = 4;
	private static final EventShortCut UNDO_KEY = EventShortCut.parseOrThrow("SignaturePad.undo", "ctrl+z");

	private final CompositingGC decor = new CompositingGC();
	private final CompositingGC ink = new CompositingGC();
	private final CompositingGC live = new CompositingGC();
	private final CompositingText hintText = new CompositingText();
	private final List<SignatureStroke> strokes = new ArrayList<>();
	/** The points of the stroke being drawn, null when the pen is up. */
	private List<SignaturePoint> drawing = null;
	private Float penWidth = null;
	private Color penColor = null;
	private boolean smoothing = true;
	private boolean variableWidth = false;
	private boolean baseline = true;
	private String hint = null;
	/** Bumped by every change of the strokes or of a setting: the ink is built again. */
	private long version = 0;
	private long[] inkKey = null;

	/** An empty pad. */
	public SignaturePad() {
		setFocusable(true);
		setTabStop(true);
		setMaxClickCount(1);
	}

	/**
	 * Create an empty pad.
	 * @return a new pad
	 */
	public static SignaturePad create() {
		return new SignaturePad();
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the width of the pen, in logical pixels: the one set, else the theme's */
	public float getPenWidth() {
		return this.penWidth != null ? this.penWidth : getStyle().number("pen-width", getStyleState(), 2.5f);
	}

	/**
	 * Set the width of the pen.
	 * @param width logical pixels; 0 or less gives the width of the theme back
	 */
	public void setPenWidth(final float width) {
		this.penWidth = width > 0.0f ? width : null;
		changed();
	}

	/** @return the color of the pen: the one set, else the theme's */
	public Color getPenColor() {
		return this.penColor != null ? this.penColor : getStyle().color("pen-color", getStyleState(), Color.BLACK);
	}

	/**
	 * Set the color of the pen.
	 * @param color the color; null gives the color of the theme back
	 */
	public void setPenColor(final Color color) {
		this.penColor = color;
		changed();
	}

	/** @return whether the strokes are drawn as curves (the default), not as straight segments */
	public boolean isSmoothing() {
		return this.smoothing;
	}

	/**
	 * Smooth the strokes (a Catmull-Rom curve through the points) or draw them as segments.
	 * @param smoothing true for curves
	 */
	public void setSmoothing(final boolean smoothing) {
		this.smoothing = smoothing;
		changed();
	}

	/** @return whether the pen is thinner where it goes fast */
	public boolean isVariableWidth() {
		return this.variableWidth;
	}

	/**
	 * Make the width follow the speed of the pen: up to 1.5 times the width where it is slow, down to 0.4 where it is
	 * fast. The speed comes from the time of the points: a stroke given by {@link #setStrokes} with all times at 0
	 * keeps its width.
	 * @param variableWidth true for a width that varies
	 */
	public void setVariableWidth(final boolean variableWidth) {
		this.variableWidth = variableWidth;
		changed();
	}

	/** @return whether the baseline is drawn */
	public boolean isBaseline() {
		return this.baseline;
	}

	/**
	 * Show or hide the baseline (the line to sign on, in the lower part of the pad).
	 * @param baseline true to draw it
	 */
	public void setBaseline(final boolean baseline) {
		this.baseline = baseline;
		changed();
	}

	/** @return the hint shown while nothing is drawn: the one set, else "Sign here" in the language of the application */
	public String getHint() {
		return this.hint != null ? this.hint : ETranslate.tr("ewol.signaturepad.hint");
	}

	/**
	 * Set the hint shown while nothing is drawn.
	 * @param hint the text (an empty text for none); null gives the translated "Sign here" back
	 */
	public void setHint(final String hint) {
		this.hint = hint;
		changed();
	}

	private void changed() {
		this.version++;
		requestRedraw();
	}

	// ========================================================================
	// Strokes
	// ========================================================================

	/** @return whether nothing is drawn (a stroke being drawn counts) */
	public boolean isEmpty() {
		return this.strokes.isEmpty() && this.drawing == null;
	}

	/** @return the strokes done, a read-only view */
	public List<SignatureStroke> getStrokes() {
		return Collections.unmodifiableList(this.strokes);
	}

	/**
	 * Draw these strokes instead of the current ones, a stroke being drawn is dropped. It emits nothing.
	 * @param strokes the strokes (null: none)
	 */
	public void setStrokes(final List<SignatureStroke> strokes) {
		cancelDrawing();
		this.strokes.clear();
		if (strokes != null) {
			this.strokes.addAll(strokes);
		}
		changed();
	}

	/** Remove every stroke, and the stroke being drawn. It emits nothing ({@link #CLEAR} is the user's). */
	public void clear() {
		cancelDrawing();
		this.strokes.clear();
		changed();
	}

	/**
	 * Remove the last stroke. It emits nothing ({@link #UNDO} is the user's).
	 * @return whether there was a stroke to remove
	 */
	public boolean undo() {
		if (this.strokes.isEmpty()) {
			return false;
		}
		this.strokes.remove(this.strokes.size() - 1);
		changed();
		return true;
	}

	private void cancelDrawing() {
		if (this.drawing != null) {
			this.drawing = null;
			unGrabEvents();
			requestRedraw();
		}
	}

	@Override
	public void setDisabled(final boolean disabled) {
		if (disabled) {
			cancelDrawing();
		}
		super.setDisabled(disabled);
	}

	@Override
	protected void onDispose() {
		cancelDrawing();
		super.onDispose();
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		if (this.drawing != null && isDisabled()) {
			// a widget around the pad was disabled during the stroke: the grab does not outlive the input
			cancelDrawing();
		}
		return super.systemEventInput(event);
	}

	// ========================================================================
	// The curve
	// ========================================================================

	/**
	 * The curve of a stroke: the samples (x, y, width) every few pixels along the smoothed line.
	 * @param points the points of the stroke
	 * @param pen the width of the pen
	 * @param smooth whether to draw a curve through the points
	 * @param variable whether the width follows the speed
	 * @return the samples, in logical pixels
	 */
	private static List<float[]> samples(final List<SignaturePoint> points, final float pen, final boolean smooth,
			final boolean variable) {
		final int count = points.size();
		final List<float[]> out = new ArrayList<>();
		if (count == 0) {
			return out;
		}
		final float[] widths = new float[count];
		float previous = pen;
		for (int iii = 0; iii < count; iii++) {
			float target = pen;
			if (variable && iii > 0) {
				final SignaturePoint from = points.get(iii - 1);
				final SignaturePoint to = points.get(iii);
				final long elapsed = to.time() - from.time();
				if (elapsed > 0) {
					final float speed = (float) Math.hypot(to.x() - from.x(), to.y() - from.y()) / elapsed;
					target = pen * Math.max(0.4f, Math.min(1.5f, 1.5f / (float) Math.sqrt(1.0f + speed)));
				} else {
					target = previous;
				}
			}
			widths[iii] = iii == 0 ? pen : previous * 0.6f + target * 0.4f;
			previous = widths[iii];
		}
		if (!smooth || count < 3) {
			for (int iii = 0; iii < count; iii++) {
				out.add(new float[] { points.get(iii).x(), points.get(iii).y(), widths[iii] });
			}
			return out;
		}
		for (int iii = 0; iii < count - 1; iii++) {
			final SignaturePoint p0 = points.get(Math.max(0, iii - 1));
			final SignaturePoint p1 = points.get(iii);
			final SignaturePoint p2 = points.get(iii + 1);
			final SignaturePoint p3 = points.get(Math.min(count - 1, iii + 2));
			for (int step = 0; step < SUBDIVISIONS; step++) {
				final float t = (float) step / SUBDIVISIONS;
				final float t2 = t * t;
				final float t3 = t2 * t;
				final float x = 0.5f * (2.0f * p1.x() + (p2.x() - p0.x()) * t
						+ (2.0f * p0.x() - 5.0f * p1.x() + 4.0f * p2.x() - p3.x()) * t2
						+ (3.0f * p1.x() - p0.x() - 3.0f * p2.x() + p3.x()) * t3);
				final float y = 0.5f * (2.0f * p1.y() + (p2.y() - p0.y()) * t
						+ (2.0f * p0.y() - 5.0f * p1.y() + 4.0f * p2.y() - p3.y()) * t2
						+ (3.0f * p1.y() - p0.y() - 3.0f * p2.y() + p3.y()) * t3);
				out.add(new float[] { x, y, widths[iii] + (widths[iii + 1] - widths[iii]) * t });
			}
		}
		out.add(new float[] { points.get(count - 1).x(), points.get(count - 1).y(), widths[count - 1] });
		return out;
	}

	/**
	 * The two edges of the line along its samples: for each, the point on one side and the point on the other, half
	 * the width away along the normal of the curve.
	 * @param samples the samples
	 * @return for each sample (xa, ya, xb, yb)
	 */
	private static float[][] edges(final List<float[]> samples) {
		final int count = samples.size();
		final float[][] out = new float[count][];
		float normalX = 0.0f;
		float normalY = 1.0f;
		for (int iii = 0; iii < count; iii++) {
			final float[] before = samples.get(Math.max(0, iii - 1));
			final float[] after = samples.get(Math.min(count - 1, iii + 1));
			final float dx = after[0] - before[0];
			final float dy = after[1] - before[1];
			final float length = (float) Math.hypot(dx, dy);
			if (length > 1e-4f) {
				normalX = -dy / length;
				normalY = dx / length;
			}
			final float[] sample = samples.get(iii);
			final float half = sample[2] * 0.5f;
			out[iii] = new float[] { sample[0] + normalX * half, sample[1] + normalY * half, sample[0] - normalX * half,
					sample[1] - normalY * half };
		}
		return out;
	}

	// ========================================================================
	// Result
	// ========================================================================

	/** The strokes with the one being drawn. */
	private List<List<SignaturePoint>> allStrokes() {
		final List<List<SignaturePoint>> all = new ArrayList<>();
		for (final SignatureStroke stroke : this.strokes) {
			all.add(stroke.points());
		}
		if (this.drawing != null) {
			all.add(this.drawing);
		}
		return all;
	}

	/**
	 * The pad drawn on a transparent image: the ink alone, without the background, the baseline nor the hint, as big
	 * as the area of the pad inside its border times the scale.
	 * @param scale the pixels of the image for a logical pixel of the pad (2 for a double size image)
	 * @return the image (ARGB)
	 */
	public BufferedImage toImage(final float scale) {
		final Geometry area = geometry();
		final float unit = px(1.0f);
		final int width = Math.max(1, Math.round(area.width / unit * scale));
		final int height = Math.max(1, Math.round(area.height / unit * scale));
		return render(width, height, 0.0f, 0.0f, scale);
	}

	/**
	 * Only the ink on a transparent image: as big as the strokes and the margin around them, tight on the signature.
	 * @param scale the pixels of the image for a logical pixel of the pad
	 * @param margin the empty room around the ink, in logical pixels
	 * @return the image (ARGB), null when nothing is drawn
	 */
	public BufferedImage toInkImage(final float scale, final float margin) {
		float minX = Float.MAX_VALUE;
		float minY = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		final float pen = getPenWidth();
		for (final List<SignaturePoint> stroke : allStrokes()) {
			for (final float[] sample : samples(stroke, pen, this.smoothing, this.variableWidth)) {
				final float half = sample[2] * 0.5f;
				minX = Math.min(minX, sample[0] - half);
				minY = Math.min(minY, sample[1] - half);
				maxX = Math.max(maxX, sample[0] + half);
				maxY = Math.max(maxY, sample[1] + half);
			}
		}
		if (minX > maxX) {
			return null;
		}
		final float room = Math.max(0.0f, margin);
		final int width = Math.max(1, (int) Math.ceil((maxX - minX + 2.0f * room) * scale));
		final int height = Math.max(1, (int) Math.ceil((maxY - minY + 2.0f * room) * scale));
		return render(width, height, minX - room, minY - room, scale);
	}

	private BufferedImage render(final int width, final int height, final float originX, final float originY,
			final float scale) {
		final BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = out.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			final Color color = getPenColor();
			graphics.setColor(AwtColor.of(color.r(), color.g(), color.b(), color.a()));
			final float pen = getPenWidth();
			for (final List<SignaturePoint> stroke : allStrokes()) {
				final List<float[]> line = samples(stroke, pen, this.smoothing, this.variableWidth);
				if (line.isEmpty()) {
					continue;
				}
				final float[][] edges = edges(line);
				if (line.size() > 1) {
					final Path2D.Float outline = new Path2D.Float(Path2D.WIND_NON_ZERO);
					outline.moveTo((edges[0][0] - originX) * scale, (edges[0][1] - originY) * scale);
					for (int iii = 1; iii < edges.length; iii++) {
						outline.lineTo((edges[iii][0] - originX) * scale, (edges[iii][1] - originY) * scale);
					}
					for (int iii = edges.length - 1; iii >= 0; iii--) {
						outline.lineTo((edges[iii][2] - originX) * scale, (edges[iii][3] - originY) * scale);
					}
					outline.closePath();
					graphics.fill(outline);
				}
				for (final float[] end : List.of(line.get(0), line.get(line.size() - 1))) {
					final float radius = end[2] * 0.5f * scale;
					graphics.fill(new Ellipse2D.Float((end[0] - originX) * scale - radius, (end[1] - originY) * scale - radius,
							radius * 2.0f, radius * 2.0f));
				}
			}
		} finally {
			graphics.dispose();
		}
		return out;
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	/** The drawing area: inside the margins and the border (widget coordinates; the y axis goes up). */
	private record Geometry(float left, float bottom, float width, float height) {
		float top() {
			return this.bottom + this.height;
		}
	}

	private Geometry geometry() {
		final Insets margin = getMarginPx();
		final Insets inside = getBorderInsideAggregation();
		final float left = margin.getOrigin().x() + inside.getOrigin().x();
		final float bottom = margin.getOrigin().y() + inside.getOrigin().y();
		final float right = Math.max(left, this.size.x() - margin.getEnd().x() - inside.getEnd().x());
		final float top = Math.max(bottom, this.size.y() - margin.getEnd().y() - inside.getEnd().y());
		return new Geometry(left, bottom, right - left, top - bottom);
	}

	@Override
	protected void measure() {
		final Style style = getStyle();
		final int state = getStyleState();
		measure(new Vector2f(px(style.number("min-width", state, 240.0f)), px(style.number("min-height", state, 120.0f))));
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onThemeChange() {
		super.onThemeChange();
		this.version++;
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.decor.draw(true);
		this.ink.draw(true);
		this.live.draw(true);
		this.hintText.draw(true);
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
		final Style style = getStyle();
		final int state = getStyleState();
		final Geometry area = geometry();
		final float pen = getPenWidth();
		final Color color = getPenColor();
		// the background
		this.decor.clear();
		this.hintText.clear();
		final float unit = Math.max(1.0f, px(1.0f));
		final float baseY = area.bottom() + area.height() * Math.max(0.0f, Math.min(1.0f, style.number("baseline-position", state, 0.3f)));
		if (this.baseline) {
			final float inset = px(style.number("baseline-inset", state, 12.0f));
			final float thickness = Math.max(unit, px(style.number("baseline-width", state, 1.0f)));
			fillRect(this.decor, style.color("baseline-color", state, Color.GRAY), area.left() + inset, baseY - thickness * 0.5f,
					area.left() + area.width() - inset, baseY + thickness * 0.5f);
		}
		if (isEmpty()) {
			this.hintText.setFontSize(Math.max(0, Math.round(style.number("font-size", state, 14.0f))));
			final String text = getHint();
			if (!text.isEmpty()) {
				final Vector2f measured = this.hintText.calculateSize(text);
				this.hintText.setColor(style.color("hint-color", state, Color.GRAY));
				this.hintText.setPos(new Vector2f(area.left() + (area.width() - measured.x()) * 0.5f,
						baseY + px(style.number("hint-gap", state, 8.0f))));
				this.hintText.print(text);
			}
		}
		this.decor.flush();
		this.hintText.flush();
		// the strokes done: built again only when they, the settings, the theme or the size changed
		final long[] key = { this.version, ThemeManager.generation(), Float.floatToIntBits(this.size.x()),
				Float.floatToIntBits(this.size.y()), state, Float.floatToIntBits(area.left()), Float.floatToIntBits(area.top()),
				Float.floatToIntBits(px(1.0f)) };
		if (!Arrays.equals(key, this.inkKey)) {
			this.inkKey = key;
			this.ink.clear();
			for (final SignatureStroke stroke : this.strokes) {
				buildStroke(this.ink, samples(stroke.points(), pen, this.smoothing, this.variableWidth), color, area);
			}
			this.ink.flush();
		}
		this.live.clear();
		if (this.drawing != null) {
			buildStroke(this.live, samples(this.drawing, pen, this.smoothing, this.variableWidth), color, area);
		}
		this.live.flush();
	}

	private static void fillRect(final CompositingGC target, final Color color, final float xa, final float ya, final float xb,
			final float yb) {
		if (xb <= xa || yb <= ya) {
			return;
		}
		target.setColor(color);
		target.setPos(xa, ya);
		target.rectangle(new Vector2f(xb, yb));
	}

	/** A filled disc: circle() fills with the background color and draws no border at thickness 0. */
	private static void disc(final CompositingGC target, final Color color, final float x, final float y, final float radius) {
		target.setThickness(0.0f);
		target.setColorBg(color);
		target.setColor(color);
		target.setPos(x, y);
		target.circle(radius);
	}

	/** The line of a stroke: a strip of quads along the curve, a disc at each end. */
	private void buildStroke(final CompositingGC target, final List<float[]> line, final Color color, final Geometry area) {
		if (line.isEmpty()) {
			return;
		}
		final float[][] edges = edges(line);
		final float unit = px(1.0f);
		final float left = area.left();
		final float top = area.top();
		for (int iii = 0; iii + 1 < edges.length; iii++) {
			final float[] a = edges[iii];
			final float[] b = edges[iii + 1];
			target.gradientQuad(new Vector2f(left + a[0] * unit, top - a[1] * unit), color,
					new Vector2f(left + b[0] * unit, top - b[1] * unit), color,
					new Vector2f(left + b[2] * unit, top - b[3] * unit), color,
					new Vector2f(left + a[2] * unit, top - a[3] * unit), color);
		}
		for (final float[] end : line.size() == 1 ? List.of(line.get(0)) : List.of(line.get(0), line.get(line.size() - 1))) {
			disc(target, color, left + end[0] * unit, top - end[1] * unit, end[2] * 0.5f * unit);
		}
	}

	// ========================================================================
	// Input
	// ========================================================================

	/** Where the pointer is on the pad, in logical pixels from the top left of the drawing area (kept inside it). */
	private SignaturePoint pointAt(final Vector2f local) {
		final Geometry area = geometry();
		// the unit of buildStroke() and toImage() too: the ink is under the pointer at any scale of the interface
		final float unit = px(1.0f);
		final float x = Math.max(0.0f, Math.min(area.width() / unit, (local.x() - area.left()) / unit));
		final float y = Math.max(0.0f, Math.min(area.height() / unit, (area.top() - local.y()) / unit));
		return new SignaturePoint(x, y, System.nanoTime() / 1_000_000L);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (isDisabled()) {
			// the grab goes with the input
			cancelDrawing();
			return false;
		}
		final KeyStatus status = event.status();
		if (this.drawing != null) {
			if (event.inputId() == 1 && status == KeyStatus.move) {
				extend(pointAt(relativePosition(event.pos())));
				return true;
			}
			if (event.inputId() == 1 && (status == KeyStatus.up || status == KeyStatus.upAfter)) {
				extend(pointAt(relativePosition(event.pos())));
				finish();
				return true;
			}
			if (status == KeyStatus.abort) {
				finish();
			}
			return false;
		}
		if (status == KeyStatus.down && event.inputId() == 1) {
			requestFocus(FocusCause.POINTER);
			this.drawing = new ArrayList<>();
			this.drawing.add(pointAt(relativePosition(event.pos())));
			grabEvents();
			requestRedraw();
			return true;
		}
		return status == KeyStatus.up || status == KeyStatus.pressSingle && isInside(relativePosition(event.pos()));
	}

	/** A point of the stroke: kept when it is far enough from the one before. */
	private void extend(final SignaturePoint point) {
		final SignaturePoint last = this.drawing.get(this.drawing.size() - 1);
		if (Math.hypot(point.x() - last.x(), point.y() - last.y()) >= MIN_SPACING) {
			this.drawing.add(point);
			requestRedraw();
		}
	}

	/** The pen is up: the points become a stroke. */
	private void finish() {
		final SignatureStroke stroke = new SignatureStroke(this.drawing);
		this.drawing = null;
		unGrabEvents();
		this.strokes.add(stroke);
		changed();
		emit(STROKE_END, stroke);
	}

	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		if (UNDO_KEY.matches(special, unicodeValue, kbMove)) {
			return !this.strokes.isEmpty();
		}
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		return kbMove == KeyKeyboard.CHARACTER && unicodeValue != null && (unicodeValue == 0x7F || unicodeValue == 0x08);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (isDisabled() || event.status() != KeyStatus.down || this.drawing != null) {
			return false;
		}
		if (UNDO_KEY.matches(event.specialKey(), event.getChar(), event.type())) {
			if (this.strokes.isEmpty()) {
				// nothing to undo: the key is not claimed, it goes on to whoever wants it
				return false;
			}
			final SignatureStroke removed = this.strokes.remove(this.strokes.size() - 1);
			changed();
			emit(UNDO, removed);
			return true;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null
				&& (event.getChar() == 0x7F || event.getChar() == 0x08)) {
			if (!this.strokes.isEmpty()) {
				this.strokes.clear();
				changed();
				emit(CLEAR);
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
		if (this.drawing != null) {
			finish();
		}
		requestRedraw();
	}

	// ========================================================================
	// Fluent API
	// ========================================================================

	/**
	 * Fluent {@link #setPenWidth(float)}.
	 * @param width logical pixels
	 * @return this pad
	 */
	public SignaturePad penWidth(final float width) {
		setPenWidth(width);
		return this;
	}

	/**
	 * Fluent {@link #setPenColor(Color)}.
	 * @param color the color of the pen
	 * @return this pad
	 */
	public SignaturePad penColor(final Color color) {
		setPenColor(color);
		return this;
	}

	/**
	 * Fluent {@link #setSmoothing(boolean)}.
	 * @param smoothing true for curves
	 * @return this pad
	 */
	public SignaturePad smoothing(final boolean smoothing) {
		setSmoothing(smoothing);
		return this;
	}

	/**
	 * Fluent {@link #setVariableWidth(boolean)}.
	 * @param variableWidth true for a width that follows the speed
	 * @return this pad
	 */
	public SignaturePad variableWidth(final boolean variableWidth) {
		setVariableWidth(variableWidth);
		return this;
	}

	/**
	 * Fluent {@link #setBaseline(boolean)}.
	 * @param baseline true to draw the baseline
	 * @return this pad
	 */
	public SignaturePad baseline(final boolean baseline) {
		setBaseline(baseline);
		return this;
	}

	/**
	 * Fluent {@link #setHint(String)}.
	 * @param hint the text shown while nothing is drawn
	 * @return this pad
	 */
	public SignaturePad hint(final String hint) {
		setHint(hint);
		return this;
	}

	/**
	 * Add a listener of {@link #STROKE_END}, called when the user lifts the pen, with the stroke.
	 * @param listener the listener
	 * @return this pad
	 */
	public SignaturePad onStrokeEnd(final Consumer<SignatureStroke> listener) {
		subscribe(STROKE_END, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #UNDO}, called when the user removes the last stroke, with it.
	 * @param listener the listener
	 * @return this pad
	 */
	public SignaturePad onUndo(final Consumer<SignatureStroke> listener) {
		subscribe(UNDO, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #CLEAR}, called when the user clears the pad.
	 * @param listener the listener
	 * @return this pad
	 */
	public SignaturePad onClear(final Runnable listener) {
		subscribe(CLEAR, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public SignaturePad borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public SignaturePad borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public SignaturePad background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public SignaturePad transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public SignaturePad border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public SignaturePad cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public SignaturePad padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public SignaturePad padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public SignaturePad padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public SignaturePad margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public SignaturePad margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public SignaturePad margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public SignaturePad onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SignaturePad onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SignaturePad id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public SignaturePad tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SignaturePad tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SignaturePad shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SignaturePad visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SignaturePad grow() {
		super.grow();
		return this;
	}

	@Override
	public SignaturePad grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SignaturePad stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SignaturePad stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SignaturePad align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SignaturePad minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SignaturePad minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SignaturePad minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SignaturePad maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SignaturePad maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SignaturePad maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SignaturePad width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SignaturePad height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SignaturePad widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SignaturePad heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SignaturePad clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SignaturePad clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SignaturePad focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SignaturePad tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SignaturePad style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SignaturePad disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public SignaturePad cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
