package org.atriasoft.ewol.widget.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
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
 * A chart: bars, lines, or both on the same axes, drawn from a {@link ChartModel}.
 * <pre>{@code
 * final ChartModel model = ChartModel.of("Jan", "Feb", "Mar", "Apr")
 *         .add(ChartSeries.of("North", 12, 18, 9, 24))
 *         .add(ChartSeries.of("South", 7, 11, -4, 15));
 * Chart.create(model).type(ChartType.BAR).stacked(true).yTitle("k€")
 *         .onSelect(index -> open(model.getCategory(index)));
 * Chart.create(model).type(ChartType.LINE).showPoints(true).area(true).smooth(true);
 * }</pre>
 *
 * <p><b>Axes.</b> The x axis is the categories of the model, or numeric when its series are made of points (x, y); the
 * y axis is numeric. Its limits follow the data, widened to "nice" ticks (steps of 1, 2 or 5 times a power of ten),
 * unless the application fixes one or both ({@link #setYRange(Double, Double)}); bars always start at zero, and
 * negative values go below the zero line. {@link #setYTicks(int)} sets the number of intervals wanted,
 * {@link #setYFormat(DoubleFunction)} the labels, {@link #setYTitle(String)} a title (above the axis).</p>
 *
 * <p><b>Bars</b> of the series are side by side in each category, or {@link #setStacked(boolean) stacked} (the positive
 * values upward from zero, the negative ones downward). <b>Lines</b> join the values; {@link #setShowPoints(boolean)
 * points}, the {@link #setArea(boolean) area} under them and a {@link #setSmooth(boolean) smooth curve} are options. A
 * series can be drawn as the other kind ({@link ChartSeries#setKind(ChartType)}): a mixed chart. A long series is
 * drawn by its first, last, lowest and highest point of each column of pixels: 2000 points cost what the width
 * costs.</p>
 *
 * <p><b>Legend</b> (top, bottom, right or none): a click on a series shows or hides it ({@link #SERIES_TOGGLE}); a
 * hidden series is greyed there. <b>Crosshair</b>: a vertical line follows the pointer, snapped to the nearest
 * category (or x), with a box giving the value of each visible series there; the bars under it are highlighted. The
 * chart is a tab stop: Left and Right move the crosshair point by point, Home and End go to the first and the last
 * one, Enter selects it.</p>
 *
 * <p>Events, for the user only ({@link #setPoint(int)} and the setters never emit): {@link #SERIES_TOGGLE}
 * ({@link #onSeriesToggle}), {@link #POINT_AT} ({@link #onPointAt}: the index under the crosshair, -1 when it leaves),
 * {@link #SELECT} ({@link #onSelect}: a click in the plot, or Enter). Without data the chart shows a message
 * ({@link #setEmptyText(String)}). The colors (the eight of the series, the axes, the grid, the crosshair and its box)
 * and the sizes are the theme's: the {@code Chart} style.</p>
 */
public final class Chart extends AbstractBox {
	/** The user showed or hid a series with a click on its legend item: the series (its new state is visible on it). */
	public static final WidgetEvent<ChartSeries> SERIES_TOGGLE = WidgetEvent.of(Chart.class, "SERIES_TOGGLE");
	/** The user moved the crosshair (pointer or keys): the index of the category (or of the x), -1 when it leaves. */
	public static final WidgetEvent<Integer> POINT_AT = WidgetEvent.of(Chart.class, "POINT_AT");
	/** The user clicked the plot (or pressed Enter): the index of the category (or of the x) under the crosshair. */
	public static final WidgetEvent<Integer> SELECT = WidgetEvent.of(Chart.class, "SELECT");

	/** The number of colors of the series the theme has: {@code series-0} to {@code series-7}, used in turn. */
	private static final int PALETTE_SIZE = 8;
	/** The text whose height is the height of a line. */
	private static final String LINE_TEXT = "Ag";
	/** Points and joints are drawn up to this number of points of a series (beyond, they would be a blur). */
	private static final int MAX_MARKED = 200;
	/** The slack, in pixels, of a point on the edge of the plot (the rounding of the float): it is inside. */
	private static final float EDGE_TOLERANCE = 1e-3f;

	/** The geometry of the chart for a size, a state and a version of the data: kept until one of them changes. */
	private static final class Frame {
		float width;
		float height;
		int state;
		long generation;
		/** The theme and the texts (language, paths) the frame was built for: a change of either builds it again. */
		long themeGeneration;
		int textsRevision;
		boolean empty;
		boolean numeric;
		float left;
		float bottom;
		float right;
		float top;
		/** The plot. */
		float x0;
		float y0;
		float x1;
		float y1;
		float lineHeight;
		float gap;
		/** The x of the left and right edges of the plot. */
		double xLo;
		double xHi;
		/** The x the crosshair snaps to: the categories (0..n-1) or every distinct x of the points. */
		double[] slots = new double[0];
		ChartScale.Ticks yTicks;
		ChartScale.Ticks xTicks;
		/** Per series: x, y, width, height of its legend item; null without legend. */
		float[][] legend = new float[0][];
		float yLabelWidth;
		float xTitleY;
		float yTitleY;
		/** The value the bars and areas start from: zero, within the axis. */
		double base;

		float px(final double x) {
			if (this.xHi <= this.xLo) {
				return (this.x0 + this.x1) * 0.5f;
			}
			return (float) (this.x0 + (x - this.xLo) / (this.xHi - this.xLo) * (this.x1 - this.x0));
		}

		float py(final double y) {
			final double low = this.yTicks.min();
			final double high = this.yTicks.max();
			if (!(high > low)) {
				return (this.y0 + this.y1) * 0.5f;
			}
			final double clamped = Math.max(low, Math.min(high, y));
			return (float) (this.y0 + (clamped - low) / (high - low) * (this.y1 - this.y0));
		}
	}

	/** One line of the crosshair box. */
	private record Entry(String name, String value, Color color) {}

	private final CompositingGC plot = new CompositingGC();
	private final CompositingText labels = new CompositingText();
	private final CompositingGC overlay = new CompositingGC();
	private final CompositingText overlayText = new CompositingText();
	/** Listens to the model: the model holds it weakly (it forgets it with the chart), the chart holds it here. */
	private final Runnable modelListener;
	private ChartModel model;
	private ChartType type = ChartType.BAR;
	private boolean stacked = false;
	private boolean showPoints = false;
	private boolean area = false;
	private boolean smooth = false;
	private LegendPosition legend = LegendPosition.TOP;
	private Double yMin = null;
	private Double yMax = null;
	private int yTicks = 5;
	private DoubleFunction<String> yFormat = null;
	private String yTitle = "";
	private Double xMin = null;
	private Double xMax = null;
	private int xTicks = 6;
	private DoubleFunction<String> xFormat = null;
	private String xTitle = "";
	private String emptyText = null;
	/** The index under the crosshair, -1 for none. */
	private int point = -1;
	/** Bumped by every change of the data or of the settings: the frame and the plot are built again. */
	private long generation = 0;
	private Frame frame = null;
	/** The frame the plot was built for, and whether the plot is up to date (not growing). */
	private Frame plotFrame = null;
	private boolean plotValid = false;
	/** The rectangles of the bars (x0, y0, x1, y1) of each slot, for the highlight. */
	private List<List<float[]>> barRects = new ArrayList<>();
	/** The shape of the data at the last change (series, visibility, kinds): a new shape grows in. */
	private long shape = Long.MIN_VALUE;
	/** The start of the growth (animation time), -1 for none; pending: it starts at the next frame. */
	private long growStart = -1;
	private boolean growPending = false;

	/** An empty chart of bars. */
	public Chart() {
		this.modelListener = this::dataChanged;
		setFocusable(true);
		setTabStop(true);
		setMaxClickCount(1);
		setModel(new ChartModel());
	}

	/**
	 * Create an empty chart of bars.
	 * @return a new chart
	 */
	public static Chart create() {
		return new Chart();
	}

	/**
	 * Create a chart of bars of a model.
	 * @param model the data
	 * @return a new chart
	 */
	public static Chart create(final ChartModel model) {
		final Chart chart = new Chart();
		chart.setModel(model);
		return chart;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the data */
	public ChartModel getModel() {
		return this.model;
	}

	/**
	 * Show another model; the crosshair leaves.
	 * @param model the data (null: an empty model)
	 */
	public void setModel(final ChartModel model) {
		if (this.model != null) {
			this.model.removeListener(this.modelListener);
		}
		this.model = model == null ? new ChartModel() : model;
		this.model.addListener(this.modelListener);
		this.point = -1;
		dataChanged();
	}

	/** @return the type of the series that set none */
	public ChartType getType() {
		return this.type;
	}

	/**
	 * Draw the series as bars or as lines (a series may set its own kind: a mixed chart).
	 * @param type the type
	 */
	public void setType(final ChartType type) {
		this.type = type == null ? ChartType.BAR : type;
		dataChanged();
	}

	/** @return whether the bars are stacked */
	public boolean isStacked() {
		return this.stacked;
	}

	/**
	 * Stack the bars of a category instead of putting them side by side. On a numeric x axis the bars of the same x
	 * are stacked (the y axis counts the sums).
	 * @param stacked true to stack them
	 */
	public void setStacked(final boolean stacked) {
		this.stacked = stacked;
		dataChanged();
	}

	/** @return whether the lines show their points */
	public boolean isShowPoints() {
		return this.showPoints;
	}

	/**
	 * Mark each value of the lines with a dot (up to 200 points a series).
	 * @param showPoints true to show the points
	 */
	public void setShowPoints(final boolean showPoints) {
		this.showPoints = showPoints;
		settingChanged();
	}

	/** @return whether the area under the lines is filled */
	public boolean isArea() {
		return this.area;
	}

	/**
	 * Fill the area between each line and the zero line, half transparent ({@code area-opacity}).
	 * @param area true to fill it
	 */
	public void setArea(final boolean area) {
		this.area = area;
		settingChanged();
	}

	/** @return whether the lines are smooth curves */
	public boolean isSmooth() {
		return this.smooth;
	}

	/**
	 * Draw the lines as smooth curves through the values (monotone cubic: they never go beyond two neighbour values),
	 * not straight segments.
	 * @param smooth true for curves
	 */
	public void setSmooth(final boolean smooth) {
		this.smooth = smooth;
		settingChanged();
	}

	/** @return where the legend is */
	public LegendPosition getLegend() {
		return this.legend;
	}

	/**
	 * Place the legend, or hide it.
	 * @param legend the position (NONE: no legend)
	 */
	public void setLegend(final LegendPosition legend) {
		this.legend = legend == null ? LegendPosition.NONE : legend;
		settingChanged();
	}

	/**
	 * Fix the limits of the y axis, or let them follow the data.
	 * @param min the bottom of the axis, null to follow the data
	 * @param max the top of the axis, null to follow the data
	 */
	public void setYRange(final Double min, final Double max) {
		this.yMin = min;
		this.yMax = max;
		settingChanged();
	}

	/**
	 * Set the number of intervals wanted between the ticks of the y axis (the nice step may give one more or less).
	 * @param count the intervals, at least 1
	 */
	public void setYTicks(final int count) {
		this.yTicks = Math.max(1, count);
		settingChanged();
	}

	/**
	 * Set the labels of the y axis and of the values in the crosshair box.
	 * @param format the label of a value, null for the default (the decimals of the step)
	 */
	public void setYFormat(final DoubleFunction<String> format) {
		this.yFormat = format;
		settingChanged();
	}

	/** @return the title of the y axis */
	public String getYTitle() {
		return this.yTitle;
	}

	/**
	 * Set the title of the y axis, drawn above it.
	 * @param title the title, empty for none
	 */
	public void setYTitle(final String title) {
		this.yTitle = title == null ? "" : title;
		settingChanged();
	}

	/**
	 * Fix the limits of a numeric x axis, or let them follow the data.
	 * @param min the left of the axis, null to follow the data
	 * @param max the right of the axis, null to follow the data
	 */
	public void setXRange(final Double min, final Double max) {
		this.xMin = min;
		this.xMax = max;
		settingChanged();
	}

	/**
	 * Set the number of intervals wanted between the ticks of a numeric x axis.
	 * @param count the intervals, at least 1
	 */
	public void setXTicks(final int count) {
		this.xTicks = Math.max(1, count);
		settingChanged();
	}

	/**
	 * Set the labels of a numeric x axis (and the title of the crosshair box there).
	 * @param format the label of an x, null for the default
	 */
	public void setXFormat(final DoubleFunction<String> format) {
		this.xFormat = format;
		settingChanged();
	}

	/** @return the title of the x axis */
	public String getXTitle() {
		return this.xTitle;
	}

	/**
	 * Set the title of the x axis, drawn under it.
	 * @param title the title, empty for none
	 */
	public void setXTitle(final String title) {
		this.xTitle = title == null ? "" : title;
		settingChanged();
	}

	/** @return the message shown without data (translated) */
	public String getEmptyText() {
		return this.emptyText == null ? ETranslate.tr("ewol.chart.empty") : this.emptyText;
	}

	/**
	 * Set the message shown when there is no data.
	 * @param text the message, null for the default ("No data to show", translated)
	 */
	public void setEmptyText(final String text) {
		this.emptyText = text;
		settingChanged();
	}

	/** @return the index under the crosshair (a category, or an x of a numeric axis), -1 for none */
	public int getPoint() {
		// a crosshair left past the end of data that shrank is removed by the frame
		currentFrame();
		return this.point;
	}

	/**
	 * Place the crosshair, from the code: {@link #POINT_AT} is not emitted.
	 * @param index the index of a category (or of an x), -1 to remove it
	 */
	public void setPoint(final int index) {
		this.point = Math.max(-1, index);
		requestRedraw();
	}

	/** @return the number of points the crosshair snaps to: the categories, or the distinct x of a numeric axis */
	public int getPointCount() {
		return currentFrame().slots.length;
	}

	/**
	 * Whether the values are growing in from the zero line: a short animation when the shape of the data changes
	 * (series added, removed, shown or hidden, the type or the stacking), only with the animations of the theme on.
	 * @return true while it grows
	 */
	public boolean isGrowing() {
		if (!ThemeManager.isAnimations()) {
			return false;
		}
		if (this.growPending) {
			return true;
		}
		if (this.growStart < 0) {
			return false;
		}
		final float duration = getStyle().number("grow-duration", getStyleState(), 300.0f);
		return (ThemeManager.animationTime() - this.growStart) / 1_000_000.0f < duration;
	}

	/** @return the y axis as drawn: its limits, its step and its ticks */
	public ChartScale.Ticks getYAxis() {
		return currentFrame().yTicks;
	}

	/** @return the numeric x axis as drawn, null for an axis of categories */
	public ChartScale.Ticks getXAxis() {
		return currentFrame().xTicks;
	}

	/**
	 * The lines of the crosshair box: "name: value" for each visible series that has a value under the crosshair.
	 * @return the lines, empty without crosshair
	 */
	public List<String> getCrosshairValues() {
		final List<String> lines = new ArrayList<>();
		final Frame current = currentFrame();
		if (current.empty || this.point < 0 || this.point >= current.slots.length) {
			return lines;
		}
		for (final Entry entry : entries(current, getStyle(), getStyleState())) {
			lines.add(entry.name() + ": " + entry.value());
		}
		return lines;
	}

	/**
	 * Where a point of the plot is, in the coordinates of the window: the x of an index, the middle of the plot.
	 * @param index the index of a category (or of an x)
	 * @return the position, null when the index is out of the chart
	 */
	public Vector2f getPointPosition(final int index) {
		final Frame current = currentFrame();
		if (index < 0 || index >= current.slots.length) {
			return null;
		}
		return getOrigin().add(new Vector2f(current.px(current.slots[index]), (current.y0 + current.y1) * 0.5f));
	}

	/**
	 * Where the legend item of a series is, in the coordinates of the window (its center): what to click.
	 * @param index the rank of the series in the model
	 * @return the position, null without legend or for another index
	 */
	public Vector2f getLegendItemPosition(final int index) {
		final Frame current = currentFrame();
		if (index < 0 || index >= current.legend.length || current.legend[index] == null) {
			return null;
		}
		final float[] item = current.legend[index];
		return getOrigin().add(new Vector2f(item[0] + item[2] * 0.5f, item[1] + item[3] * 0.5f));
	}

	// ========================================================================
	// Changes
	// ========================================================================

	/** The data (or the way it is drawn) changed: everything is built again, a new shape grows in. */
	private void dataChanged() {
		this.generation++;
		this.plotValid = false;
		final long next = shapeOf();
		if (next != this.shape) {
			this.shape = next;
			this.growPending = true;
		}
		// the size of the chart does not depend on its data: no layout
		requestRedraw();
	}

	/** A new theme: the colors, the fonts, the margins and the sizes come from it, everything is built again. */
	@Override
	protected void onThemeChange() {
		super.onThemeChange();
		// the redraw is already under way: no new request
		this.generation++;
		this.plotValid = false;
	}

	/** A setting of the drawing changed: built again, without growth. */
	private void settingChanged() {
		this.generation++;
		this.plotValid = false;
		requestRedraw();
	}

	/** The shape of the data: the type, the stacking, the series, their kinds and visibility (not the values). */
	private long shapeOf() {
		long hash = this.type.ordinal() * 31L + (this.stacked ? 7 : 0);
		if (this.model == null) {
			return hash;
		}
		for (final ChartSeries one : this.model.getSeries()) {
			hash = hash * 131 + (one.isVisible() ? 3 : 5) + (one.getKind() == null ? 0 : one.getKind().ordinal() * 11 + 1);
		}
		return hash;
	}

	/** The growth of the values, from 0 to 1 (1: no growth). */
	private float growth(final Style style, final int state) {
		if (this.growPending) {
			this.growPending = false;
			this.growStart = ThemeManager.isAnimations() ? ThemeManager.animationTime() : -1;
		}
		if (this.growStart < 0) {
			return 1.0f;
		}
		final float duration = style.number("grow-duration", state, 300.0f);
		final float elapsed = (ThemeManager.animationTime() - this.growStart) / 1_000_000.0f;
		if (duration <= 0.0f || elapsed >= duration || !ThemeManager.isAnimations()) {
			this.growStart = -1;
			return 1.0f;
		}
		final float progress = Math.max(0.0f, elapsed / duration);
		final float rest = 1.0f - progress;
		// ease out: fast then slow
		return 1.0f - rest * rest * rest;
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	@Override
	protected void measure() {
		final Style style = getStyle();
		final int state = getStyleState();
		measure(new Vector2f(px(style.number("min-width", state, 200.0f)), px(style.number("min-height", state, 140.0f))));
	}

	private int fontSize(final Style style, final int state) {
		return Math.max(0, Math.round(style.number("font-size", state, 12.0f)));
	}

	private float textWidth(final String text) {
		return this.overlayText.calculateSize(text).x();
	}

	/** The series whose kind is a type (their own, or the chart's). */
	private ChartType kindOf(final ChartSeries series) {
		return series.getKind() == null ? this.type : series.getKind();
	}

	/** The color of a series: its own, else the theme's for its rank. */
	private Color colorOf(final ChartSeries series, final int rank, final Style style, final int state) {
		if (series.getColor() != null) {
			return series.getColor();
		}
		final int slot = rank % PALETTE_SIZE;
		// the colors are the theme's; a theme without them still shows a neutral series
		return style.color("series-" + slot, state, Color.GRAY);
	}

	private String formatY(final double value, final double step) {
		if (this.yFormat != null) {
			return this.yFormat.apply(value);
		}
		return ChartScale.format(value, step);
	}

	private String formatX(final double value, final double step) {
		if (this.xFormat != null) {
			return this.xFormat.apply(value);
		}
		return ChartScale.format(value, step);
	}

	/** The frame for the current size, state and data. */
	private Frame currentFrame() {
		return frame(getStyle(), getStyleState());
	}

	private Frame frame(final Style style, final int state) {
		final Insets margin = getMarginPx();
		final Insets inside = getBorderInsideAggregation();
		final float insetLeft = margin.getOrigin().x() + inside.getOrigin().x();
		final float insetBottom = margin.getOrigin().y() + inside.getOrigin().y();
		final float insetRight = Math.max(insetLeft, this.size.x() - margin.getEnd().x() - inside.getEnd().x());
		final float insetTop = Math.max(insetBottom, this.size.y() - margin.getEnd().y() - inside.getEnd().y());
		final long themeGeneration = ThemeManager.generation();
		final int textsRevision = ETranslate.getRevision();
		final Frame known = this.frame;
		// the insets are in the key: a margin, a padding or a border that changed (with the theme or the UI scale)
		if (known != null && known.width == this.size.x() && known.height == this.size.y() && known.state == state
				&& known.generation == this.generation && known.themeGeneration == themeGeneration
				&& known.textsRevision == textsRevision && known.left == insetLeft && known.bottom == insetBottom
				&& known.right == insetRight && known.top == insetTop) {
			return known;
		}
		this.overlayText.setFontSize(fontSize(style, state));
		final Frame out = new Frame();
		out.width = this.size.x();
		out.height = this.size.y();
		out.state = state;
		out.generation = this.generation;
		out.themeGeneration = themeGeneration;
		out.textsRevision = textsRevision;
		out.left = insetLeft;
		out.bottom = insetBottom;
		out.right = insetRight;
		out.top = insetTop;
		out.lineHeight = this.overlayText.calculateSize(LINE_TEXT).y();
		out.gap = px(style.number("gap", state, 8.0f));
		out.empty = this.model.isEmpty();
		out.numeric = this.model.isNumeric();
		computeData(out);
		if (this.point >= out.slots.length) {
			// the data shrank under the crosshair: it leaves, silently (no event, as for the setters)
			this.point = -1;
		}
		if (out.empty) {
			this.frame = out;
			return out;
		}
		float left = out.left;
		float bottom = out.bottom;
		float right = out.right;
		float top = out.top;
		final float gap = out.gap;
		final float line = out.lineHeight;
		// the legend
		final List<ChartSeries> all = this.model.getSeries();
		out.legend = new float[all.size()][];
		if (this.legend != LegendPosition.NONE && !all.isEmpty()) {
			final float swatch = px(style.number("swatch-size", state, 10.0f));
			final float[] widths = new float[all.size()];
			float widest = 0.0f;
			for (int iii = 0; iii < all.size(); iii++) {
				widths[iii] = swatch + gap * 0.5f + textWidth(all.get(iii).getName());
				widest = Math.max(widest, widths[iii]);
			}
			if (this.legend == LegendPosition.RIGHT) {
				float y = top - line;
				for (int iii = 0; iii < all.size(); iii++) {
					out.legend[iii] = new float[] { right - widest, y, widths[iii], line };
					y -= line + gap * 0.25f;
				}
				right -= widest + gap * 1.5f;
			} else {
				// rows of items, each row centered
				final List<int[]> rows = new ArrayList<>();
				final List<Float> rowWidths = new ArrayList<>();
				int first = 0;
				float rowWidth = 0.0f;
				for (int iii = 0; iii < all.size(); iii++) {
					final float added = (rowWidth > 0.0f ? gap * 1.5f : 0.0f) + widths[iii];
					if (rowWidth > 0.0f && rowWidth + added > right - left) {
						rows.add(new int[] { first, iii });
						rowWidths.add(rowWidth);
						first = iii;
						rowWidth = widths[iii];
					} else {
						rowWidth += added;
					}
				}
				rows.add(new int[] { first, all.size() });
				rowWidths.add(rowWidth);
				final float height = rows.size() * line + (rows.size() - 1) * gap * 0.25f;
				float y = this.legend == LegendPosition.TOP ? top - line : bottom + height - line;
				for (int row = 0; row < rows.size(); row++) {
					float x = (left + right - rowWidths.get(row)) * 0.5f;
					for (int iii = rows.get(row)[0]; iii < rows.get(row)[1]; iii++) {
						out.legend[iii] = new float[] { x, y, widths[iii], line };
						x += widths[iii] + gap * 1.5f;
					}
					y -= line + gap * 0.25f;
				}
				if (this.legend == LegendPosition.TOP) {
					top -= height + gap;
				} else {
					bottom += height + gap;
				}
			}
		}
		if (!this.xTitle.isEmpty()) {
			out.xTitleY = bottom;
			bottom += line + gap * 0.5f;
		}
		if (!this.yTitle.isEmpty()) {
			out.yTitleY = top - line;
			top -= line + gap * 0.5f;
		}
		// the labels of the x axis under the plot, half a label of room above it for the top tick
		bottom += line + gap * 0.5f;
		top -= line * 0.5f;
		float labelWidth = 0.0f;
		for (final double value : out.yTicks.values()) {
			labelWidth = Math.max(labelWidth, textWidth(formatY(value, out.yTicks.step())));
		}
		out.yLabelWidth = labelWidth;
		left += labelWidth + gap * 0.75f;
		if (out.numeric) {
			// the last label of the x axis is centered on the right edge
			right -= line;
		}
		out.x0 = left;
		out.y0 = bottom;
		out.x1 = Math.max(left + 1.0f, right);
		out.y1 = Math.max(bottom + 1.0f, top);
		this.frame = out;
		return out;
	}

	/** The x domain, the slots and the ticks of the axes, from the data. */
	private void computeData(final Frame out) {
		final List<ChartSeries> all = this.model.getSeries();
		final List<ChartSeries> shown = new ArrayList<>();
		for (final ChartSeries one : all) {
			if (one.isVisible()) {
				shown.add(one);
			}
		}
		if (out.numeric) {
			double low = Double.POSITIVE_INFINITY;
			double high = Double.NEGATIVE_INFINITY;
			final TreeSet<Double> xs = new TreeSet<>();
			for (final ChartSeries one : all) {
				for (int iii = 0; iii < one.size(); iii++) {
					final double x = one.getX(iii);
					if (Double.isFinite(x)) {
						xs.add(x);
						if (one.isVisible() || shown.isEmpty()) {
							low = Math.min(low, x);
							high = Math.max(high, x);
						}
					}
				}
			}
			if (low > high) {
				low = 0.0;
				high = 1.0;
			}
			low = this.xMin != null ? this.xMin : low;
			high = this.xMax != null ? this.xMax : high;
			if (high - low < 1e-12) {
				low -= 0.5;
				high += 0.5;
			}
			out.xTicks = ChartScale.fixed(low, high, this.xTicks);
			out.xLo = out.xTicks.min();
			out.xHi = out.xTicks.max();
			final double lo = out.xLo;
			final double hi = out.xHi;
			out.slots = xs.stream().filter(x -> x >= lo - 1e-9 && x <= hi + 1e-9).mapToDouble(Double::doubleValue).toArray();
		} else {
			int count = this.model.getCategories().size();
			for (final ChartSeries one : all) {
				count = Math.max(count, one.size());
			}
			out.xLo = -0.5;
			out.xHi = count - 0.5;
			out.slots = new double[count];
			for (int iii = 0; iii < count; iii++) {
				out.slots[iii] = iii;
			}
		}
		// the y range of the visible series
		double low = Double.POSITIVE_INFINITY;
		double high = Double.NEGATIVE_INFINITY;
		boolean bars = false;
		final int slots = out.slots.length;
		final double[] positive = new double[slots];
		final double[] negative = new double[slots];
		for (final ChartSeries one : shown) {
			final boolean bar = kindOf(one) == ChartType.BAR;
			bars |= bar;
			for (int iii = 0; iii < one.size(); iii++) {
				final double y = one.getY(iii);
				if (!Double.isFinite(y)) {
					continue;
				}
				if (bar && this.stacked) {
					// the bars of a slot add up, on a numeric axis as on categories: the slot of an x is its place in slots
					final int slot = out.numeric ? Arrays.binarySearch(out.slots, one.getX(iii)) : iii;
					if (slot < 0 || slot >= slots) {
						// not drawn (an x out of the axis)
						continue;
					}
					if (y >= 0) {
						positive[slot] += y;
					} else {
						negative[slot] += y;
					}
				} else {
					low = Math.min(low, y);
					high = Math.max(high, y);
				}
			}
		}
		if (bars && this.stacked) {
			for (int iii = 0; iii < slots; iii++) {
				low = Math.min(low, negative[iii]);
				high = Math.max(high, positive[iii]);
			}
		}
		if (bars && low <= high) {
			low = Math.min(low, 0.0);
			high = Math.max(high, 0.0);
		}
		if (low > high) {
			low = 0.0;
			high = 1.0;
		}
		// a limit left free is made from the data on its own side of the fixed one: data all below a fixed minimum
		// still give a top above it (and never swap the ends)
		final double wantedLow = this.yMin != null ? this.yMin : this.yMax != null ? Math.min(low, this.yMax) : low;
		final double wantedHigh = this.yMax != null ? this.yMax : this.yMin != null ? Math.max(high, this.yMin) : high;
		if (this.yMin != null && this.yMax != null) {
			out.yTicks = ChartScale.fixed(wantedLow, wantedHigh, this.yTicks);
		} else {
			final ChartScale.Ticks automatic = ChartScale.auto(wantedLow, wantedHigh, this.yTicks);
			if (this.yMin != null || this.yMax != null) {
				out.yTicks = ChartScale.fixed(this.yMin != null ? this.yMin : automatic.min(),
						this.yMax != null ? this.yMax : automatic.max(), this.yTicks);
			} else {
				out.yTicks = automatic;
			}
		}
		out.base = Math.max(out.yTicks.min(), Math.min(out.yTicks.max(), 0.0));
	}

	/** The slot nearest to an x of the widget, -1 outside the plot. */
	private int slotAt(final Frame current, final float x, final float y) {
		if (current.empty || current.slots.length == 0 || x < current.x0 - 1.0f || x > current.x1 + 1.0f
				|| y < current.y0 - 1.0f || y > current.y1 + 1.0f) {
			return -1;
		}
		final double value = current.xLo + (x - current.x0) / (current.x1 - current.x0) * (current.xHi - current.xLo);
		final int found = Arrays.binarySearch(current.slots, value);
		if (found >= 0) {
			return found;
		}
		final int after = -found - 1;
		if (after <= 0) {
			return 0;
		}
		if (after >= current.slots.length) {
			return current.slots.length - 1;
		}
		return value - current.slots[after - 1] <= current.slots[after] - value ? after - 1 : after;
	}

	/** The legend item under a point of the widget, -1 for none. */
	private int legendAt(final Frame current, final float x, final float y) {
		for (int iii = 0; iii < current.legend.length; iii++) {
			final float[] item = current.legend[iii];
			if (item != null && x >= item[0] - 2 && x <= item[0] + item[2] + 2 && y >= item[1] - 2 && y <= item[1] + item[3] + 2) {
				return iii;
			}
		}
		return -1;
	}

	/** The y of a series at an x: its value there, interpolated between its points; NaN outside it. */
	private static double valueAt(final ChartSeries series, final double x, final boolean numeric) {
		if (!numeric) {
			final int index = (int) Math.round(x);
			return series.getY(index);
		}
		final int count = series.size();
		if (count == 0 || x < series.getX(0) - 1e-9 || x > series.getX(count - 1) + 1e-9) {
			return Double.NaN;
		}
		int low = 0;
		int high = count - 1;
		while (high - low > 1) {
			final int middle = (low + high) >>> 1;
			if (series.getX(middle) <= x) {
				low = middle;
			} else {
				high = middle;
			}
		}
		final double xa = series.getX(low);
		final double xb = series.getX(high);
		if (Math.abs(x - xa) < 1e-9 || xb <= xa) {
			return series.getY(low);
		}
		if (Math.abs(x - xb) < 1e-9) {
			return series.getY(high);
		}
		final double ratio = (x - xa) / (xb - xa);
		return series.getY(low) + (series.getY(high) - series.getY(low)) * ratio;
	}

	/** The lines of the crosshair box at the current point. */
	private List<Entry> entries(final Frame current, final Style style, final int state) {
		final List<Entry> out = new ArrayList<>();
		final double x = current.slots[this.point];
		final List<ChartSeries> all = this.model.getSeries();
		for (int iii = 0; iii < all.size(); iii++) {
			final ChartSeries one = all.get(iii);
			if (!one.isVisible()) {
				continue;
			}
			final double value = valueAt(one, x, current.numeric);
			if (Double.isFinite(value)) {
				final String label = this.yFormat != null ? this.yFormat.apply(value) : ChartScale.formatValue(value);
				out.add(new Entry(one.getName(), label, colorOf(one, iii, style, state)));
			}
		}
		return out;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onDraw() {
		super.onDraw();
		this.plot.draw(true);
		this.labels.draw(true);
		this.overlay.draw(true);
		this.overlayText.draw(true);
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
		final float growth = growth(style, state);
		final Frame current = frame(style, state);
		if (!this.plotValid || this.plotFrame != current || growth < 1.0f) {
			buildPlot(current, style, state, growth);
			this.plotFrame = current;
			this.plotValid = growth >= 1.0f;
		}
		buildOverlay(current, style, state);
		if (growth < 1.0f) {
			// one more frame of the growth
			requestRedraw();
		}
	}

	private void prepare(final CompositingText text, final Style style, final int state) {
		text.clear();
		text.setFontSize(fontSize(style, state));
	}

	private void fillRect(final CompositingDrawing target, final Color color, final float xa, final float ya, final float xb,
			final float yb) {
		target.setColor(color);
		target.setPos(Math.min(xa, xb), Math.min(ya, yb));
		target.rectangle(new Vector2f(Math.max(xa, xb), Math.max(ya, yb)));
	}

	/** A filled disc: circle() fills with the background color and draws no border at thickness 0. */
	private static void disc(final CompositingDrawing target, final Color color, final float x, final float y, final float radius) {
		target.setThickness(0.0f);
		target.setColorBg(color);
		target.setColor(color);
		target.setPos(x, y);
		target.circle(radius);
	}

	private void print(final CompositingText text, final String value, final Color color, final float x, final float y) {
		text.setColor(color);
		text.setPos(new Vector2f(x, y));
		text.print(value);
	}

	private void buildPlot(final Frame current, final Style style, final int state, final float growth) {
		this.plot.clear();
		prepare(this.labels, style, state);
		this.barRects = new ArrayList<>();
		for (int iii = 0; iii < current.slots.length; iii++) {
			this.barRects.add(new ArrayList<>());
		}
		final Color textColor = style.color("text-color", state, Color.GRAY);
		final Color titleColor = style.color("title-color", state, textColor);
		if (current.empty) {
			final String message = getEmptyText();
			final Vector2f measured = this.labels.calculateSize(message);
			print(this.labels, message, textColor, (current.left + current.right - measured.x()) * 0.5f,
					(current.bottom + current.top - measured.y()) * 0.5f);
			this.plot.flush();
			this.labels.flush();
			return;
		}
		final float one = Math.max(1.0f, px(1.0f));
		final Color grid = style.color("grid-color", state, Color.NONE);
		final Color axis = style.color("axis-color", state, textColor);
		// the grid: a line at each tick of the y axis, and of a numeric x axis
		for (final double value : current.yTicks.values()) {
			final float y = Math.round(current.py(value));
			fillRect(this.plot, grid, current.x0, y, current.x1, y + one);
		}
		if (current.xTicks != null) {
			for (final double value : current.xTicks.values()) {
				final float x = Math.round(current.px(value));
				fillRect(this.plot, grid, x, current.y0, x + one, current.y1);
			}
		}
		drawBars(current, style, state, growth);
		// the axes: the zero line (or the bottom), and the left edge
		final float zero = Math.round(current.py(current.base));
		fillRect(this.plot, axis, current.x0, zero, current.x1, zero + one);
		fillRect(this.plot, axis, current.x0, current.y0, current.x0 + one, current.y1);
		drawLines(current, style, state, growth);
		// the labels of the y axis, right aligned
		for (final double value : current.yTicks.values()) {
			final String label = formatY(value, current.yTicks.step());
			final float width = this.labels.calculateSize(label).x();
			print(this.labels, label, textColor, current.x0 - current.gap * 0.75f - width,
					current.py(value) - current.lineHeight * 0.5f);
		}
		// the labels of the x axis, fewer when they would overlap
		final float labelY = current.y0 - current.gap * 0.5f - current.lineHeight;
		if (current.xTicks != null) {
			for (final double value : current.xTicks.values()) {
				printCentered(current, formatX(value, current.xTicks.step()), textColor, current.px(value), labelY);
			}
		} else if (current.slots.length > 0) {
			// the widest label is among the longest ones: a few of them are measured, not thousands
			int longest = 0;
			for (int iii = 0; iii < current.slots.length; iii++) {
				longest = Math.max(longest, this.model.getCategory(iii).length());
			}
			float widest = 0.0f;
			int measured = 0;
			for (int iii = 0; iii < current.slots.length && measured < 8; iii++) {
				final String label = this.model.getCategory(iii);
				if (label.length() == longest) {
					widest = Math.max(widest, this.labels.calculateSize(label).x());
					measured++;
				}
			}
			final float band = (current.x1 - current.x0) / current.slots.length;
			final int every = niceEvery((int) Math.ceil((widest + current.gap) / Math.max(0.01f, band)));
			// a label is skipped when it would still touch the one before (a longer one than measured)
			float lastRight = Float.NEGATIVE_INFINITY;
			// unnamed categories are numbered from 1: show 5, 10, 15 rather than 1, 6, 11
			final int first = this.model.getCategories().isEmpty() ? every - 1 : 0;
			for (int iii = first; iii < current.slots.length; iii += every) {
				final String label = this.model.getCategory(iii);
				final float width = this.labels.calculateSize(label).x();
				final float left = Math.max(current.left, Math.min(current.right - width, current.px(iii) - width * 0.5f));
				if (left < lastRight + current.gap) {
					continue;
				}
				print(this.labels, label, textColor, left, labelY);
				lastRight = left + width;
			}
		}
		if (!this.yTitle.isEmpty()) {
			print(this.labels, this.yTitle, titleColor, current.left, current.yTitleY);
		}
		if (!this.xTitle.isEmpty()) {
			printCentered(current, this.xTitle, titleColor, (current.x0 + current.x1) * 0.5f, current.xTitleY);
		}
		drawLegend(current, style, state, titleColor);
		this.plot.flush();
		this.labels.flush();
	}

	/** A step between labels of 1, 2, 5, 10, 20, 50... categories, at least the given one. */
	private static int niceEvery(final int atLeast) {
		int scale = 1;
		while (true) {
			for (final int factor : new int[] { 1, 2, 5 }) {
				if (factor * scale >= atLeast) {
					return factor * scale;
				}
			}
			scale *= 10;
		}
	}

	/** A label centered on an x, kept inside the chart. */
	private void printCentered(final Frame current, final String text, final Color color, final float x, final float y) {
		final float width = this.labels.calculateSize(text).x();
		final float left = Math.max(current.left, Math.min(current.right - width, x - width * 0.5f));
		print(this.labels, text, color, left, y);
	}

	private void drawLegend(final Frame current, final Style style, final int state, final Color textColor) {
		final List<ChartSeries> all = this.model.getSeries();
		final Color hidden = style.color("hidden-color", state, Color.GRAY);
		final float swatch = px(style.number("swatch-size", state, 10.0f));
		for (int iii = 0; iii < current.legend.length && iii < all.size(); iii++) {
			final float[] item = current.legend[iii];
			if (item == null) {
				continue;
			}
			final ChartSeries series = all.get(iii);
			final boolean shown = series.isVisible();
			final float swatchY = item[1] + (item[3] - swatch) * 0.5f;
			this.plot.setColor(shown ? colorOf(series, iii, style, state) : hidden);
			this.plot.setPos(item[0], swatchY);
			this.plot.rectangleRadius(new Vector2f(item[0] + swatch, swatchY + swatch), px(2.0f));
			print(this.labels, series.getName(), shown ? textColor : hidden, item[0] + swatch + current.gap * 0.5f, item[1]);
		}
	}

	/** The width of a category (or of the closest two x of a numeric axis) in pixels. */
	private static float band(final Frame current) {
		if (current.slots.length == 0) {
			return 0.0f;
		}
		if (!current.numeric) {
			return (current.x1 - current.x0) / current.slots.length;
		}
		double closest = current.xHi - current.xLo;
		for (int iii = 1; iii < current.slots.length; iii++) {
			closest = Math.min(closest, current.slots[iii] - current.slots[iii - 1]);
		}
		final float width = (float) (closest / (current.xHi - current.xLo) * (current.x1 - current.x0));
		return Math.min(width, (current.x1 - current.x0) / 4.0f);
	}

	private void drawBars(final Frame current, final Style style, final int state, final float growth) {
		final List<ChartSeries> all = this.model.getSeries();
		final List<Integer> ranks = new ArrayList<>();
		for (int iii = 0; iii < all.size(); iii++) {
			if (all.get(iii).isVisible() && kindOf(all.get(iii)) == ChartType.BAR) {
				ranks.add(iii);
			}
		}
		if (ranks.isEmpty()) {
			return;
		}
		final float ratio = Math.max(0.1f, Math.min(1.0f, style.number("bar-width", state, 0.7f)));
		final float group = band(current) * ratio;
		final boolean stack = this.stacked;
		final float width = stack ? group : group / ranks.size();
		final float inner = width > px(6.0f) ? px(1.0f) : 0.0f;
		final double[] positive = new double[current.slots.length];
		final double[] negative = new double[current.slots.length];
		for (int rank = 0; rank < ranks.size(); rank++) {
			final ChartSeries series = all.get(ranks.get(rank));
			final Color color = colorOf(series, ranks.get(rank), style, state);
			for (int iii = 0; iii < series.size(); iii++) {
				final double value = series.getY(iii) * growth;
				if (!Double.isFinite(value)) {
					continue;
				}
				final int slot = current.numeric ? Arrays.binarySearch(current.slots, series.getX(iii)) : iii;
				if (slot < 0 || slot >= current.slots.length) {
					continue;
				}
				final float center = current.px(current.slots[slot]);
				final float left = stack ? center - group * 0.5f : center - group * 0.5f + rank * width;
				final double from;
				final double to;
				if (stack && value >= 0.0) {
					from = positive[slot];
					to = from + value;
					positive[slot] = to;
				} else if (stack) {
					from = negative[slot];
					to = from + value;
					negative[slot] = to;
				} else {
					from = current.base;
					to = value;
				}
				float ya = current.py(from);
				float yb = current.py(to);
				if (Math.abs(yb - ya) < 1.0f && value != 0.0) {
					// a value too small for a pixel still shows
					yb = ya + (value > 0 ? 1.0f : -1.0f);
				}
				final float[] rect = { left + inner, Math.min(ya, yb), left + width - inner, Math.max(ya, yb) };
				fillRect(this.plot, color, rect[0], rect[1], rect[2], rect[3]);
				this.barRects.get(slot).add(rect);
			}
		}
	}

	private void drawLines(final Frame current, final Style style, final int state, final float growth) {
		final List<ChartSeries> all = this.model.getSeries();
		final float lineWidth = px(style.number("line-width", state, 2.0f));
		final float radius = px(style.number("point-radius", state, 3.0f));
		final float opacity = Math.max(0.0f, Math.min(1.0f, style.number("area-opacity", state, 0.18f)));
		final int columns = Math.max(1, Math.round(current.x1 - current.x0));
		final float baseY = current.py(current.base);
		for (int rank = 0; rank < all.size(); rank++) {
			final ChartSeries series = all.get(rank);
			if (!series.isVisible() || kindOf(series) != ChartType.LINE || series.size() == 0) {
				continue;
			}
			final Color color = colorOf(series, rank, style, state);
			final Color fillColor = new Color(color.r(), color.g(), color.b(), color.a() * opacity);
			final double[] xs = new double[series.size()];
			final double[] ys = new double[series.size()];
			for (int iii = 0; iii < xs.length; iii++) {
				xs[iii] = series.getX(iii);
				ys[iii] = current.base + (series.getY(iii) - current.base) * growth;
			}
			final int[] kept = ChartScale.decimate(xs, ys, current.xLo, current.xHi, columns);
			// runs of finite values: a NaN cuts the line
			final List<float[]> run = new ArrayList<>();
			for (int iii = 0; iii <= kept.length; iii++) {
				final boolean finite = iii < kept.length && Double.isFinite(ys[kept[iii]]) && Double.isFinite(xs[kept[iii]]);
				if (finite) {
					run.add(new float[] { current.px(xs[kept[iii]]), current.py(ys[kept[iii]]) });
				}
				if (!finite || iii == kept.length) {
					if (!run.isEmpty()) {
						final List<float[]> curve = this.smooth && run.size() > 2 && run.size() * 3 < columns ? ChartScale.smooth(run) : run;
						// a zoom (setXRange) leaves points beyond the plot: the lines stop at its edges
						final List<float[]> path = ChartScale.clip(curve, current.x0, current.x1);
						if (this.area) {
							drawArea(path, baseY, fillColor);
						}
						drawPath(path, lineWidth, color, run.size() <= MAX_MARKED);
						if (this.showPoints && run.size() <= MAX_MARKED) {
							for (final float[] dot : run) {
								if (dot[0] >= current.x0 - EDGE_TOLERANCE && dot[0] <= current.x1 + EDGE_TOLERANCE) {
									disc(this.plot, color, dot[0], dot[1], radius);
								}
							}
						}
					}
					run.clear();
				}
			}
		}
	}

	/** The area between a path and the base line: a quad a segment, cut where the segment crosses the base. */
	private void drawArea(final List<float[]> path, final float baseY, final Color color) {
		for (int iii = 0; iii < path.size() - 1; iii++) {
			final float[] a = path.get(iii);
			final float[] b = path.get(iii + 1);
			if ((a[1] - baseY) * (b[1] - baseY) < 0.0f) {
				final float cross = a[0] + (b[0] - a[0]) * (baseY - a[1]) / (b[1] - a[1]);
				areaQuad(a[0], a[1], cross, baseY, baseY, color);
				areaQuad(cross, baseY, b[0], b[1], baseY, color);
			} else {
				areaQuad(a[0], a[1], b[0], b[1], baseY, color);
			}
		}
	}

	private void areaQuad(final float xa, final float ya, final float xb, final float yb, final float baseY, final Color color) {
		this.plot.gradientQuad(new Vector2f(xa, baseY), color, new Vector2f(xb, baseY), color, new Vector2f(xb, yb), color,
				new Vector2f(xa, ya), color);
	}

	/** A thick path: a quad a segment, a disc at each joint when there are few. */
	private void drawPath(final List<float[]> path, final float width, final Color color, final boolean joints) {
		final float half = width * 0.5f;
		for (int iii = 0; iii < path.size() - 1; iii++) {
			final float[] a = path.get(iii);
			final float[] b = path.get(iii + 1);
			final float dx = b[0] - a[0];
			final float dy = b[1] - a[1];
			final float length = (float) Math.sqrt(dx * dx + dy * dy);
			if (length < 1e-3f) {
				continue;
			}
			final float nx = -dy / length * half;
			final float ny = dx / length * half;
			this.plot.gradientQuad(new Vector2f(a[0] - nx, a[1] - ny), color, new Vector2f(b[0] - nx, b[1] - ny), color,
					new Vector2f(b[0] + nx, b[1] + ny), color, new Vector2f(a[0] + nx, a[1] + ny), color);
			if (joints && iii > 0 && width > 1.5f) {
				disc(this.plot, color, a[0], a[1], half);
			}
		}
	}

	private void buildOverlay(final Frame current, final Style style, final int state) {
		this.overlay.clear();
		prepare(this.overlayText, style, state);
		if (current.empty || this.point < 0 || this.point >= current.slots.length) {
			this.overlay.flush();
			this.overlayText.flush();
			return;
		}
		final float one = Math.max(1.0f, px(1.0f));
		final float x = Math.round(current.px(current.slots[this.point]));
		// the bars under the crosshair, shaded (darker on a light theme, lighter on a dark one)
		if (this.point < this.barRects.size()) {
			final Color highlight = style.color("highlight-color", state, Color.NONE);
			for (final float[] rect : this.barRects.get(this.point)) {
				fillRect(this.overlay, highlight, rect[0], rect[1], rect[2], rect[3]);
			}
		}
		fillRect(this.overlay, style.color("crosshair-color", state, Color.GRAY), x, current.y0, x + one, current.y1);
		// a dot on each line at the crosshair
		final List<ChartSeries> all = this.model.getSeries();
		final float radius = px(style.number("point-radius", state, 3.0f)) + one;
		for (int rank = 0; rank < all.size(); rank++) {
			final ChartSeries series = all.get(rank);
			if (!series.isVisible() || kindOf(series) != ChartType.LINE) {
				continue;
			}
			final double value = valueAt(series, current.slots[this.point], current.numeric);
			if (Double.isFinite(value)) {
				disc(this.overlay, colorOf(series, rank, style, state), current.px(current.slots[this.point]), current.py(value),
						radius);
			}
		}
		// the box: the category (or the x), then a line a series
		final List<Entry> entries = entries(current, style, state);
		final double at = current.slots[this.point];
		final String title = !current.numeric ? this.model.getCategory(this.point)
				: this.xFormat != null ? this.xFormat.apply(at) : ChartScale.formatValue(at);
		final float pad = px(style.number("tooltip-padding", state, 8.0f));
		final float swatch = px(style.number("swatch-size", state, 10.0f));
		final float gap = current.gap;
		final float line = current.lineHeight;
		float names = 0.0f;
		float values = 0.0f;
		for (final Entry entry : entries) {
			names = Math.max(names, textWidth(entry.name()));
			values = Math.max(values, textWidth(entry.value()));
		}
		final float rows = entries.isEmpty() ? 0.0f : swatch + gap * 0.5f + names + gap + values;
		final float boxWidth = Math.max(textWidth(title), rows) + 2 * pad;
		final float boxHeight = (entries.size() + 1) * line + entries.size() * px(2.0f) + 2 * pad;
		float boxX = x + gap;
		if (boxX + boxWidth > current.right) {
			boxX = x - gap - boxWidth;
		}
		boxX = Math.max(0.0f, boxX);
		final float boxTop = Math.min(this.size.y(), current.y1);
		final float boxY = Math.max(0.0f, boxTop - boxHeight);
		this.overlay.setColor(style.color("tooltip-background", state, Color.BLACK));
		this.overlay.setPos(boxX, boxY);
		this.overlay.rectangleRadius(new Vector2f(boxX + boxWidth, boxY + boxHeight), px(style.number("tooltip-radius", state, 6.0f)));
		final Color text = style.color("tooltip-color", state, Color.WHITE);
		float y = boxY + boxHeight - pad - line;
		print(this.overlayText, title, text, boxX + pad, y);
		for (final Entry entry : entries) {
			y -= line + px(2.0f);
			final float swatchY = y + (line - swatch) * 0.5f;
			this.overlay.setColor(entry.color());
			this.overlay.setPos(boxX + pad, swatchY);
			this.overlay.rectangleRadius(new Vector2f(boxX + pad + swatch, swatchY + swatch), px(2.0f));
			print(this.overlayText, entry.name(), text, boxX + pad + swatch + gap * 0.5f, y);
			print(this.overlayText, entry.value(), text, boxX + boxWidth - pad - textWidth(entry.value()), y);
		}
		this.overlay.flush();
		this.overlayText.flush();
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	/** The user moved the crosshair: it emits when the index changed. */
	private void pointByUser(final int index) {
		if (index == this.point) {
			return;
		}
		this.point = index;
		requestRedraw();
		emit(POINT_AT, index);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f local = relativePosition(event.pos());
		final boolean over = isInside(local);
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			pointByUser(-1);
			return true;
		}
		final Frame current = currentFrame();
		if (event.inputId() == 0 || (event.inputId() == 1 && KeyStatus.move == event.status())) {
			pointByUser(over ? slotAt(current, local.x(), local.y()) : -1);
			return over;
		}
		if (event.inputId() != 1 || !over) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status()) {
			requestFocus(FocusCause.POINTER);
			final int item = legendAt(current, local.x(), local.y());
			if (item >= 0) {
				final ChartSeries series = this.model.getSeries(item);
				// the model tells the chart: built again without it
				series.setVisible(!series.isVisible());
				emit(SERIES_TOGGLE, series);
				return true;
			}
			final int slot = slotAt(current, local.x(), local.y());
			if (slot >= 0) {
				pointByUser(slot);
				emit(SELECT, slot);
			}
			return true;
		}
		return KeyStatus.down == event.status() || KeyStatus.up == event.status();
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final int count = currentFrame().slots.length;
		if (count == 0 || currentFrame().empty) {
			return false;
		}
		final KeyKeyboard key = event.type();
		if (key == KeyKeyboard.LEFT) {
			pointByUser(this.point < 0 ? count - 1 : Math.max(0, this.point - 1));
		} else if (key == KeyKeyboard.RIGHT) {
			pointByUser(this.point < 0 ? 0 : Math.min(count - 1, this.point + 1));
		} else if (key == KeyKeyboard.START) {
			pointByUser(0);
		} else if (key == KeyKeyboard.END) {
			pointByUser(count - 1);
		} else if (event.isEnter() && this.point >= 0 && this.point < count) {
			emit(SELECT, this.point);
		} else {
			return false;
		}
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		requestRedraw();
	}

	// ========================================================================
	// Fluent API
	// ========================================================================

	/**
	 * Fluent {@link #setModel(ChartModel)}.
	 * @param model the data
	 * @return this chart
	 */
	public Chart model(final ChartModel model) {
		setModel(model);
		return this;
	}

	/**
	 * Fluent {@link #setType(ChartType)}.
	 * @param type the type
	 * @return this chart
	 */
	public Chart type(final ChartType type) {
		setType(type);
		return this;
	}

	/**
	 * Fluent {@link #setStacked(boolean)}.
	 * @param stacked true to stack the bars
	 * @return this chart
	 */
	public Chart stacked(final boolean stacked) {
		setStacked(stacked);
		return this;
	}

	/**
	 * Fluent {@link #setShowPoints(boolean)}.
	 * @param showPoints true to mark the values of the lines
	 * @return this chart
	 */
	public Chart showPoints(final boolean showPoints) {
		setShowPoints(showPoints);
		return this;
	}

	/**
	 * Fluent {@link #setArea(boolean)}.
	 * @param area true to fill the area under the lines
	 * @return this chart
	 */
	public Chart area(final boolean area) {
		setArea(area);
		return this;
	}

	/**
	 * Fluent {@link #setSmooth(boolean)}.
	 * @param smooth true for smooth curves
	 * @return this chart
	 */
	public Chart smooth(final boolean smooth) {
		setSmooth(smooth);
		return this;
	}

	/**
	 * Fluent {@link #setLegend(LegendPosition)}.
	 * @param legend the position of the legend
	 * @return this chart
	 */
	public Chart legend(final LegendPosition legend) {
		setLegend(legend);
		return this;
	}

	/**
	 * Fluent {@link #setYRange(Double, Double)}.
	 * @param min the bottom of the y axis, null to follow the data
	 * @param max the top of the y axis, null to follow the data
	 * @return this chart
	 */
	public Chart yRange(final Double min, final Double max) {
		setYRange(min, max);
		return this;
	}

	/**
	 * Fluent {@link #setYTicks(int)}.
	 * @param count the intervals wanted
	 * @return this chart
	 */
	public Chart yTicks(final int count) {
		setYTicks(count);
		return this;
	}

	/**
	 * Fluent {@link #setYFormat(DoubleFunction)}.
	 * @param format the label of a value
	 * @return this chart
	 */
	public Chart yFormat(final DoubleFunction<String> format) {
		setYFormat(format);
		return this;
	}

	/**
	 * Fluent {@link #setYTitle(String)}.
	 * @param title the title of the y axis
	 * @return this chart
	 */
	public Chart yTitle(final String title) {
		setYTitle(title);
		return this;
	}

	/**
	 * Fluent {@link #setXRange(Double, Double)}.
	 * @param min the left of a numeric x axis, null to follow the data
	 * @param max the right of it, null to follow the data
	 * @return this chart
	 */
	public Chart xRange(final Double min, final Double max) {
		setXRange(min, max);
		return this;
	}

	/**
	 * Fluent {@link #setXTicks(int)}.
	 * @param count the intervals wanted
	 * @return this chart
	 */
	public Chart xTicks(final int count) {
		setXTicks(count);
		return this;
	}

	/**
	 * Fluent {@link #setXFormat(DoubleFunction)}.
	 * @param format the label of an x
	 * @return this chart
	 */
	public Chart xFormat(final DoubleFunction<String> format) {
		setXFormat(format);
		return this;
	}

	/**
	 * Fluent {@link #setXTitle(String)}.
	 * @param title the title of the x axis
	 * @return this chart
	 */
	public Chart xTitle(final String title) {
		setXTitle(title);
		return this;
	}

	/**
	 * Fluent {@link #setEmptyText(String)}.
	 * @param text the message without data
	 * @return this chart
	 */
	public Chart emptyText(final String text) {
		setEmptyText(text);
		return this;
	}

	/**
	 * Fluent {@link #setPoint(int)}.
	 * @param index the index under the crosshair, -1 for none
	 * @return this chart
	 */
	public Chart point(final int index) {
		setPoint(index);
		return this;
	}

	/**
	 * Add a listener of {@link #SERIES_TOGGLE}, called when the user shows or hides a series from the legend.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Chart onSeriesToggle(final Consumer<ChartSeries> listener) {
		subscribe(SERIES_TOGGLE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #POINT_AT}, called when the user moves the crosshair, with the index (-1: it left).
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Chart onPointAt(final Consumer<Integer> listener) {
		subscribe(POINT_AT, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #SELECT}, called when the user clicks the plot or presses Enter, with the index.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Chart onSelect(final Consumer<Integer> listener) {
		subscribe(SELECT, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Chart borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Chart borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Chart background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Chart transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Chart border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Chart cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Chart padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Chart padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Chart padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Chart margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Chart margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Chart margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Chart onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Chart onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Chart id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Chart tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Chart tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Chart shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Chart visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Chart grow() {
		super.grow();
		return this;
	}

	@Override
	public Chart grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Chart stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Chart stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Chart align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Chart minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Chart minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Chart minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Chart maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Chart maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Chart maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Chart width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Chart height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Chart widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Chart heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Chart clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Chart clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Chart focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Chart tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Chart style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Chart disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Chart cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
