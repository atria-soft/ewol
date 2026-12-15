package org.atriasoft.ewol.widget.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeCap;
import org.atriasoft.ewol.compositing.CompositingDrawing.StrokeJoin;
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
 * A sunburst: a pie chart on several rings, drawn from a tree of values ({@link ChartNode}).
 * <pre>{@code
 * final ChartNode budget = ChartNode.of("Budget",
 *         ChartNode.of("Research", ChartNode.of("Lab A", 40), ChartNode.of("Lab B", 25)),
 *         ChartNode.of("Sales", 30));
 * Sunburst.create(budget).rings(3).onSelect(node -> open(node.getName()));
 * }</pre>
 *
 * <p><b>Why a widget of its own and not a {@link ChartType}.</b> {@link Chart} draws a {@link ChartModel} (categories,
 * series, axes, crosshair, legend); a tree of values has none of these. The sunburst shares what is shared: the style
 * keys of the chart (the palette {@code series-0..7}, the tooltip, the highlight), through the style {@code Sunburst}
 * that extends {@code Chart}.</p>
 *
 * <p><b>Rings.</b> The root is the centre; its children are the first ring, their children the second, and so on, up
 * to {@link #setRings(int) 1 to 4 rings}: <b>the levels under the fourth are not drawn</b> (they are still in the
 * tree, and a zoom brings them in). The angle of a section is its share of its parent. The first ring takes the colours
 * of the palette; the children are shades of the colour of their parent (lighter ring after ring), by the keys of the
 * style.</p>
 *
 * <p><b>Labels.</b> A section shows its name and its value (formatted as the chart formats its values, or by
 * {@link #setValueFormat(DoubleFunction)}) straight and centred when they fit in it; a section too small has none, and
 * its tooltip gives them: the name, the value, the share of its parent and the share of the total.</p>
 *
 * <p><b>Interaction.</b> A click on a section zooms into it (it becomes the centre, its children fill the rings; a leaf
 * is only selected); a click on the centre goes up one level. The widget is a tab stop: Left and Right move between the
 * sections of a ring, Up goes to the parent section, Down to the first child, Enter zooms into the section, Backspace
 * or Escape goes up one level. {@link #SELECT} is emitted by these actions only (a click on a section, the centre,
 * Enter, Backspace, Escape), never by the setters. With the animations of the theme on, the zoom is an animation
 * ({@code zoom-duration}); otherwise it is a jump.</p>
 */
public final class Sunburst extends AbstractBox {
	/** The user chose a node: a click on a section (the node), on the centre, or a key; the value is the node. */
	public static final WidgetEvent<ChartNode> SELECT = WidgetEvent.of(Sunburst.class, "SELECT");
	/** The most rings drawn. */
	public static final int MAX_RINGS = 4;
	private static final double TWO_PI = Math.PI * 2.0;
	private static final char BACKSPACE = 0x08;
	private static final char ESCAPE = 0x1B;

	/** One section of a layout: the angles in radians (from 12 o'clock, clockwise), the radii in rings. */
	private static final class Section {
		final ChartNode node;
		final ChartNode parent;
		final int ring;
		final int depth;
		final int top;
		final int sibling;
		float a0;
		float a1;
		float u0;
		float u1;
		float alpha = 1.0f;
		LabelPlacement label = LabelPlacement.NONE;

		Section(final ChartNode node, final ChartNode parent, final int ring, final int depth, final int top,
				final int sibling) {
			this.node = node;
			this.parent = parent;
			this.ring = ring;
			this.depth = depth;
			this.top = top;
			this.sibling = sibling;
			this.u0 = ring - 1;
			this.u1 = ring;
		}

		Section copy() {
			final Section out = new Section(this.node, this.parent, this.ring, this.depth, this.top, this.sibling);
			out.a0 = this.a0;
			out.a1 = this.a1;
			out.u0 = this.u0;
			out.u1 = this.u1;
			out.alpha = this.alpha;
			return out;
		}
	}

	/**
	 * What a test (or an application) can know of a drawn section.
	 * @param node the node
	 * @param ring the ring, 1 for the first
	 * @param start the start angle in radians, from 12 o'clock, clockwise
	 * @param end the end angle in radians
	 * @param label where and how its label is drawn ({@link LabelPlacement#NONE} when it is left to the tooltip)
	 */
	public record SectionInfo(ChartNode node, int ring, float start, float end, LabelPlacement label) {
		/** @return the share of the circle, 0 to 1 */
		public float share() {
			return (this.end - this.start) / (float) TWO_PI;
		}

		/** @return whether the name (and maybe the value) is drawn in the section */
		public boolean labelDrawn() {
			return this.label.orientation() != LabelOrientation.NONE;
		}
	}

	/** How a label lies in its section. */
	public enum LabelOrientation {
		/** No label: the tooltip carries the text. */
		NONE,
		/** Horizontal. */
		STRAIGHT,
		/** Along the arc at the middle radius. */
		TANGENTIAL,
		/** Along the radius. */
		RADIAL
	}

	/**
	 * The label of a section, computed once for a layout and used by the draw and by the tests.
	 * @param orientation straight, tangential, radial, or none
	 * @param angle the angle of the text in radians, counter-clockwise (y up), always in [-pi/2, pi/2]: never upside down
	 * @param fontSize the font size, from the style's {@code font-size} down to {@code label-min-size}
	 * @param withValue whether the value is drawn under the name (else the name alone)
	 * @param x the x of the centre of the text box
	 * @param y the y of the centre of the text box
	 * @param lineHeight the height of a line
	 * @param nameWidth the width of the name
	 * @param valueWidth the width of the value
	 */
	public record LabelPlacement(LabelOrientation orientation, float angle, int fontSize, boolean withValue, float x, float y,
			float lineHeight, float nameWidth, float valueWidth) {
		/** No label. */
		public static final LabelPlacement NONE = new LabelPlacement(LabelOrientation.NONE, 0.0f, 0, false, 0.0f, 0.0f, 0.0f, 0.0f,
				0.0f);
	}

	private final CompositingGC plot = new CompositingGC();
	private final CompositingText labels = new CompositingText();
	/** The texts of the labels of the sections, one for each font size (a compositing has one font), made when first needed. */
	private final Map<Integer, CompositingText> labelTexts = new TreeMap<>();
	/** The layout and the measures the labels were placed for: nothing is measured again until one changes. */
	private List<Section> placedFor;
	private float[] placedKey;
	private final CompositingGC overlay = new CompositingGC();
	private final CompositingText overlayText = new CompositingText();

	private ChartNode root = null;
	private ChartNode center = null;
	private int rings = 3;
	private DoubleFunction<String> valueFormat = null;
	private String emptyText = null;
	private ChartNode selected = null;
	private ChartNode hover = null;
	private float hoverX = 0.0f;
	private float hoverY = 0.0f;
	private final Map<ChartNode, ChartNode> parents = new IdentityHashMap<>();
	private final Map<ChartNode, Integer> depths = new IdentityHashMap<>();
	private final Map<ChartNode, Integer> tops = new IdentityHashMap<>();
	/** The levels of the subtree of each node (itself included), read once by {@link #index}. */
	private final Map<ChartNode, Integer> heights = new IdentityHashMap<>();
	/** The plot (bands, labels) must be built again; the hover and the choice change the overlay only. */
	private boolean plotDirty = true;
	private float[] builtGeo = null;
	private int builtState = -1;
	private int plotBuilds = 0;
	private List<Section> sections = null;
	private List<Section> zoomFrom = null;
	private boolean zoomPending = false;
	/** The progress of the zoom at the last frame (0 to 1): what the mix on screen is made of. */
	private float zoomShown = 1.0f;
	private long zoomStart = -1;

	/** An empty sunburst. */
	public Sunburst() {
		setFocusable(true);
		setTabStop(true);
		setMaxClickCount(1);
	}

	/**
	 * Create an empty sunburst.
	 * @return a new sunburst
	 */
	public static Sunburst create() {
		return new Sunburst();
	}

	/**
	 * Create a sunburst of a tree.
	 * @param root the root: the centre, whose children are the first ring
	 * @return a new sunburst
	 */
	public static Sunburst create(final ChartNode root) {
		final Sunburst out = new Sunburst();
		out.setRoot(root);
		return out;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the root of the tree, null for none */
	public ChartNode getRoot() {
		return this.root;
	}

	/**
	 * Set the tree (read again: call it after a change of the nodes). The centre goes back to the root; no event.
	 * @param root the root, null for none
	 */
	public void setRoot(final ChartNode root) {
		this.root = root;
		this.parents.clear();
		this.depths.clear();
		this.tops.clear();
		this.heights.clear();
		if (root != null) {
			index(root, null, 0, -1);
		}
		this.center = root;
		this.selected = null;
		this.hover = null;
		this.zoomFrom = null;
		this.sections = null;
		requestPlot();
	}

	/** Index a node and what is under it; returns its height (the levels of the subtree, itself included). */
	private int index(final ChartNode node, final ChartNode parent, final int depth, final int top) {
		this.parents.put(node, parent);
		this.depths.put(node, depth);
		this.tops.put(node, top);
		int rank = 0;
		int deepest = 0;
		for (final ChartNode child : node.getChildren()) {
			deepest = Math.max(deepest, index(child, node, depth + 1, depth == 0 ? rank : top));
			rank++;
		}
		this.heights.put(node, deepest + 1);
		return deepest + 1;
	}

	/** @return the number of rings drawn, 1 to 4 */
	public int getRings() {
		return this.rings;
	}

	/**
	 * Set the number of rings drawn, clamped to 1..{@value #MAX_RINGS}: the levels under the last ring are not drawn.
	 * @param rings the number of rings
	 */
	public void setRings(final int rings) {
		this.rings = Math.max(1, Math.min(MAX_RINGS, rings));
		this.sections = null;
		this.zoomFrom = null;
		requestPlot();
	}

	/** @return the node at the centre (the root when not zoomed), null without data */
	public ChartNode getCenter() {
		return this.center;
	}

	/**
	 * Zoom to a node from the code, with no event (the zoom animation runs when the theme has animations).
	 * @param node a node of the tree (an other one is ignored), null for the root
	 */
	public void setCenter(final ChartNode node) {
		final ChartNode target = node == null ? this.root : node;
		if (target == null || !this.parents.containsKey(target)) {
			return;
		}
		zoomTo(target);
	}

	/** @return the section chosen with the keyboard (or the pointer), null for none */
	public ChartNode getSelected() {
		return this.selected;
	}

	/**
	 * Choose a section from the code, with no event.
	 * @param node a node, null for none
	 */
	public void setSelected(final ChartNode node) {
		this.selected = node;
		requestOverlay();
	}

	/**
	 * Set how the values are written, in the sections and the tooltip (by default as the chart does).
	 * @param format the format, null for the default
	 */
	public void setValueFormat(final DoubleFunction<String> format) {
		this.valueFormat = format;
		this.placedFor = null;
		requestPlot();
	}

	/**
	 * Set the message shown without data.
	 * @param text the message, null for the translated default
	 */
	public void setEmptyText(final String text) {
		this.emptyText = text;
		requestPlot();
	}

	/** @return the message shown without data */
	public String getEmptyText() {
		return this.emptyText == null ? ETranslate.tr("ewol.chart.empty") : this.emptyText;
	}

	/** @return whether a zoom animation is running */
	public boolean isZooming() {
		return this.zoomFrom != null;
	}

	private String format(final double value) {
		return this.valueFormat != null ? this.valueFormat.apply(value) : ChartScale.formatValue(value);
	}

	// ========================================================================
	// Layout (in rings and radians: independent of the size)
	// ========================================================================

	private List<Section> sections() {
		if (this.sections == null) {
			this.sections = layout(this.center);
		}
		return this.sections;
	}

	private List<Section> layout(final ChartNode focus) {
		final List<Section> out = new ArrayList<>();
		if (focus != null) {
			walk(out, focus, 0.0, TWO_PI, 1);
		}
		return out;
	}

	private void walk(final List<Section> out, final ChartNode node, final double start, final double end, final int ring) {
		final double total = node.getTotal();
		if (total <= 0.0) {
			return;
		}
		double at = start;
		int rank = 0;
		for (final ChartNode child : node.getChildren()) {
			final double span = (end - start) * child.getValue() / total;
			if (span > 0.0) {
				final int depth = this.depths.getOrDefault(child, 1);
				final Section section = new Section(child, node, ring, depth, this.tops.getOrDefault(child, 0), rank);
				section.a0 = (float) at;
				section.a1 = (float) (at + span);
				out.add(section);
				if (ring < this.rings) {
					walk(out, child, at, at + span, ring + 1);
				}
			}
			at += span;
			rank++;
		}
	}

	private int usedRings() {
		if (this.center == null) {
			return 1;
		}
		return Math.max(1, Math.min(this.rings, this.heights.getOrDefault(this.center, 1) - 1));
	}

	private boolean hasData() {
		return !sections().isEmpty();
	}

	/** @return the sections drawn now, in the order of the rings (a test reads it: angles, rings, labels) */
	public List<SectionInfo> getSections() {
		final Style style = getStyle();
		final int state = getStyleState();
		final float[] geo = geometry(style, state);
		final List<SectionInfo> out = new ArrayList<>();
		placeLabels(geo, style, state);
		for (final Section section : sections()) {
			out.add(new SectionInfo(section.node, section.ring, section.a0, section.a1, section.label));
		}
		return out;
	}

	/**
	 * The place of a section, to point at it.
	 * @param node a node
	 * @return the middle of its section in window coordinates, null when it is not drawn
	 */
	public Vector2f getSectionPosition(final ChartNode node) {
		final float[] geo = geometry(getStyle(), getStyleState());
		for (final Section section : sections()) {
			if (section.node == node) {
				return getOrigin().add(middle(section, geo));
			}
		}
		return null;
	}

	/** @return the middle of the centre disc, in window coordinates */
	public Vector2f getCenterPosition() {
		final float[] geo = geometry(getStyle(), getStyleState());
		return getOrigin().add(new Vector2f(geo[0], geo[1]));
	}

	/**
	 * The text of the tooltip of a node: its name, its value, its share of its parent (when the parent is not the
	 * root) and of the total.
	 * @param node a node of the tree
	 * @return the lines, empty when the node is not in the tree
	 */
	public List<String> getTooltipLines(final ChartNode node) {
		final List<String> out = new ArrayList<>();
		if (node == null || !this.parents.containsKey(node) || this.root == null) {
			return out;
		}
		out.add(node.getName());
		out.add(format(node.getValue()));
		final ChartNode parent = this.parents.get(node);
		if (parent != null && parent != this.root) {
			out.add(ETranslate.tr("ewol.sunburst.ofParent", percent(node.getValue(), parent.getTotal()), parent.getName()));
		}
		if (node != this.root) {
			out.add(ETranslate.tr("ewol.sunburst.ofTotal", percent(shareOfTotal(node), 1.0)));
		}
		return out;
	}

	/** The share of the circle a node takes: the product of its shares of each parent, as the angles are laid out. */
	private double shareOfTotal(final ChartNode node) {
		double share = 1.0;
		ChartNode at = node;
		ChartNode parent = this.parents.get(at);
		while (parent != null) {
			final double total = parent.getTotal();
			share *= total <= 0.0 ? 0.0 : at.getValue() / total;
			at = parent;
			parent = this.parents.get(at);
		}
		return share;
	}

	/** @return the lines of the tooltip shown now (the section under the pointer, else the chosen one), empty for none */
	public List<String> getTooltipLines() {
		return getTooltipLines(this.hover != null ? this.hover : this.selected);
	}

	private static String percent(final double value, final double whole) {
		final double share = whole <= 0.0 ? 0.0 : 100.0 * value / whole;
		return (share >= 10.0 ? String.valueOf(Math.round(share)) : String.format(Locale.ROOT, "%.1f", share)) + "%";
	}

	// ========================================================================
	// Geometry in pixels
	// ========================================================================

	@Override
	protected void measure() {
		final Style style = getStyle();
		final int state = getStyleState();
		measure(new Vector2f(px(style.number("min-width", state, 240.0f)), px(style.number("min-height", state, 240.0f))));
	}

	private int fontSize(final Style style, final int state) {
		return Math.max(0, Math.round(style.number("font-size", state, 12.0f)));
	}

	/** The centre x and y, the outer radius, the radius of the centre disc and the thickness of a ring. */
	private float[] geometry(final Style style, final int state) {
		final Insets margin = getMarginPx();
		final Insets inside = getBorderInsideAggregation();
		final float left = margin.getOrigin().x() + inside.getOrigin().x();
		final float bottom = margin.getOrigin().y() + inside.getOrigin().y();
		final float right = Math.max(left, this.size.x() - margin.getEnd().x() - inside.getEnd().x());
		final float top = Math.max(bottom, this.size.y() - margin.getEnd().y() - inside.getEnd().y());
		final float outer = Math.max(1.0f, Math.min(right - left, top - bottom) * 0.5f - px(1.0f));
		final float centre = Math.max(0.0f, Math.min(0.6f, style.number("centre-share", state, 0.22f))) * outer;
		final float thickness = (outer - centre) / usedRings();
		return new float[] { (left + right) * 0.5f, (bottom + top) * 0.5f, outer, centre, thickness };
	}

	private static float[] point(final float[] geo, final float radius, final float angle) {
		return new float[] { geo[0] + radius * (float) Math.sin(angle), geo[1] + radius * (float) Math.cos(angle) };
	}

	private Vector2f middle(final Section section, final float[] geo) {
		final float radius = geo[3] + (section.u0 + section.u1) * 0.5f * geo[4];
		final float[] at = point(geo, radius, (section.a0 + section.a1) * 0.5f);
		return new Vector2f(at[0], at[1]);
	}

	/**
	 * The section at a local point, null for none (the centre, the outside, and any point while a zoom runs: the clicks
	 * and the hover wait for the end of the animation, the layout of its target is not the one on screen).
	 */
	private Section sectionAt(final float x, final float y) {
		if (this.zoomFrom != null) {
			return null;
		}
		final float[] geo = geometry(getStyle(), getStyleState());
		final double dx = x - geo[0];
		final double dy = y - geo[1];
		final double dist = Math.hypot(dx, dy);
		if (dist < geo[3] || dist > geo[2]) {
			return null;
		}
		double angle = Math.atan2(dx, dy);
		if (angle < 0.0) {
			angle += TWO_PI;
		}
		for (final Section section : sections()) {
			final double in = geo[3] + section.u0 * geo[4];
			final double out = geo[3] + section.u1 * geo[4];
			if (dist >= in && dist <= out && angle >= section.a0 && angle < section.a1) {
				return section;
			}
		}
		return null;
	}

	private boolean inCentre(final float x, final float y) {
		final float[] geo = geometry(getStyle(), getStyleState());
		return Math.hypot(x - geo[0], y - geo[1]) < geo[3];
	}

	// ========================================================================
	// Colours
	// ========================================================================

	private static Color mix(final Color from, final Color to, final float amount) {
		final float t = Math.max(0.0f, Math.min(1.0f, amount));
		return new Color(from.r() + (to.r() - from.r()) * t, from.g() + (to.g() - from.g()) * t,
				from.b() + (to.b() - from.b()) * t, from.a() + (to.a() - from.a()) * t);
	}

	private Color fill(final Section section, final Style style, final int state) {
		final Color base = style.color("series-" + Math.floorMod(section.top, 8), state, Color.GRAY);
		final float step = style.number("shade-step", state, 0.16f);
		float amount = step * (section.depth - 1);
		if (section.depth > 1 && (section.sibling & 1) == 1) {
			amount += step * 0.4f;
		}
		return mix(base, style.color("shade-color", state, Color.WHITE), Math.min(0.75f, amount));
	}

	private static Color withAlpha(final Color color, final float alpha) {
		return new Color(color.r(), color.g(), color.b(), color.a() * Math.max(0.0f, Math.min(1.0f, alpha)));
	}

	private Color labelColor(final Color fill, final Style style, final int state) {
		final float luminance = 0.2126f * fill.r() + 0.7152f * fill.g() + 0.0722f * fill.b();
		return luminance > 0.55f ? style.color("label-dark", state, Color.BLACK) : style.color("label-light", state, Color.WHITE);
	}

	// ========================================================================
	// Labels
	// ========================================================================

	/** The text of the labels of one font size: made once, then reused at every rebuild. */
	private CompositingText labelText(final int size) {
		CompositingText text = this.labelTexts.get(size);
		if (text == null) {
			text = new CompositingText();
			text.setFontSize(size);
			this.labelTexts.put(size, text);
		}
		return text;
	}

	/** The angle of a text turned along the arc or the radius, kept upright: in [-pi/2, pi/2], never upside down. */
	static float upright(final double angle) {
		double out = angle - Math.floor((angle + Math.PI) / TWO_PI) * TWO_PI;
		if (out > Math.PI * 0.5 + 1e-6) {
			out -= Math.PI;
		} else if (out < -Math.PI * 0.5 + 1e-6) {
			out += Math.PI;
		}
		return (float) out;
	}

	/**
	 * Place the label of every section of the layout: once for a layout and its measures, the draw and
	 * {@link #getSections()} then read the result.
	 */
	private void placeLabels(final float[] geo, final Style style, final int state) {
		final List<Section> list = sections();
		final int max = fontSize(style, state);
		final float[] key = { geo[0], geo[1], geo[2], geo[3], geo[4], max, style.number("label-min-size", state, 8.0f),
				style.number("label-padding", state, 3.0f), style.number("ring-gap", state, 2.0f), px(1.0f) };
		if (list == this.placedFor && Arrays.equals(key, this.placedKey)) {
			return;
		}
		for (final Section section : list) {
			section.label = place(section, geo, style, state);
		}
		this.placedFor = list;
		this.placedKey = key;
	}

	/**
	 * The label of a section. In this order, at the font size of the style and then smaller ones down to
	 * {@code label-min-size}: the name and the value (two lines) straight, along the arc, along the radius, then the
	 * name alone the same three ways; else none.
	 */
	private LabelPlacement place(final Section section, final float[] geo, final Style style, final int state) {
		final int max = fontSize(style, state);
		final int min = Math.max(1, Math.min(max, Math.round(style.number("label-min-size", state, 8.0f))));
		final String name = section.node.getName();
		final String value = format(section.node.getValue());
		final float pad = px(style.number("label-padding", state, 3.0f));
		final Vector2f at = middle(section, geo);
		final float middleAngle = (section.a0 + section.a1) * 0.5f;
		final LabelOrientation[] tries = { LabelOrientation.STRAIGHT, LabelOrientation.TANGENTIAL, LabelOrientation.RADIAL };
		for (int size = max; size >= min; size--) {
			final CompositingText text = labelText(size);
			final float line = text.calculateSize("Ag").y();
			final float nameWidth = text.calculateSize(name).x();
			final float valueWidth = text.calculateSize(value).x();
			for (int lines = 2; lines >= 1; lines--) {
				final float width = (lines == 2 ? Math.max(nameWidth, valueWidth) : nameWidth) + 2 * pad;
				final float height = lines * line + 2 * pad;
				for (final LabelOrientation orientation : tries) {
					final float angle = switch (orientation) {
					case TANGENTIAL -> upright(-middleAngle);
					case RADIAL -> upright(Math.PI * 0.5 - middleAngle);
					default -> 0.0f;
					};
					if (boxInBand(section, geo, style, state, at, width, height, angle)) {
						return new LabelPlacement(orientation, angle, size, lines == 2, at.x(), at.y(), line, nameWidth, valueWidth);
					}
				}
			}
		}
		return LabelPlacement.NONE;
	}

	/** Whether a box centred on a point and turned by an angle lies in the band of the section: its corners and edge midpoints. */
	private boolean boxInBand(final Section section, final float[] geo, final Style style, final int state, final Vector2f at,
			final float width, final float height, final float angle) {
		final double cos = Math.cos(angle);
		final double sin = Math.sin(angle);
		final float gap = px(style.number("ring-gap", state, 2.0f)) * 0.5f;
		final double in = geo[3] + section.u0 * geo[4] + gap;
		final double out = geo[3] + section.u1 * geo[4] - gap;
		final boolean full = section.a1 - section.a0 >= TWO_PI - 1e-3;
		for (int ix = -1; ix <= 1; ix++) {
			for (int iy = -1; iy <= 1; iy++) {
				if (ix == 0 && iy == 0) {
					continue;
				}
				// in the frame of the text, then turned
				final double lx = ix * width * 0.5;
				final double ly = iy * height * 0.5;
				final double dx = at.x() + lx * cos - ly * sin - geo[0];
				final double dy = at.y() + lx * sin + ly * cos - geo[1];
				final double dist = Math.hypot(dx, dy);
				if (dist < in || dist > out) {
					return false;
				}
				if (!full) {
					double rel = Math.atan2(dx, dy) - section.a0;
					rel = rel - Math.floor(rel / TWO_PI) * TWO_PI;
					if (rel > section.a1 - section.a0) {
						return false;
					}
				}
			}
		}
		return true;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onDraw() {
		super.onDraw();
		this.plot.draw(true);
		this.labels.draw(true);
		for (final CompositingText text : this.labelTexts.values()) {
			text.draw(true);
		}
		this.overlay.draw(true);
		this.overlayText.draw(true);
	}

	/**
	 * Ask for the plot and the overlay to be built again (data, rings, zoom, value format, theme). A change of the size or of
	 * the style state needs no call: the plot is also built again when its geometry or the state is not the built one.
	 */
	private void requestPlot() {
		this.plotDirty = true;
		super.requestRedraw();
	}

	/** Ask for the overlay only (the highlight and the tooltip: hover, choice): the plot is kept. */
	private void requestOverlay() {
		super.requestRedraw();
	}

	/** The pointer moves over the widget (called at every move): only the overlay changes; the plot follows the style state itself. */
	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		requestOverlay();
	}

	@Override
	protected void onThemeChange() {
		super.onThemeChange();
		this.plotDirty = true;
	}

	/** @return how many times the plot was built (a test checks that a hover does not build it again) */
	int plotBuildCount() {
		return this.plotBuilds;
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
		final float progress = zoomProgress(style, state);
		this.zoomShown = progress;
		final float[] geo = geometry(style, state);
		if (this.plotDirty || progress < 1.0f || state != this.builtState || !Arrays.equals(geo, this.builtGeo)) {
			buildPlot(style, state, geo, progress);
			this.plotBuilds++;
			this.plotDirty = false;
			this.builtGeo = geo;
			this.builtState = state;
		}
		buildOverlay(style, state, geo);
		if (progress < 1.0f) {
			requestRedraw();
		}
	}

	/** 0 to 1 along the zoom, 1 when there is none; the animation time is read here. */
	private float zoomProgress(final Style style, final int state) {
		if (this.zoomFrom == null) {
			return 1.0f;
		}
		if (this.zoomPending) {
			this.zoomPending = false;
			this.zoomStart = ThemeManager.animationTime();
		}
		final float duration = style.number("zoom-duration", state, 300.0f);
		final float elapsed = (ThemeManager.animationTime() - this.zoomStart) / 1_000_000.0f;
		if (duration <= 0.0f || elapsed >= duration || !ThemeManager.isAnimations()) {
			this.zoomFrom = null;
			// the end state (final bands, labels) must be drawn once
			this.plotDirty = true;
			return 1.0f;
		}
		final float t = Math.max(0.0f, elapsed / duration);
		// ease in and out
		return t * t * (3.0f - 2.0f * t);
	}

	/** The sections to draw: the layout, or its mix with the previous one along a zoom. */
	private List<Section> drawn(final float progress) {
		final List<Section> target = sections();
		if (this.zoomFrom == null || progress >= 1.0f) {
			return target;
		}
		final Map<ChartNode, Section> before = new IdentityHashMap<>();
		for (final Section section : this.zoomFrom) {
			before.put(section.node, section);
		}
		final List<Section> out = new ArrayList<>();
		for (final Section section : target) {
			final Section old = before.remove(section.node);
			final Section mixed = section.copy();
			if (old == null) {
				mixed.alpha = progress;
			} else {
				mixed.alpha = old.alpha + (section.alpha - old.alpha) * progress;
				mixed.a0 = old.a0 + (section.a0 - old.a0) * progress;
				mixed.a1 = old.a1 + (section.a1 - old.a1) * progress;
				mixed.u0 = old.u0 + (section.u0 - old.u0) * progress;
				mixed.u1 = old.u1 + (section.u1 - old.u1) * progress;
			}
			out.add(mixed);
		}
		for (final Section old : before.values()) {
			final Section gone = old.copy();
			gone.alpha = old.alpha * (1.0f - progress);
			out.add(0, gone);
		}
		return out;
	}

	private void band(final CompositingDrawing target, final Section section, final float[] geo, final float gap, final Color color) {
		final float inner = geo[3] + section.u0 * geo[4];
		final float outer = Math.min(geo[2], geo[3] + section.u1 * geo[4]);
		final float width = outer - inner - gap;
		final float middle = (inner + outer) * 0.5f;
		final float span = section.a1 - section.a0;
		if (width < 1.0f || span * middle < 1.0f) {
			return;
		}
		final int steps = Math.max(2, (int) Math.ceil(span / 0.05f));
		final float[] xy = new float[(steps + 1) * 2];
		for (int iii = 0; iii <= steps; iii++) {
			final float[] at = point(geo, middle, section.a0 + span * iii / steps);
			xy[2 * iii] = at[0];
			xy[2 * iii + 1] = at[1];
		}
		target.setColor(color);
		target.polyline(xy, width, StrokeJoin.MITER, StrokeCap.BUTT);
	}

	private void buildPlot(final Style style, final int state, final float[] geo, final float progress) {
		this.plot.clear();
		this.labels.clear();
		for (final CompositingText text : this.labelTexts.values()) {
			text.clear();
		}
		this.labels.setFontSize(fontSize(style, state));
		final Color textColor = style.color("text-color", state, Color.GRAY);
		if (!hasData() && this.zoomFrom == null) {
			final String message = getEmptyText();
			final Vector2f measured = this.labels.calculateSize(message);
			print(this.labels, message, textColor, geo[0] - measured.x() * 0.5f, geo[1] - measured.y() * 0.5f);
			this.plot.flush();
			this.labels.flush();
			for (final CompositingText text : this.labelTexts.values()) {
				text.flush();
			}
			return;
		}
		final float gap = px(style.number("ring-gap", state, 2.0f));
		final List<Section> list = drawn(progress);
		for (final Section section : list) {
			band(this.plot, section, geo, gap, withAlpha(fill(section, style, state), section.alpha));
		}
		// the thin separators, in the colour of the background
		final Color separator = style.color("separator-color", state, Color.NONE);
		final float separatorWidth = px(style.number("separator-width", state, 1.5f));
		if (separatorWidth > 0.0f && separator.a() > 0.0f) {
			final Map<Group, Section> last = lastOfGroups(list);
			for (final Section section : list) {
				final float inner = geo[3] + section.u0 * geo[4] + gap * 0.5f;
				final float outer = Math.min(geo[2] + 1.0f, geo[3] + section.u1 * geo[4] - gap * 0.5f);
				if (outer <= inner) {
					continue;
				}
				for (int edge = 0; edge < 2; edge++) {
					final float angle = edge == 0 ? section.a0 : section.a1;
					if (edge == 1 && last.get(new Group(section.parent, section.ring, section.alpha)) != section) {
						continue;
					}
					final float[] from = point(geo, inner, angle);
					final float[] to = point(geo, outer, angle);
					this.plot.setColor(withAlpha(separator, section.alpha));
					this.plot.polyline(new float[] { from[0], from[1], to[0], to[1] }, separatorWidth, StrokeJoin.MITER,
							StrokeCap.BUTT);
				}
			}
		}
		// the centre: the node zoomed into, with its name and value
		final float radius = Math.max(0.0f, geo[3] - gap * 0.5f);
		if (radius > 0.0f && this.center != null) {
			disc(this.plot, style.color("centre-color", state, Color.NONE), geo[0], geo[1], radius);
			final float line = this.labels.calculateSize("Ag").y();
			final String name = this.center.getName();
			final String value = format(this.center.getValue());
			final float room = radius * 1.7f;
			final float nameWidth = this.labels.calculateSize(name).x();
			final float valueWidth = this.labels.calculateSize(value).x();
			final boolean showName = nameWidth <= room;
			final boolean showValue = valueWidth <= room;
			final float height = (showName ? line : 0.0f) + (showValue ? line : 0.0f);
			float y = geo[1] + height * 0.5f - line;
			if (showName) {
				print(this.labels, name, textColor, geo[0] - nameWidth * 0.5f, y);
				y -= line;
			}
			if (showValue) {
				print(this.labels, value, textColor, geo[0] - valueWidth * 0.5f, y);
			}
		}
		// the labels in the sections, only when settled and when they fit
		if (this.zoomFrom == null) {
			placeLabels(geo, style, state);
			for (final Section section : list) {
				final LabelPlacement place = section.label;
				if (place.orientation() == LabelOrientation.NONE) {
					continue;
				}
				final Color color = labelColor(fill(section, style, state), style, state);
				final CompositingText text = labelText(place.fontSize());
				final boolean turned = place.orientation() != LabelOrientation.STRAIGHT;
				if (turned) {
					text.setRotation(place.angle(), place.x(), place.y());
				}
				try {
					// the block of lines is centred on the box: two lines, or the name alone half a line lower
					final float top = place.withValue() ? place.y() : place.y() - place.lineHeight() * 0.5f;
					print(text, section.node.getName(), color, place.x() - place.nameWidth() * 0.5f, top);
					if (place.withValue()) {
						print(text, format(section.node.getValue()), color, place.x() - place.valueWidth() * 0.5f,
								top - place.lineHeight());
					}
				} finally {
					if (turned) {
						text.clearRotation();
					}
				}
			}
		}
		this.plot.flush();
		this.labels.flush();
		for (final CompositingText text : this.labelTexts.values()) {
			text.flush();
		}
	}

	/** The sections that share a parent, a ring and an opacity: the last of them closes the group with a separator. */
	private record Group(ChartNode parent, int ring, float alpha) {}

	/** The last section (the largest start) of each group, in one pass. */
	private static Map<Group, Section> lastOfGroups(final List<Section> list) {
		final Map<Group, Section> last = new HashMap<>();
		for (final Section section : list) {
			final Group group = new Group(section.parent, section.ring, section.alpha);
			final Section known = last.get(group);
			if (known == null || section.a0 > known.a0) {
				last.put(group, section);
			}
		}
		return last;
	}

	private void buildOverlay(final Style style, final int state, final float[] geo) {
		this.overlay.clear();
		this.overlayText.clear();
		this.overlayText.setFontSize(fontSize(style, state));
		final ChartNode shown = this.hover != null ? this.hover : this.selected;
		Section found = null;
		if (shown != null && this.zoomFrom == null) {
			for (final Section section : sections()) {
				if (section.node == shown) {
					found = section;
					break;
				}
			}
		}
		if (found == null) {
			this.overlay.flush();
			this.overlayText.flush();
			return;
		}
		band(this.overlay, found, geo, px(style.number("ring-gap", state, 2.0f)), style.color("highlight-color", state, Color.NONE));
		final List<String> lines = getTooltipLines(shown);
		final float pad = px(style.number("tooltip-padding", state, 8.0f));
		final float line = this.overlayText.calculateSize("Ag").y();
		float widest = 0.0f;
		for (final String one : lines) {
			widest = Math.max(widest, this.overlayText.calculateSize(one).x());
		}
		final float boxWidth = widest + 2 * pad;
		final float boxHeight = lines.size() * line + 2 * pad;
		final Vector2f anchor = this.hover != null ? new Vector2f(this.hoverX, this.hoverY) : middle(found, geo);
		final float gap = px(style.number("tooltip-gap", state, 10.0f));
		float boxX = anchor.x() + gap;
		if (boxX + boxWidth > this.size.x()) {
			boxX = anchor.x() - gap - boxWidth;
		}
		boxX = Math.max(0.0f, boxX);
		float boxY = anchor.y() - gap - boxHeight;
		if (boxY < 0.0f) {
			boxY = Math.min(this.size.y() - boxHeight, anchor.y() + gap);
		}
		boxY = Math.max(0.0f, boxY);
		this.overlay.setColor(style.color("tooltip-background", state, Color.BLACK));
		this.overlay.setPos(boxX, boxY);
		this.overlay.rectangleRadius(new Vector2f(boxX + boxWidth, boxY + boxHeight), px(style.number("tooltip-radius", state, 6.0f)));
		final Color text = style.color("tooltip-color", state, Color.WHITE);
		float y = boxY + boxHeight - pad - line;
		for (final String one : lines) {
			print(this.overlayText, one, text, boxX + pad, y);
			y -= line;
		}
		this.overlay.flush();
		this.overlayText.flush();
	}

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

	// ========================================================================
	// What the user does
	// ========================================================================

	/** Zoom to a node: an animation when the theme has animations, else a jump. */
	private void zoomTo(final ChartNode target) {
		if (target == this.center) {
			return;
		}
		// during a zoom the layout on screen is the mix of both ends: the next zoom starts from it, not from the target
		final List<Section> onScreen = this.zoomFrom != null ? drawn(this.zoomShown) : sections();
		this.zoomFrom = ThemeManager.isAnimations() ? onScreen : null;
		this.zoomShown = 0.0f;
		this.zoomPending = this.zoomFrom != null;
		this.center = target;
		this.sections = null;
		this.hover = null;
		requestPlot();
	}

	private boolean goUp() {
		if (this.center == null || this.center == this.root) {
			return false;
		}
		final ChartNode left = this.center;
		zoomTo(this.parents.get(left));
		this.selected = left;
		emit(SELECT, this.center);
		return true;
	}

	private void zoomIn(final ChartNode node) {
		this.selected = node;
		if (!node.isLeaf()) {
			zoomTo(node);
			this.selected = null;
		}
		emit(SELECT, node);
	}

	private void hoverBy(final ChartNode node, final float x, final float y) {
		if (node == this.hover && (node == null || (x == this.hoverX && y == this.hoverY))) {
			return;
		}
		this.hover = node;
		this.hoverX = x;
		this.hoverY = y;
		requestOverlay();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f local = relativePosition(event.pos());
		final boolean over = isInside(local);
		if (event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			hoverBy(null, 0.0f, 0.0f);
			return true;
		}
		if (event.inputId() == 0 || (event.inputId() == 1 && KeyStatus.move == event.status())) {
			final Section at = over ? sectionAt(local.x(), local.y()) : null;
			hoverBy(at == null ? null : at.node, local.x(), local.y());
			return over;
		}
		if (event.inputId() != 1 || !over) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status()) {
			requestFocus(FocusCause.POINTER);
			final Section at = sectionAt(local.x(), local.y());
			if (at != null) {
				zoomIn(at.node);
			} else if (inCentre(local.x(), local.y())) {
				goUp();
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
		final KeyKeyboard key = event.type();
		final Character typed = event.getChar();
		if (key == KeyKeyboard.CHARACTER && typed != null && (typed == BACKSPACE || typed == ESCAPE)) {
			return goUp();
		}
		if (!hasData()) {
			return false;
		}
		final List<Section> list = sections();
		Section current = null;
		for (final Section section : list) {
			if (section.node == this.selected) {
				current = section;
			}
		}
		if (key == KeyKeyboard.LEFT || key == KeyKeyboard.RIGHT || key == KeyKeyboard.UP || key == KeyKeyboard.DOWN) {
			Section next = null;
			if (current == null) {
				next = list.get(0);
			} else if (key == KeyKeyboard.LEFT || key == KeyKeyboard.RIGHT) {
				final int step = key == KeyKeyboard.LEFT ? -1 : 1;
				final List<Section> ring = new ArrayList<>();
				for (final Section section : list) {
					if (section.ring == current.ring) {
						ring.add(section);
					}
				}
				next = ring.get(Math.max(0, Math.min(ring.size() - 1, ring.indexOf(current) + step)));
			} else if (key == KeyKeyboard.UP) {
				next = current;
				for (final Section section : list) {
					if (section.node == current.parent) {
						next = section;
					}
				}
			} else {
				next = current;
				for (final Section section : list) {
					if (section.parent == current.node) {
						next = section;
						break;
					}
				}
			}
			if (next.node != this.selected) {
				this.selected = next.node;
				requestOverlay();
			}
			return true;
		}
		if (event.isEnter() && this.selected != null && current != null) {
			zoomIn(this.selected);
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
		requestRedraw();
	}

	/**
	 * Be told when the user chooses a section (click, centre, Enter, Backspace, Escape); never by a setter.
	 * @param listener called with the node
	 * @return this sunburst
	 */
	public Sunburst onSelect(final Consumer<ChartNode> listener) {
		subscribe(SELECT, listener);
		return this;
	}

	/**
	 * Fluent {@link #setRoot(ChartNode)}.
	 * @param root the tree
	 * @return this sunburst
	 */
	public Sunburst root(final ChartNode root) {
		setRoot(root);
		return this;
	}

	/**
	 * Fluent {@link #setRings(int)}.
	 * @param rings the number of rings, 1 to 4
	 * @return this sunburst
	 */
	public Sunburst rings(final int rings) {
		setRings(rings);
		return this;
	}

	/**
	 * Fluent {@link #setCenter(ChartNode)}.
	 * @param node the node to zoom to
	 * @return this sunburst
	 */
	public Sunburst center(final ChartNode node) {
		setCenter(node);
		return this;
	}

	/**
	 * Fluent {@link #setSelected(ChartNode)}.
	 * @param node the chosen node
	 * @return this sunburst
	 */
	public Sunburst selected(final ChartNode node) {
		setSelected(node);
		return this;
	}

	/**
	 * Fluent {@link #setValueFormat(DoubleFunction)}.
	 * @param format how a value is written
	 * @return this sunburst
	 */
	public Sunburst valueFormat(final DoubleFunction<String> format) {
		setValueFormat(format);
		return this;
	}

	/**
	 * Fluent {@link #setEmptyText(String)}.
	 * @param text the message without data
	 * @return this sunburst
	 */
	public Sunburst emptyText(final String text) {
		setEmptyText(text);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Sunburst borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Sunburst borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Sunburst background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Sunburst transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Sunburst border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Sunburst cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Sunburst padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Sunburst padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Sunburst padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Sunburst margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Sunburst margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Sunburst margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Sunburst onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Sunburst onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Sunburst id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Sunburst tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Sunburst tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Sunburst shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Sunburst visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Sunburst grow() {
		super.grow();
		return this;
	}

	@Override
	public Sunburst grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Sunburst stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Sunburst stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Sunburst align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Sunburst minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Sunburst minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Sunburst minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Sunburst maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Sunburst maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Sunburst maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Sunburst width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Sunburst height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Sunburst widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Sunburst heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Sunburst clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Sunburst clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Sunburst focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Sunburst tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Sunburst style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Sunburst disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Sunburst cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
