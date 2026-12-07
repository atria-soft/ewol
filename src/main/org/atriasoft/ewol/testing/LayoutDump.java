/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.testing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.internal.LayoutFacts;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * The layout of a widget tree as text, with the problems of the layout flagged: a way to check a page without
 * looking at a screenshot. One line per widget shown, indented by depth:
 * <pre>{@code
 * Class#name  x,y wxh  min wxh  "short text"  .styleClass [state]  FLAGS
 * }</pre>
 * <p>The numbers are integers in logical pixels (the pixels of the screen divided by the UI scale); {@code x,y} is
 * the origin of the widget in the window ({@code y} grows upward, as the layout does: the window's {@code y} is 0 at
 * its bottom edge, so the widgets at the top have the highest {@code y}) and {@code min wxh} the least size it needs.
 * {@code #name} is the id of the widget, {@code .styleClass} its style name when it has one, {@code [state]} its
 * style states ({@code hover}, {@code focused}, {@code disabled}...), and the text is cut at 40 characters. A hidden
 * widget is not listed: its parent says {@code (N hidden)}. The last line sums up: {@code N widgets, M problems}.</p>
 * <p>The flags, each followed by its detail in parentheses:</p>
 * <ul>
 * <li>{@code CUT}: smaller than its least size on an axis (a pixel of rounding is no cut);</li>
 * <li>{@code OUT(x,y,wxh)}: sticks out of its container's box (given), beyond 1 pixel (rounding); on an axis a
 * container scrolls ({@code Widget.scrollsHorizontally()}, {@code scrollsVertically()}: a scroll view, a list), the
 * content is not checked, nor the children of a container that stacks them ({@code Widget.childrenStack()}, except a
 * window: a stack, the panel of a drawer, the pages of a carousel while they slide);</li>
 * <li>{@code OVERLAP(Class#name)}: overlaps a shown sibling placed before it (one report per pair, on the later
 * sibling), except in a container meant to stack its children ({@code Widget.childrenStack()}: a {@code Stack}, the
 * layers of a window);</li>
 * <li>{@code TEXT(w>w)}: the text, as measured, is wider than its widget (in practice a widget capped by a maximum
 * size, as a widget that is too small is {@code CUT});</li>
 * <li>{@code CONTRAST(ratio)}: the text color against the nearest background below it reaches less than 4.5:1, or
 * 3:1 for a large text (18 points, or 14 points in bold; WCAG AA); only where both are known from the style; a
 * gradient is judged at its middle color; a disabled widget, a text with a gradient, a shadow or an outline, a markup
 * that sets a color, and a background image are skipped;</li>
 * <li>{@code FOCUS-HIDDEN}: the keyboard focus is on a widget that is hidden or out of the window.</li>
 * </ul>
 * <pre>{@code
 * final String dump = LayoutDump.of(ui.getWindow());
 * final String problems = LayoutDump.of(ui.getWindow(), true, -1);   // the widgets with a flag, each with its path
 * }</pre>
 */
public final class LayoutDump {
	/** The least ratio of contrast of a text (WCAG AA). */
	private static final float MIN_CONTRAST = Contrast.AA;
	/** The least ratio of contrast of a large text (WCAG AA): 18 points, or 14 points in bold. */
	private static final float MIN_CONTRAST_LARGE = 3.0f;
	private static final float LARGE_TEXT_SIZE = 18.0f;
	private static final float LARGE_BOLD_TEXT_SIZE = 14.0f;
	/** A pixel of rounding is no cut. */
	private static final float CUT_TOLERANCE = 1.0f;
	/**
	 * The one tolerance, in pixels of the screen, of the checks of a box against another (OUT, and the width of the
	 * text, TEXT): a widget sticking out by this much or less is inside its container (a pixel of rounding, as the
	 * layout check of {@code HeadlessUi.show} always accepted).
	 */
	private static final float OUT_TOLERANCE = 1.0f;
	/** An overlap thinner than this, in pixels, is two widgets that touch. */
	private static final float OVERLAP_TOLERANCE = 0.5f;
	private static final int TEXT_LIMIT = 40;

	/**
	 * A widget with a problem.
	 * @param widget the widget
	 * @param path its place: the names of the widgets from the root of the dump to it ({@code Window > Column > Label#id})
	 * @param flags its flags with their details ({@code CUT}, {@code OUT(0,0,800x600)}...)
	 * @param message the problem in words, in pixels of the screen, with the place the widget was built at
	 */
	public record Problem(Widget widget, String path, List<String> flags, String message) {
		/**
		 * @param name a flag name ({@code CUT}, {@code OUT}, {@code OVERLAP}, {@code TEXT}, {@code CONTRAST},
		 *        {@code FOCUS-HIDDEN})
		 * @return whether this widget has that flag
		 */
		public boolean has(final String name) {
			for (final String flag : this.flags) {
				if (flag.equals(name) || flag.startsWith(name + "(")) {
					return true;
				}
			}
			return false;
		}
	}

	private static final class Node {
		final Widget widget;
		final Node parent;
		final int depth;
		final LayoutFacts facts;
		final Vector2f origin;
		final Vector2f size;
		final Vector2f least;
		/** The opaque color under the content of this widget, null when not known. */
		final Color under;
		final List<Node> children = new ArrayList<>();
		final List<String> flags = new ArrayList<>();
		final List<String> reasons = new ArrayList<>();
		int hidden = 0;

		Node(final Widget widget, final Node parent, final int depth, final LayoutFacts facts, final Color under) {
			this.widget = widget;
			this.parent = parent;
			this.depth = depth;
			this.facts = facts;
			this.origin = widget.getOrigin();
			this.size = widget.getSize();
			this.least = widget.getMeasuredMinSize();
			this.under = under;
		}

		void flag(final String flag, final String reason) {
			this.flags.add(flag);
			this.reasons.add(reason);
		}
	}

	private LayoutDump() {}

	/**
	 * The layout of a widget and of everything shown in it, as text.
	 * @param root the widget (a window to see its pop-ups too)
	 * @return the lines, the last one the summary
	 */
	public static String of(final Widget root) {
		return of(root, false, -1);
	}

	/**
	 * The layout of a widget as text.
	 * @param root the widget (a window to see its pop-ups too)
	 * @param problemsOnly true to list only the widgets that have a flag, each on a line with its path
	 * @param maxDepth the deepest level listed (0 is the root), negative for all of them
	 * @return the lines, the last one the summary
	 */
	public static String of(final Widget root, final boolean problemsOnly, final int maxDepth) {
		return of(root, problemsOnly, maxDepth, List.of());
	}

	/**
	 * The layout of a widget as text, without some kinds of problems.
	 * @param root the widget (a window to see its pop-ups too)
	 * @param problemsOnly true to list only the widgets that have a flag, each on a line with its path
	 * @param maxDepth the deepest level listed (0 is the root), negative for all of them
	 * @param ignored the names of the flags to leave out ({@code CONTRAST}, {@code OVERLAP}...): not shown, not counted
	 * @return the lines, the last one the summary
	 */
	public static String of(final Widget root, final boolean problemsOnly, final int maxDepth,
			final Collection<String> ignored) {
		final float scale = Ewol.getUiScale();
		final Node tree = build(root, null, 0, baseColor());
		final List<Node> all = new ArrayList<>();
		flatten(tree, all);
		check(tree, all);
		dropIgnored(all, ignored);
		final List<Problem> focus = withoutIgnored(focusProblems(root, tree, all), ignored);
		final StringBuilder out = new StringBuilder();
		int shown = 0;
		int problems = 0;
		int deeper = 0;
		for (final Node node : all) {
			if (maxDepth >= 0 && node.depth > maxDepth) {
				deeper++;
				continue;
			}
			shown++;
			if (!node.flags.isEmpty()) {
				problems++;
			}
			if (problemsOnly && node.flags.isEmpty()) {
				continue;
			}
			if (problemsOnly) {
				out.append(pathOf(node)).append("  ");
			} else {
				out.append("  ".repeat(node.depth)).append(label(node.widget)).append("  ");
			}
			out.append(line(node, scale)).append('\n');
		}
		for (final Problem problem : focus) {
			problems++;
			out.append(problem.path()).append("  ").append(String.join(" ", problem.flags())).append('\n');
		}
		out.append(shown).append(" widgets, ").append(problems).append(" problems");
		if (deeper > 0) {
			out.append(" (").append(deeper).append(" deeper than level ").append(maxDepth).append(" not listed)");
		}
		return out.toString();
	}

	/**
	 * The widgets of a tree that have a flag, with the focus on a hidden widget.
	 * @param root the widget (a window to see its pop-ups too)
	 * @return the problems, in the order of the tree (none for a clean layout)
	 */
	public static List<Problem> problems(final Widget root) {
		return problems(root, List.of());
	}

	/**
	 * The widgets of a tree that have a flag, without some kinds of problems.
	 * @param root the widget (a window to see its pop-ups too)
	 * @param ignored the names of the flags to leave out ({@code CONTRAST}, {@code OVERLAP}...)
	 * @return the problems, in the order of the tree
	 */
	public static List<Problem> problems(final Widget root, final Collection<String> ignored) {
		final Node tree = build(root, null, 0, baseColor());
		final List<Node> all = new ArrayList<>();
		flatten(tree, all);
		check(tree, all);
		dropIgnored(all, ignored);
		final List<Problem> out = new ArrayList<>();
		for (final Node node : all) {
			if (!node.flags.isEmpty()) {
				out.add(new Problem(node.widget, pathOf(node), List.copyOf(node.flags), message(node)));
			}
		}
		out.addAll(withoutIgnored(focusProblems(root, tree, all), ignored));
		return out;
	}

	private static boolean isFlag(final String flag, final String name) {
		return flag.equals(name) || flag.startsWith(name + "(");
	}

	private static boolean isIgnored(final String flag, final Collection<String> ignored) {
		for (final String name : ignored) {
			if (isFlag(flag, name)) {
				return true;
			}
		}
		return false;
	}

	private static void dropIgnored(final List<Node> all, final Collection<String> ignored) {
		if (ignored.isEmpty()) {
			return;
		}
		for (final Node node : all) {
			for (int iii = node.flags.size() - 1; iii >= 0; iii--) {
				if (isIgnored(node.flags.get(iii), ignored)) {
					node.flags.remove(iii);
					node.reasons.remove(iii);
				}
			}
		}
	}

	private static List<Problem> withoutIgnored(final List<Problem> problems, final Collection<String> ignored) {
		final List<Problem> out = new ArrayList<>();
		for (final Problem problem : problems) {
			boolean kept = false;
			for (final String flag : problem.flags()) {
				kept |= !isIgnored(flag, ignored);
			}
			if (kept) {
				out.add(problem);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ the tree

	private static Color baseColor() {
		return ThemeManager.color("background", Color.WHITE);
	}

	private static Node build(final Widget widget, final Node parent, final int depth, final Color outside) {
		final LayoutFacts facts = WidgetInternals.layoutFacts(widget);
		// the color under the content of this widget: its own background over the one of its container; unknown (null)
		// under an image, until a widget draws an opaque background
		Color under = outside;
		if (facts.imageBackground()) {
			under = null;
		} else if (facts.background() != null) {
			if (under != null) {
				under = Contrast.over(facts.background(), under);
			} else if (facts.background().a() >= 1.0f) {
				under = facts.background();
			}
		}
		final Node node = new Node(widget, parent, depth, facts, under);
		for (final Widget child : WidgetInternals.treeChildren(widget)) {
			if (child == null) {
				continue;
			}
			if (!child.isVisible()) {
				node.hidden++;
				continue;
			}
			node.children.add(build(child, node, depth + 1, under));
		}
		return node;
	}

	private static void flatten(final Node node, final List<Node> out) {
		out.add(node);
		for (final Node child : node.children) {
			flatten(child, out);
		}
	}

	// ------------------------------------------------------------------ the checks

	private static void check(final Node root, final List<Node> all) {
		final Widget focused = focusedWidget();
		for (final Node node : all) {
			checkCut(node);
			checkOut(node);
			checkOverlap(node);
			checkText(node);
			checkContrast(node);
			if (node.widget == focused) {
				checkFocusOut(node, root);
			}
		}
	}

	private static void checkCut(final Node node) {
		// the window is the screen: its size is given, what it holds is judged against it
		if (node.parent == null && node.widget instanceof Window) {
			return;
		}
		if (node.size.x() + CUT_TOLERANCE < node.least.x() || node.size.y() + CUT_TOLERANCE < node.least.y()) {
			node.flag("CUT", "is " + number(node.size.x()) + "x" + number(node.size.y()) + ", it needs "
					+ number(node.least.x()) + "x" + number(node.least.y()));
		}
	}

	private static void checkOut(final Node node) {
		final Node parent = node.parent;
		if (parent == null || node.size.x() <= 0 || node.size.y() <= 0) {
			return;
		}
		// what a scroll view holds is moved by the scroll, with everything inside it: no area is checked there
		final boolean[] scrolls = new boolean[] { false, false };
		for (Node up = parent; up != null; up = up.parent) {
			scrolls[0] |= up.facts.scrollsX();
			scrolls[1] |= up.facts.scrollsY();
		}
		// the layers of a stack are placed by it, on purpose (the layers of a window are judged against the window)
		if (parent.facts.stacksChildren() && !(parent.widget instanceof Window)) {
			return;
		}
		final float px = parent.origin.x();
		final float py = parent.origin.y();
		final float pw = parent.size.x();
		final float ph = parent.size.y();
		final boolean outX = !scrolls[0] && (node.origin.x() + OUT_TOLERANCE < px
				|| node.origin.x() + node.size.x() > px + pw + OUT_TOLERANCE);
		final boolean outY = !scrolls[1] && (node.origin.y() + OUT_TOLERANCE < py
				|| node.origin.y() + node.size.y() > py + ph + OUT_TOLERANCE);
		if (outX || outY) {
			final String area = parent.parent == null && parent.widget instanceof Window ? "the window" : label(parent.widget);
			node.flag("OUT(" + logical(px) + "," + logical(py) + "," + logical(pw) + "x" + logical(ph) + ")",
					"sticks out of " + area + " (" + number(pw) + "x" + number(ph) + " at " + number(px) + "," + number(py)
							+ "): it is " + number(node.size.x()) + "x" + number(node.size.y()) + " at " + number(node.origin.x())
							+ "," + number(node.origin.y()));
		}
	}

	private static void checkOverlap(final Node node) {
		final Node parent = node.parent;
		if (parent == null || parent.facts.stacksChildren() || node.size.x() <= 0 || node.size.y() <= 0) {
			return;
		}
		// one report per pair: on the later sibling, about the ones before it
		for (final Node other : parent.children) {
			if (other == node) {
				break;
			}
			if (other.size.x() <= 0 || other.size.y() <= 0) {
				continue;
			}
			final float overlapX = Math.min(node.origin.x() + node.size.x(), other.origin.x() + other.size.x())
					- Math.max(node.origin.x(), other.origin.x());
			final float overlapY = Math.min(node.origin.y() + node.size.y(), other.origin.y() + other.size.y())
					- Math.max(node.origin.y(), other.origin.y());
			if (overlapX > OVERLAP_TOLERANCE && overlapY > OVERLAP_TOLERANCE) {
				node.flag("OVERLAP(" + label(other.widget) + ")", "overlaps " + label(other.widget) + " by "
						+ number(overlapX) + "x" + number(overlapY));
			}
		}
	}

	private static void checkText(final Node node) {
		final float width = node.facts.textWidth();
		if (width < 0 || node.size.x() <= 0) {
			return;
		}
		// a cut widget says it already
		if (node.flags.contains("CUT")) {
			return;
		}
		if (width > node.size.x() + OUT_TOLERANCE) {
			node.flag("TEXT(" + logical(width) + ">" + logical(node.size.x()) + ")", "its text is " + number(width)
					+ " wide, the widget " + number(node.size.x()));
		}
	}

	private static void checkContrast(final Node node) {
		final Color text = node.facts.textColor();
		if (text == null || node.under == null || node.widget.isDisabled() || node.facts.text() == null
				|| node.facts.text().isBlank()) {
			return;
		}
		final float ratio = Contrast.ratio(Contrast.over(text, node.under), node.under);
		final boolean large = node.facts.textSize() >= LARGE_TEXT_SIZE
				|| node.facts.textBold() && node.facts.textSize() >= LARGE_BOLD_TEXT_SIZE;
		final float least = large ? MIN_CONTRAST_LARGE : MIN_CONTRAST;
		if (ratio < least) {
			node.flag("CONTRAST(" + String.format(Locale.ROOT, "%.2f", ratio) + ")", "its text has a contrast of "
					+ String.format(Locale.ROOT, "%.2f", ratio) + ":1 on its background, " + least + ":1 is the least"
					+ (large ? " for a large text" : ""));
		}
	}

	private static void checkFocusOut(final Node node, final Node root) {
		if (root.size.x() <= 0 || node.size.x() <= 0) {
			return;
		}
		final boolean inside = node.origin.x() < root.origin.x() + root.size.x() && node.origin.x() + node.size.x() > root.origin.x()
				&& node.origin.y() < root.origin.y() + root.size.y() && node.origin.y() + node.size.y() > root.origin.y();
		if (!inside) {
			node.flag("FOCUS-HIDDEN", "the focus is on this widget, which is out of the window");
		}
	}

	private static Widget focusedWidget() {
		final EwolContext context = EwolContext.getContext();
		return context == null ? null : context.getFocusedWidget();
	}

	/** The focus on a widget of the tree that is hidden (itself or a container): it is not in the nodes. */
	private static List<Problem> focusProblems(final Widget root, final Node tree, final List<Node> all) {
		final List<Problem> out = new ArrayList<>();
		final Widget focused = focusedWidget();
		if (focused == null) {
			return out;
		}
		final List<Widget> chain = new ArrayList<>();
		Widget up = focused;
		while (up != null && up != root) {
			chain.add(0, up);
			up = WidgetInternals.parentOf(up);
		}
		if (up != root) {
			return out;
		}
		final StringBuilder path = new StringBuilder(label(root));
		boolean hidden = false;
		for (final Widget widget : chain) {
			path.append(" > ").append(label(widget));
			hidden |= !widget.isVisible();
		}
		if (hidden) {
			out.add(new Problem(focused, path.toString(), List.of("FOCUS-HIDDEN"),
					path + " has the focus and is hidden (itself or a container of it)"));
		}
		return out;
	}

	// ------------------------------------------------------------------ the text

	/** {@code Class} or {@code Class#id}. */
	static String label(final Widget widget) {
		Class<?> type = widget.getClass();
		while (type.getSimpleName().isEmpty() && type.getSuperclass() != null) {
			type = type.getSuperclass();
		}
		final String id = widget.getId();
		return id == null || id.isEmpty() ? type.getSimpleName() : type.getSimpleName() + "#" + id;
	}

	private static String pathOf(final Node node) {
		final List<String> names = new ArrayList<>();
		for (Node up = node; up != null; up = up.parent) {
			names.add(0, label(up.widget));
		}
		return String.join(" > ", names);
	}

	private static String message(final Node node) {
		final StringBuilder out = new StringBuilder(pathOf(node));
		final StackTraceElement where = node.widget.getSourceLocation();
		if (where != null) {
			out.append(" (built at ").append(where.getFileName()).append(':').append(where.getLineNumber()).append(')');
		}
		out.append(' ').append(String.join("; ", node.reasons));
		return out.toString();
	}

	private static String line(final Node node, final float scale) {
		final StringBuilder out = new StringBuilder();
		out.append(logical(node.origin.x(), scale)).append(',').append(logical(node.origin.y(), scale)).append(' ')
				.append(logical(node.size.x(), scale)).append('x').append(logical(node.size.y(), scale));
		out.append("  min ").append(logical(node.least.x(), scale)).append('x').append(logical(node.least.y(), scale));
		final String text = node.facts.text();
		if (text != null && !text.isEmpty()) {
			out.append("  \"").append(shorten(text)).append('"');
		}
		final String style = node.widget.getStyleName();
		if (style != null && !style.isEmpty()) {
			out.append("  .").append(style);
		}
		final String state = stateOf(node.widget);
		if (!state.isEmpty()) {
			out.append(' ').append(state);
		}
		if (node.hidden > 0) {
			out.append("  (").append(node.hidden).append(" hidden)");
		}
		if (!node.flags.isEmpty()) {
			out.append("  ").append(String.join(" ", node.flags));
		}
		return out.toString();
	}

	private static String stateOf(final Widget widget) {
		final int bits = widget.getStyleState();
		final List<String> names = new ArrayList<>();
		for (int bit = 1; bit <= StyleState.DROP_REFUSED; bit <<= 1) {
			if ((bits & bit) != 0) {
				names.add(StyleState.toName(bit));
			}
		}
		if (widget.isFocused() && (bits & StyleState.FOCUSED) == 0) {
			names.add("focus");
		}
		return names.isEmpty() ? "" : "[" + String.join(",", names) + "]";
	}

	private static String shorten(final String text) {
		final String flat = text.replace("\n", "\\n");
		return flat.length() > TEXT_LIMIT ? flat.substring(0, TEXT_LIMIT) + "..." : flat;
	}

	private static String logical(final float pixels) {
		return String.valueOf(Math.round(pixels / Ewol.getUiScale()));
	}

	private static String logical(final float pixels, final float scale) {
		return String.valueOf(Math.round(pixels / scale));
	}

	private static String number(final float value) {
		if (value == Math.rint(value)) {
			return String.valueOf((long) value);
		}
		return String.format(Locale.ROOT, "%.1f", value);
	}
}
