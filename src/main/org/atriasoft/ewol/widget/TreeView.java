/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.TranslatedText;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A tree of {@link TreeNode}s the user expands, collapses and selects; with {@link #column columns}, a tree table.
 * <pre>{@code
 * final TreeNode<File> root = new TreeNode<>(null, "Files");
 * root.addChild(new TreeNode<>(file, file.getName(), true));         // true: a leaf
 * TreeView.create(root).showRoot(false).onSelect(node -> open(node.getData()));
 * }</pre>
 *
 * <p>The tree is a {@link TreeNode} model: a change of a node of the tree (a child added or removed, a label, an
 * expanded state) redraws the view by itself.</p>
 *
 * <p>Events (the user's actions; the setters never emit): {@link #SELECT} ({@link #onSelect}), {@link #ACTIVATE}
 * ({@link #onActivate}, a double click or Enter), {@link #EXPAND} ({@link #onExpand}), {@link #COLLAPSE}
 * ({@link #onCollapse}) and {@link #COLUMN_ACTION} ({@link #onColumnAction}). The listeners of the {@code onX}
 * methods get the nodes with their type: {@code TreeView<File>} gives {@code TreeNode<File>}.</p>
 *
 * @param <T> the type of the data of the nodes
 */
public final class TreeView<T> extends ScrollableWidget {
	private static final Logger LOGGER = LoggerFactory.getLogger(TreeView.class);

	// ========================
	// Constants
	// ========================
	private static final float INDENT_WIDTH = 20.0f;
	private static final float CHEVRON_SIZE = 10.0f;
	private static final float CHEVRON_MARGIN = 4.0f;
	private static final float ROW_PADDING_Y = 2.0f;
	private static final float ROW_PADDING_X = 2.0f;
	/** How far the column separators of the header stay from its top and bottom. */
	private static final float HEADER_SEPARATOR_INSET = 5.0f;
	/** The width of the arrow of a sorted column: the style number {@code sort-arrow-size}. */
	private static final float SORT_ARROW_SIZE = 10.0f;
	/** The room around the arrow of a sorted column, beside the text and at the border: {@code sort-arrow-gap}. */
	private static final float SORT_ARROW_GAP = 6.0f;

	// ========================
	// Compositing objects
	// ========================
	private final CompositingGC compositingDrawing;
	private final CompositingText compositingText;

	// ========================
	// Events
	// ========================
	/**
	 * The user changed the choice (never a setter): the node he acted on. In a view of many choices a Ctrl+click can
	 * have taken that node out of the choice: read {@link #getSelectedNodes()} for what is chosen.
	 */
	public static final WidgetEvent<TreeNode<?>> SELECT = WidgetEvent.of(TreeView.class, "SELECT");
	/** The user expanded a node: the node. */
	public static final WidgetEvent<TreeNode<?>> EXPAND = WidgetEvent.of(TreeView.class, "EXPAND");
	/** The user collapsed a node: the node. */
	public static final WidgetEvent<TreeNode<?>> COLLAPSE = WidgetEvent.of(TreeView.class, "COLLAPSE");
	/** The user activated a node (double click, Enter): the node. */
	public static final WidgetEvent<TreeNode<?>> ACTIVATE = WidgetEvent.of(TreeView.class, "ACTIVATE");
	/** The user clicked the action of a column: the node and the column. */
	public static final WidgetEvent<TreeColumnAction<?>> COLUMN_ACTION = WidgetEvent.of(TreeView.class,
			"COLUMN_ACTION");
	/** The user moved a node by drag and drop ({@link #setReorderable(boolean)}). */
	public static final WidgetEvent<Move> MOVE = WidgetEvent.of(TreeView.class, "MOVE");
	/** The user clicked the header of a {@link TreeColumn#isSortable() sortable} column: its index. */
	public static final WidgetEvent<Integer> HEADER_CLICK = WidgetEvent.of(TreeView.class, "HEADER_CLICK");

	/**
	 * A node the user moved.
	 * @param node the node
	 * @param fromParent its parent before
	 * @param fromIndex its index in that parent before
	 * @param toParent its parent now
	 * @param toIndex its index in that parent now
	 */
	public record Move(
			TreeNode<?> node,
			TreeNode<?> fromParent,
			int fromIndex,
			TreeNode<?> toParent,
			int toIndex) {}

	// ========================
	// Data model
	// ========================
	private TreeNode<T> rootNode;
	private boolean showRoot = true;

	// ========================
	// Column model
	// ========================
	private final List<TreeColumn> columns = new ArrayList<>();
	/** The column drawn while the application gave none ({@link #column}): the label of each node, the whole width. */
	private final TreeColumn implicitColumn = new TreeColumn("", 0, defaultLabelRenderer());

	// ========================
	// Flattened visible rows
	// ========================
	private final List<TreeNode<?>> visibleRows = new ArrayList<>();

	// ========================
	// Selection
	// ========================
	/** The node the keys move from (the last chosen one); the selection is {@link #selection}. */
	private TreeNode<T> selectedNode;
	/** The nodes chosen: the lead alone, or many when {@link #multiSelect}. */
	private final Set<TreeNode<?>> selection = new LinkedHashSet<>();
	/** The node a Shift range starts from. */
	private TreeNode<?> anchor;
	private boolean multiSelect = false;
	/** A list without hierarchy: no chevron nor indent in the first column. */
	private boolean flat = false;
	private boolean hoverRows = false;
	private int hoverRow = -1;
	private String emptyText = null;
	/** The width in pixels of the screen of each column drawn, from {@link #computeWidths()}. */
	private float[] columnWidths = new float[0];
	/** The node {@link #scrollToNode(TreeNode)} asked to show, until the view is drawn with a height. */
	private TreeNode<T> scrollTarget;
	private TreeNode<T> scrollAlso;
	/** A cell editor of the {@link Table} holds the keyboard: a press on a scrollbar scrolls and does not take it. */
	private boolean focusHeldByEditor = false;
	/** The column {@link #scrollToColumn(int)} asked to show, -1 for none. */
	private int scrollColumn = -1;
	private boolean selectionFromKeyboard = false;
	/** Shift is held on the key being handled: the move extends the choice from the anchor. */
	private boolean extendWithKey = false;

	// ========================
	// Color theming
	// ========================
	// Colors: the theme's "TreeView" style (text, background1, background2, selected, chevron,
	// headerBg, headerText, indentGuide, indentGuideHover)

	// ========================
	// Row metrics
	// ========================
	private float rowHeight = 0.0f;
	private boolean showHeaders = true;
	private boolean showAlternateRowBackground = false;
	private float headerHeight = 0.0f;

	// ========================
	// Column resize state
	// ========================
	private static final float COLUMN_RESIZE_ZONE = 5.0f;
	private int resizingColumnIndex = -1;
	private float resizeDragStartX = 0.0f;
	private float resizeDragStartWidth = 0.0f;
	/** Whether the pointer went past {@link #COLUMN_DRAG_THRESHOLD} since it went down on the border: before, a click. */
	private boolean resizeDragMoved = false;
	/** How far the pointer goes, in logical pixels, before a press on a border is a drag (not a double click). */
	private static final float COLUMN_DRAG_THRESHOLD = 3.0f;
	private static final float COLUMN_MIN_WIDTH = 30.0f;

	// ========================
	// Indent guide hover state
	// ========================
	private int hoveredGuideDepth = -1;
	private int hoveredGuideParentRowIndex = -1;

	// ========================
	// Drag and drop
	// ========================
	private boolean reorderable = false;
	/** The node a drag started from. */
	private TreeNode<T> dragNode;
	/** Where a drop goes: the parent (null for none), the index in it (counted without the node), the mark. */
	private TreeNode<T> dropParent;
	private int dropIndex = -1;
	private DropTarget.Mark dropMark;

	public TreeView() {
		this.compositingDrawing = new CompositingGC();
		this.compositingText = new CompositingText();
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		this.limitScrolling = new Vector2f(1.0f, 1.0f);
		setScrollingSize(80);
		setMaxClickCount(2);
	}

	/** The width of one level of the tree in pixels of the screen: the style number "indent" (logical pixels). */
	private float indentPx() {
		return px(getStyle().number("indent", getStyleState(), INDENT_WIDTH));
	}

	/** The width of the arrow of a sorted column in pixels of the screen: the style number "sort-arrow-size". */
	private float sortArrowSizePx() {
		return px(getStyle().number("sort-arrow-size", getStyleState(), SORT_ARROW_SIZE));
	}

	/** The room around the arrow of a sorted column in pixels of the screen: the style number "sort-arrow-gap". */
	private float sortArrowGapPx() {
		return px(getStyle().number("sort-arrow-gap", getStyleState(), SORT_ARROW_GAP));
	}

	/**
	 * A color of the widget's theme style.
	 * @param key name of the color in the style
	 * @param fallback color when the theme has none
	 * @return the color
	 */
	private Color themeColor(final String key, final Color fallback) {
		return getStyle().color(key, getStyleState(), fallback);
	}

	// ========================================================================
	// Data model
	// ========================================================================

	/**
	 * Show a tree. The view follows the changes of its nodes by itself. The selection is kept when it is a node of
	 * the new tree (dropped otherwise), without {@link #SELECT}.
	 * @param root the root of the tree, null for none
	 */
	public void setRootNode(final TreeNode<T> root) {
		if (this.rootNode == root) {
			return;
		}
		if (this.rootNode != null) {
			this.rootNode.detachView(this);
		}
		this.rootNode = root;
		if (root != null) {
			root.attachView(this);
		}
		dropSelectionOutOfTree();
		requestRedraw();
	}

	public TreeNode<T> getRootNode() {
		return this.rootNode;
	}

	/** A node of the tree changed (a child, a label, a state): drop a selection taken out of it, redraw. */
	void onModelChanged() {
		dropSelectionOutOfTree();
		requestRedraw();
	}

	private void dropSelectionOutOfTree() {
		if (this.selectedNode != null && !isInTree(this.selectedNode)) {
			this.selectedNode = null;
		}
		if (this.anchor != null && !isInTree(this.anchor)) {
			this.anchor = null;
		}
		if (!this.selection.isEmpty()) {
			this.selection.removeIf(node -> !isInTree(node));
		}
	}

	/** Whether a node is the root or below it. */
	private boolean isInTree(final TreeNode<?> node) {
		for (TreeNode<?> up = node; up != null; up = up.getParent()) {
			if (up == this.rootNode) {
				return true;
			}
		}
		return false;
	}

	// ========================================================================
	// Column management
	// ========================================================================

	public void addColumn(final TreeColumn column) {
		this.columns.add(column);
		requestRedraw();
	}

	public void clearColumns() {
		this.columns.clear();
		requestRedraw();
	}

	public List<TreeColumn> getColumns() {
		return Collections.unmodifiableList(this.columns);
	}

	// ========================================================================
	// Selection
	// ========================================================================

	public TreeNode<T> getSelectedNode() {
		return this.selectedNode;
	}

	/**
	 * Select a node, from the code ({@link #SELECT} is not emitted). Before {@link #setRootNode(TreeNode)}, the node
	 * is kept and selected when the tree that holds it is shown.
	 * @param node a node of the tree, null to select none
	 * @throws IllegalArgumentException for a node that is not in the tree shown
	 */
	public void setSelectedNode(final TreeNode<T> node) {
		if (node != null && this.rootNode != null && !isInTree(node)) {
			throw new IllegalArgumentException("TreeView.setSelectedNode(\"" + node.getLabel()
					+ "\"): the node is not in the tree shown; add it to the tree (addChild) first");
		}
		if (this.selectedNode != node || this.selection.size() != (node == null ? 0 : 1)) {
			this.selectedNode = node;
			this.anchor = node;
			this.selection.clear();
			if (node != null) {
				this.selection.add(node);
			}
			requestRedraw();
		}
	}

	/** @return the nodes chosen, in the order of the choice (the lead node last for a list chosen by clicks) */
	public List<TreeNode<T>> getSelectedNodes() {
		final List<TreeNode<T>> out = new ArrayList<>(this.selection.size());
		for (final TreeNode<?> node : this.selection) {
			@SuppressWarnings("unchecked")
			final TreeNode<T> typed = (TreeNode<T>) node;
			out.add(typed);
		}
		return out;
	}

	/**
	 * Choose nodes, from the code ({@link #SELECT} is not emitted). With a view of a single choice only the first is kept.
	 * @param nodes nodes of the tree, empty to choose none
	 * @throws IllegalArgumentException for a node that is not in the tree shown
	 */
	public void setSelectedNodes(final Collection<? extends TreeNode<T>> nodes) {
		// every node is checked before the choice changes
		final List<TreeNode<T>> chosen = new ArrayList<>(nodes.size());
		for (final TreeNode<T> node : nodes) {
			if (node == null) {
				throw new IllegalArgumentException("TreeView.setSelectedNodes: a node is null");
			}
			if (this.rootNode != null && !isInTree(node)) {
				throw new IllegalArgumentException("TreeView.setSelectedNodes(\"" + node.getLabel()
						+ "\"): the node is not in the tree shown; add it to the tree (addChild) first");
			}
			chosen.add(node);
		}
		this.selection.clear();
		TreeNode<T> last = null;
		for (final TreeNode<T> node : chosen) {
			if (!this.multiSelect && !this.selection.isEmpty()) {
				break;
			}
			this.selection.add(node);
			last = node;
		}
		this.selectedNode = last;
		this.anchor = last;
		requestRedraw();
	}

	/** @return whether Ctrl and Shift choose many nodes (false: a single choice) */
	public boolean isMultiSelect() {
		return this.multiSelect;
	}

	/**
	 * Let the user choose many nodes: Ctrl+click toggles one, Shift+click and Shift+arrows choose a range, Ctrl+A all.
	 * Going back to a single choice keeps the lead node.
	 * @param multiSelect true for many
	 */
	public void setMultiSelect(final boolean multiSelect) {
		this.multiSelect = multiSelect;
		if (!multiSelect && this.selection.size() > 1) {
			this.selection.clear();
			if (this.selectedNode != null) {
				this.selection.add(this.selectedNode);
			}
			requestRedraw();
		}
	}

	/** @return whether the view is a list without hierarchy (no chevron nor indent) */
	public boolean isFlat() {
		return this.flat;
	}

	/**
	 * A list without hierarchy: the first column is a column like the others (no chevron, no indent). Give it a root
	 * that is not shown ({@link #setShowRoot(boolean) showRoot(false)}) holding the rows.
	 * @param flat true for a list
	 */
	public void setFlat(final boolean flat) {
		if (this.flat != flat) {
			this.flat = flat;
			requestRedraw();
		}
	}

	/** @return whether the row under the pointer is highlighted */
	public boolean isHoverRows() {
		return this.hoverRows;
	}

	/**
	 * Highlight the row under the pointer (the theme's {@code hover} color).
	 * @param hoverRows true to highlight
	 */
	public void setHoverRows(final boolean hoverRows) {
		if (this.hoverRows != hoverRows) {
			this.hoverRows = hoverRows;
			this.hoverRow = -1;
			requestRedraw();
		}
	}

	/** @return the text shown while the view has no row, null for none */
	public String getEmptyText() {
		return this.emptyText;
	}

	/**
	 * The text shown in the middle of the view while it has no row.
	 * @param emptyText a text or a {@code _T{key}}, null for none
	 */
	public void setEmptyText(final String emptyText) {
		this.emptyText = emptyText;
		requestRedraw();
	}

	/**
	 * Whether the selection that {@link #SELECT} announces now was moved by a key (arrows, Page Up/Down, Home, End), not
	 * by a click: an application that does something heavy on a selection can wait for the arrows to stop. Only true
	 * while the select event is being delivered.
	 * @return true while a select event comes from the keyboard
	 */
	public boolean isSelectionFromKeyboard() {
		return this.selectionFromKeyboard;
	}

	/**
	 * Whether the row of a node is wholly inside the view now (as scrolled at the last drawing).
	 * @param node a node of the tree
	 * @return false when the node has no row (a node above it is collapsed) or its row is cut or out of view
	 */
	public boolean isNodeShown(final TreeNode<T> node) {
		final int row = this.visibleRows.indexOf(node);
		if (row < 0 || this.size.y() <= 0.0f) {
			return false;
		}
		final float rowHeightNow = effectiveRowHeight();
		final float view = rowsViewHeight(rowHeightNow);
		final float top = row * rowHeightNow;
		return top >= this.scrollOrigin.y() && top + rowHeightNow <= this.scrollOrigin.y() + view;
	}

	/** The height the horizontal scrollbar takes at the bottom of the view, 0 when it is not drawn. */
	private float horizontalBarHeight() {
		return this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0.0f ? scrollbarInset() + px(SCROLLBAR_WIDTH) : 0.0f;
	}

	/** The height in which the rows are seen: under the header, above the horizontal scrollbar. */
	private float rowsViewHeight(final float rowHeightNow) {
		return this.size.y() - headerHeightNow(rowHeightNow) - horizontalBarHeight();
	}

	/**
	 * The rectangle of a cell in the window, for a {@link Table} that puts an editor over it.
	 * @param node a node of the tree
	 * @param column the index of the column
	 * @return x, y (the bottom left corner), width and height, in pixels of the screen, of the part of the cell that is
	 *         shown (a row half cut by the scroll gives its visible half); null when the row is wholly out of the view or
	 *         the column is out of it
	 */
	float[] cellBounds(final TreeNode<?> node, final int column) {
		return cellRect(node, column, true);
	}

	/**
	 * Where a cell lies, as {@link #cellBounds(TreeNode, int)} but with the whole height of a row that the scroll cuts:
	 * an editor is placed on it and clipped by {@link #rowsArea()}.
	 * @param node a node of the tree
	 * @param column the index of the column
	 * @return x, y, width and height, null when the row is wholly out of the view or the column is out of it
	 */
	float[] cellFrame(final TreeNode<?> node, final int column) {
		return cellRect(node, column, false);
	}

	/**
	 * The part of the view that shows rows (under the header, left of the vertical scrollbar, above the horizontal one).
	 * @return x, y (the bottom left corner), width and height, in pixels of the screen
	 */
	float[] rowsArea() {
		final float rowHeightNow = effectiveRowHeight();
		final float view = Math.max(0.0f, rowsViewHeight(rowHeightNow));
		final float bar = scrollbarShown() == 1 ? scrollbarInset() + px(SCROLLBAR_WIDTH) : 0.0f;
		final float bottomBar = Math.min(horizontalBarHeight(), Math.max(0.0f, this.size.y() - headerHeightNow(rowHeightNow)));
		return new float[] { this.origin.x(), this.origin.y() + bottomBar, Math.max(0.0f, this.size.x() - bar), view };
	}

	private float[] cellRect(final TreeNode<?> node, final int column, final boolean clipRow) {
		final int row = this.visibleRows.indexOf(node);
		if (row < 0 || column < 0 || column >= this.columns.size() || this.size.y() <= 0.0f) {
			return null;
		}
		final float rowHeightNow = effectiveRowHeight();
		// the rows start under the header; they are seen down to the top of the horizontal scrollbar
		final float rowsTop = this.size.y() - headerHeightNow(rowHeightNow);
		final float bottomBar = horizontalBarHeight();
		final float view = rowsTop - bottomBar;
		final float top = row * rowHeightNow;
		if (view <= 0.0f || top + rowHeightNow <= this.scrollOrigin.y() || top >= this.scrollOrigin.y() + view) {
			return null;
		}
		computeWidths();
		float left = -this.scrollOrigin.x();
		for (int index = 0; index < column; index++) {
			left += this.columnWidths[index];
		}
		// the editor never covers the vertical scrollbar
		final float bar = scrollbarShown() == 1 ? scrollbarInset() + px(SCROLLBAR_WIDTH) : 0.0f;
		final float right = Math.min(left + this.columnWidths[column], this.size.x() - bar);
		left = Math.max(left, 0.0f);
		if (right - left <= 0.0f) {
			return null;
		}
		float bottom = rowsTop + this.scrollOrigin.y() - top - rowHeightNow;
		float height = rowHeightNow;
		if (clipRow) {
			final float shownBottom = Math.max(bottom, bottomBar);
			final float shownTop = Math.min(bottom + rowHeightNow, rowsTop);
			bottom = shownBottom;
			height = shownTop - shownBottom;
		}
		return new float[] { this.origin.x() + left, this.origin.y() + bottom, right - left, height };
	}

	/**
	 * The node whose row is under a point of the window, for a {@link Table}.
	 * @param pos a point of the window
	 * @return the node, null on the header, on the scrollbar, out of the rows
	 */
	@SuppressWarnings("unchecked")
	TreeNode<T> nodeAtPosition(final Vector2f pos) {
		final float rowHeightNow = effectiveRowHeight();
		final Vector2f relative = relativePosition(pos);
		if (isOnScrollbar(pos) || relative.x() < 0.0f || relative.x() >= this.size.x() - px(SCROLLBAR_WIDTH) * scrollbarShown()
				|| relative.y() < 0.0f || relative.y() > this.size.y() - headerHeightNow(rowHeightNow)) {
			return null;
		}
		final float contentY = contentY(pos);
		final int row = contentY < 0 ? -1 : (int) (contentY / rowHeightNow);
		if (row < 0 || row >= this.visibleRows.size()) {
			return null;
		}
		return (TreeNode<T>) this.visibleRows.get(row);
	}

	/** The index of the column under a point of the window, for a {@link Table}; -1 for none. */
	int columnAtPosition(final Vector2f pos) {
		computeWidths();
		return hitTestColumn(relativePosition(pos).x() + this.scrollOrigin.x());
	}

	/** 1 when the vertical scrollbar takes room on the right, else 0. */
	private int scrollbarShown() {
		return this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0.0f ? 1 : 0;
	}

	/**
	 * Scroll the least that shows a node, from the code (nothing is emitted, the selection does not change). The nodes
	 * above it must be expanded ({@link TreeNode#setExpanded(boolean)}), or it has no row. The scroll is made when the
	 * view is drawn, so it holds before the first layout too.
	 * @param node a node of the tree, null to cancel a scroll still waiting
	 */
	public void scrollToNode(final TreeNode<T> node) {
		scrollToNode(node, null);
	}

	/**
	 * Scroll the least that shows a node and, when they both fit, a second one (typically what the first holds). When
	 * they do not fit together, the first node wins: it is always shown.
	 * @param node a node of the tree, null to cancel a scroll still waiting
	 * @param also a node to show with it if the view is high enough, null for none
	 */
	public void scrollToNode(final TreeNode<T> node, final TreeNode<T> also) {
		this.scrollTarget = node;
		this.scrollAlso = also;
		requestRedraw();
	}

	/** Run the scroll asked by {@link #scrollToNode(TreeNode)} once the view has a height and its rows. */
	private void applyScrollTarget() {
		if (this.scrollTarget == null || this.size.y() <= 0.0f) {
			return;
		}
		final int row = this.visibleRows.indexOf(this.scrollTarget);
		final int alsoRow = this.scrollAlso == null ? -1 : this.visibleRows.indexOf(this.scrollAlso);
		this.scrollTarget = null;
		this.scrollAlso = null;
		if (alsoRow >= 0) {
			ensureRowVisible(alsoRow);
		}
		if (row >= 0) {
			ensureRowVisible(row);
		}
	}

	/**
	 * Scroll sideways the least that shows a column, for a {@link Table} that opens an editor in it. Made when the view
	 * is drawn; a column wider than the view shows its left edge.
	 * @param column the index of the column
	 */
	void scrollToColumn(final int column) {
		this.scrollColumn = column;
		requestRedraw();
	}

	/**
	 * Tell that a cell editor holds the keyboard, so that a press on a scrollbar does not take it from the editor.
	 * @param held true while a {@link Table} edits one of its cells
	 */
	void setFocusHeldByEditor(final boolean held) {
		this.focusHeldByEditor = held;
	}

	/** Scroll by pixels, kept inside the content (for the tests of a table). */
	void scrollPixels(final float x, final float y) {
		this.scrollOrigin = new Vector2f(Math.max(0.0f, this.scrollOrigin.x() + x), Math.max(0.0f, this.scrollOrigin.y() + y));
		requestRedraw();
	}

	/** Run the scroll asked by {@link #scrollToColumn(int)} once the view has a width. */
	private void applyScrollColumn() {
		if (this.scrollColumn < 0 || this.size.x() <= 0.0f) {
			return;
		}
		final int column = this.scrollColumn;
		this.scrollColumn = -1;
		if (column >= this.columns.size()) {
			return;
		}
		float left = 0.0f;
		for (int index = 0; index < column; index++) {
			left += this.columnWidths[index];
		}
		final float right = left + this.columnWidths[column];
		final float bar = scrollbarShown() == 1 ? scrollbarInset() + px(SCROLLBAR_WIDTH) : 0.0f;
		final float view = Math.max(1.0f, this.size.x() - bar);
		float scroll = this.scrollOrigin.x();
		if (right > scroll + view) {
			scroll = right - view;
		}
		if (left < scroll) {
			scroll = left;
		}
		final float max = Math.max(0.0f, this.maxSize.x() - view);
		this.scrollOrigin = this.scrollOrigin.withX(Math.max(0.0f, Math.min(scroll, max)));
	}

	/** A {@link Table} the user moved to a row (Tab in an edit): choose it as a click does, {@link #SELECT} when it changed. */
	void selectNodeByUser(final TreeNode<?> node) {
		selectNode(node);
	}

	/** The user selected a node: select it and emit {@link #SELECT} when it changed. */
	private void selectNode(final TreeNode<?> node) {
		selectNode(node, false, false);
	}

	/**
	 * The user chose a node. In a view of many choices, {@code toggle} (Ctrl) adds or removes it and {@code range}
	 * (Shift) chooses the rows from the anchor to it. {@link #SELECT} is emitted when the choice changed.
	 */
	@SuppressWarnings("unchecked")
	private void selectNode(final TreeNode<?> node, final boolean toggle, final boolean range) {
		final Set<TreeNode<?>> before = new LinkedHashSet<>(this.selection);
		final TreeNode<?> leadBefore = this.selectedNode;
		if (this.multiSelect && range) {
			final int from = this.anchor == null ? -1 : this.visibleRows.indexOf(this.anchor);
			final int to = this.visibleRows.indexOf(node);
			if (!toggle) {
				this.selection.clear();
			}
			if (from < 0 || to < 0) {
				this.selection.add(node);
				this.anchor = node;
			} else {
				for (int row = Math.min(from, to); row <= Math.max(from, to); row++) {
					this.selection.add(this.visibleRows.get(row));
				}
			}
		} else if (this.multiSelect && toggle) {
			if (!this.selection.remove(node)) {
				this.selection.add(node);
			}
			this.anchor = node;
		} else {
			this.selection.clear();
			this.selection.add(node);
			this.anchor = node;
		}
		if (this.selection.contains(node)) {
			this.selectedNode = (TreeNode<T>) node;
		} else {
			// the node was taken out of the choice: the lead goes to the last one still chosen, none when none is
			TreeNode<?> lead = null;
			for (final TreeNode<?> chosen : this.selection) {
				lead = chosen;
			}
			this.selectedNode = (TreeNode<T>) lead;
		}
		if (leadBefore != node || !before.equals(this.selection)) {
			emit(SELECT, node);
			requestRedraw();
		}
	}

	/** Choose every row, as the user does with Ctrl+A in a view of many choices. */
	private void selectAll() {
		if (!this.multiSelect || this.visibleRows.isEmpty()) {
			return;
		}
		final int before = this.selection.size();
		this.selection.addAll(this.visibleRows);
		if (this.selection.size() != before) {
			emit(SELECT, this.selectedNode == null ? this.visibleRows.get(0) : this.selectedNode);
			requestRedraw();
		}
	}

	// ========================================================================
	// Display options
	// ========================================================================

	public boolean isShowRoot() {
		return this.showRoot;
	}

	public void setShowRoot(final boolean show) {
		if (this.showRoot == show) {
			return;
		}
		this.showRoot = show;
		requestRedraw();
	}

	public boolean isShowHeaders() {
		return this.showHeaders;
	}

	public void setShowHeaders(final boolean show) {
		if (this.showHeaders == show) {
			return;
		}
		this.showHeaders = show;
		requestRedraw();
	}

	public boolean isStripedRows() {
		return this.showAlternateRowBackground;
	}

	public void setStripedRows(final boolean show) {
		if (this.showAlternateRowBackground == show) {
			return;
		}
		this.showAlternateRowBackground = show;
		requestRedraw();
	}

	// ========================================================================
	// Expand / Collapse
	// ========================================================================

	/**
	 * Expand every node of the tree, from the code ({@link #EXPAND} is not emitted).
	 * @throws IllegalStateException when there is no tree: call {@link #setRootNode(TreeNode)} first
	 */
	public void expandAll() {
		if (this.rootNode == null) {
			throw new IllegalStateException("TreeView.expandAll(): there is no tree yet; call setRootNode(root) first");
		}
		expandAllRecursive(this.rootNode);
		requestRedraw();
	}

	/**
	 * Collapse every node of the tree, from the code ({@link #COLLAPSE} is not emitted).
	 * @throws IllegalStateException when there is no tree: call {@link #setRootNode(TreeNode)} first
	 */
	public void collapseAll() {
		if (this.rootNode == null) {
			throw new IllegalStateException(
					"TreeView.collapseAll(): there is no tree yet; call setRootNode(root) first");
		}
		collapseAllRecursive(this.rootNode);
		requestRedraw();
	}

	private void expandAllRecursive(final TreeNode<?> node) {
		node.setExpanded(true);
		for (final TreeNode<?> child : node.getChildren()) {
			expandAllRecursive(child);
		}
	}

	private void collapseAllRecursive(final TreeNode<?> node) {
		node.setExpanded(false);
		for (final TreeNode<?> child : node.getChildren()) {
			collapseAllRecursive(child);
		}
	}

	// ========================================================================
	// Tree flattening
	// ========================================================================

	private void flattenTree() {
		this.visibleRows.clear();
		if (this.rootNode == null) {
			return;
		}
		if (this.showRoot) {
			this.visibleRows.add(this.rootNode);
		}
		if (this.rootNode.isExpanded() || !this.showRoot) {
			flattenChildren(this.rootNode);
		}
	}

	private void flattenChildren(final TreeNode<?> node) {
		for (final TreeNode<?> child : node.getChildren()) {
			this.visibleRows.add(child);
			if (child.isExpanded() && child.hasChildren()) {
				flattenChildren(child);
			}
		}
	}

	// ========================================================================
	// Indent guide helpers
	// ========================================================================

	private static final float INDENT_GUIDE_WIDTH = 1.0f;

	/**
	 * Check if a vertical indent guide line should be drawn at a given depth
	 * for the specified row node. A guide line appears at depth d if the
	 * ancestor of this node at depth d+1 is NOT the last child of its parent
	 * (meaning there are more siblings below at that level).
	 */
	private boolean shouldDrawGuideAtDepth(final TreeNode<?> node,
			final int depth, final int baseDepth) {
		// Walk up from node to find the ancestor at (baseDepth + depth + 1)
		TreeNode<?> ancestor = node;
		final int nodeDepth = node.getDepth() - baseDepth;
		// Walk up (nodeDepth - depth - 1) levels
		for (int i = 0; i < nodeDepth - depth - 1; i++) {
			if (ancestor.getParent() == null) {
				return false;
			}
			ancestor = ancestor.getParent();
		}
		// ancestor is now at (baseDepth + depth + 1)
		// Check if it's NOT the last child of its parent
		final TreeNode<?> parent = ancestor.getParent();
		if (parent == null) {
			return false;
		}
		final List<?> siblings = parent.getChildren();
		return siblings.indexOf(ancestor) < siblings.size() - 1;
	}

	/**
	 * Find the expanded ancestor node at a given depth for a row node.
	 * Returns the ancestor at (baseDepth + depth + 1) — the one whose
	 * parent is at (baseDepth + depth) and shows the guide line.
	 */
	private TreeNode<?> findAncestorAtDepth(final TreeNode<?> node,
			final int depth, final int baseDepth) {
		TreeNode<?> ancestor = node;
		final int nodeDepth = node.getDepth() - baseDepth;
		for (int i = 0; i < nodeDepth - depth - 1; i++) {
			if (ancestor.getParent() == null) {
				return null;
			}
			ancestor = ancestor.getParent();
		}
		return ancestor;
	}

	/**
	 * Find the parent row index in visibleRows for a given guide depth.
	 * This is the row of the expanded folder that "owns" the guide line.
	 */
	private int findGuideParentRowIndex(final TreeNode<?> node,
			final int depth, final int baseDepth) {
		// The parent folder is at (baseDepth + depth), which is
		// the parent of the ancestor at (baseDepth + depth + 1).
		final TreeNode<?> ancestor = findAncestorAtDepth(
				node, depth, baseDepth);
		if (ancestor == null) {
			return -1;
		}
		final TreeNode<?> parentFolder = ancestor.getParent();
		if (parentFolder == null) {
			return -1;
		}
		return this.visibleRows.indexOf(parentFolder);
	}

	/**
	 * Find the next sibling node at a given guide depth after
	 * the current row's ancestor at that depth.
	 * Returns the next sibling, or null if none.
	 */
	private TreeNode<?> findNextSiblingAtGuideDepth(final TreeNode<?> node,
			final int depth, final int baseDepth) {
		final TreeNode<?> ancestor = findAncestorAtDepth(
				node, depth, baseDepth);
		if (ancestor == null) {
			return null;
		}
		final TreeNode<?> parent = ancestor.getParent();
		if (parent == null) {
			return null;
		}
		final List<?> siblings = parent.getChildren();
		final int idx = siblings.indexOf(ancestor);
		if (idx >= 0 && idx < siblings.size() - 1) {
			return (TreeNode<?>) siblings.get(idx + 1);
		}
		return null;
	}

	// ========================================================================
	// Sizing
	// ========================================================================

	@Override
	protected void measure() {
		this.minSize = new Vector2f(px(200.0f), px(150.0f));
	}

	/** The width of a column in pixels of the screen (a column's width is in logical pixels). */
	private static float columnWidthPx(final TreeColumn col) {
		return px(col.getWidth());
	}

	/** The least width in pixels of the screen the user can drag a column to. */
	private static float minWidthPx(final TreeColumn col) {
		return px(col.getMinWidth() > 0.0f ? col.getMinWidth() : COLUMN_MIN_WIDTH);
	}

	/**
	 * Work out the width of each column drawn in pixels of the screen: the width of the column, and for the flex column
	 * what the others leave (at least its least width). Without any column the view has the implicit one, as wide as
	 * the view.
	 */
	private void computeWidths() {
		final int count = this.columns.isEmpty() ? 1 : this.columns.size();
		if (this.columnWidths.length != count) {
			this.columnWidths = new float[count];
		}
		if (this.columns.isEmpty()) {
			this.columnWidths[0] = this.size.x();
			return;
		}
		float fixed = 0.0f;
		int flexIndex = -1;
		for (int index = 0; index < count; index++) {
			final TreeColumn col = this.columns.get(index);
			this.columnWidths[index] = columnWidthPx(col);
			if (col.isFlex()) {
				flexIndex = index;
			} else {
				fixed += this.columnWidths[index];
			}
		}
		if (flexIndex >= 0) {
			this.columnWidths[flexIndex] = Math.max(minWidthPx(this.columns.get(flexIndex)), this.size.x() - fixed);
		}
	}

	private float calculateRowHeight() {
		final Vector2f charSize = this.compositingText.calculateSize("Ay");
		return charSize.y() + px(ROW_PADDING_Y) * 3;
	}

	// ========================================================================
	// Rendering
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}

		// 1. Clear compositing objects
		this.compositingDrawing.clear();
		this.compositingText.clear();

		// 2. Flatten the tree into visible rows
		flattenTree();

		// 3. Calculate row height from text metrics
		this.rowHeight = calculateRowHeight();
		this.headerHeight = this.showHeaders && !this.columns.isEmpty()
				? this.rowHeight + px(4.0f) : 0.0f;

		// 4. Calculate total content size for scroll management
		// maxSize is the scrollable content area: the rows, plus what takes room of the view without scrolling (the
		// fixed header and the horizontal scrollbar), so that the limit of the wheel (maxSize - size, in
		// ScrollableWidget) is the end rowsViewHeight() gives the keys and the autoscroll
		final float totalHeight = this.visibleRows.size() * this.rowHeight;
		computeWidths();
		float totalWidth = 0.0f;
		if (!this.columns.isEmpty()) {
			for (final float width : this.columnWidths) {
				totalWidth += width;
			}
		}
		if (totalWidth < this.size.x()) {
			totalWidth = this.size.x();
		}
		// the width first: whether the horizontal scrollbar is drawn depends on it
		this.maxSize = new Vector2f(totalWidth, totalHeight);
		this.maxSize = new Vector2f(totalWidth, totalHeight + this.headerHeight + horizontalBarHeight());
		applyScrollTarget();
		applyScrollColumn();

		// 5. Draw background
		drawBackground();

		// 6. Draw visible rows (clipped to viewport, below header)
		drawRows();
		if (this.visibleRows.isEmpty()) {
			drawEmptyText();
		}

		// 7. Draw column headers on top (fixed, not scrolled)
		if (this.showHeaders && !this.columns.isEmpty()) {
			drawHeaders();
		}

		// 8. Draw scrollbars via parent
		super.onRegenerateDisplay();

		// 9. Flush all compositing to GPU
		this.compositingDrawing.flush();
		this.compositingText.flush();
	}

	private void drawBackground() {
		final Color bgColor = themeColor("background1", Color.WHITE);
		this.compositingDrawing.setColor(bgColor);
		this.compositingDrawing.setPos(Vector2f.ZERO);
		this.compositingDrawing.rectangleWidth(
				new Vector2f(this.size.x(), this.size.y()));
	}

	private void drawHeaders() {
		// Header is always at top of visible area (not scrolled)
		final float headerY = this.size.y() - this.headerHeight;

		// Header background
		final Color headerBg = themeColor("headerBg", Color.GRAY);
		this.compositingDrawing.setColor(headerBg);
		this.compositingDrawing.setPos(new Vector2f(0, headerY));
		this.compositingDrawing.rectangleWidth(
				new Vector2f(this.size.x(), this.headerHeight));

		// Header text and column separators (a line of "headerSeparator", the indent guide color by
		// default, inset from the top and bottom), and a line under the header
		final Color headerTextColor = themeColor("headerText", Color.BLACK);
		final Color separatorColor = themeColor("headerSeparator", themeColor("indentGuide", headerTextColor));
		final float separatorInset = Math.min(px(HEADER_SEPARATOR_INSET), this.headerHeight * 0.25f);
		this.compositingDrawing.setColor(separatorColor);
		this.compositingDrawing.setPos(new Vector2f(0, headerY));
		this.compositingDrawing.rectangleWidth(new Vector2f(this.size.x(), px(1.0f)));
		this.compositingText.setColor(headerTextColor);
		float xOffset = -this.scrollOrigin.x();
		for (int colIndex = 0; colIndex < this.columns.size(); colIndex++) {
			final TreeColumn col = this.columns.get(colIndex);
			final float colWidth = this.columnWidths[colIndex];
			if (xOffset + colWidth > 0 && xOffset < this.size.x()) {
				// a sortable column keeps room for the arrow of its sort: after the text, except for a right-aligned
				// one, whose arrow is before the text so that it does not touch the next header
				final boolean arrowBefore = col.getAlign() == Alignment.RIGHT;
				final float arrowRoom = col.isSortable() ? sortArrowSizePx() + sortArrowGapPx() : 0.0f;
				final String title = TranslatedText.of(col.getName());
				final float textWidth = this.compositingText.calculateSize(title).x();
				final float room = colWidth - px(ROW_PADDING_X) * 2 - arrowRoom;
				float textX = xOffset + px(ROW_PADDING_X) + (arrowBefore ? arrowRoom : 0.0f);
				if (col.getAlign() == Alignment.RIGHT) {
					textX += Math.max(0.0f, room - textWidth);
				} else if (col.getAlign() == Alignment.CENTER) {
					textX += Math.max(0.0f, (room - textWidth) / 2.0f);
				}
				final float clipLeft = xOffset + (arrowBefore ? arrowRoom : 0.0f);
				this.compositingText.setClippingWidth(
						new Vector2f(clipLeft, headerY),
						new Vector2f(Math.max(0.0f, colWidth - arrowRoom), this.headerHeight));
				this.compositingText.setPos(new Vector2f(textX, headerY + px(ROW_PADDING_Y)));
				this.compositingText.print(title);
				this.compositingText.setClippingMode(false);
				if (col.getSort() != SortDirection.NONE) {
					drawSortArrow(sortArrowX(arrowBefore, xOffset, colWidth, textX), headerY, col.getSort(), headerTextColor);
				}

				// Draw column separator line on the right edge
				final float separatorX = xOffset + colWidth - px(1.0f);
				if (separatorX > 0 && separatorX < this.size.x()) {
					this.compositingDrawing.setColor(separatorColor);
					this.compositingDrawing.setPos(
							new Vector2f(separatorX, headerY + separatorInset));
					this.compositingDrawing.rectangleWidth(
							new Vector2f(px(1.0f), this.headerHeight - 2.0f * separatorInset));
				}
			}
			xOffset += colWidth;
		}
	}

	/**
	 * Where the arrow of a sorted column starts: at the end of the column, or before its text for a right-aligned
	 * column (so that it never touches the header of the next column).
	 * @param before true when the arrow goes before the text
	 * @param xOffset the left of the column
	 * @param colWidth the width of the column
	 * @param textX the left of the text of the header
	 * @return the left of the arrow, in pixels of the view
	 */
	float sortArrowX(final boolean before, final float xOffset, final float colWidth, final float textX) {
		final float arrowX = before
				? textX - sortArrowGapPx() - sortArrowSizePx()
				: xOffset + colWidth - sortArrowGapPx() - sortArrowSizePx();
		return Math.max(xOffset + px(ROW_PADDING_X), arrowX);
	}

	/** The triangle of a sorted column: up for ascending, down for descending (the Y axis goes up). */
	private void drawSortArrow(final float x, final float headerY, final SortDirection direction, final Color color) {
		final float width = sortArrowSizePx();
		final float height = width * 0.6f;
		final float centerY = headerY + this.headerHeight / 2.0f;
		final boolean up = direction == SortDirection.ASCENDING;
		this.compositingDrawing.setColor(color);
		this.compositingDrawing.setPos(new Vector3f(x, centerY + (up ? -height / 2.0f : height / 2.0f), 0));
		this.compositingDrawing.addVertex();
		this.compositingDrawing.setPos(new Vector3f(x + width, centerY + (up ? -height / 2.0f : height / 2.0f), 0));
		this.compositingDrawing.addVertex();
		this.compositingDrawing.setPos(new Vector3f(x + width / 2.0f, centerY + (up ? height / 2.0f : -height / 2.0f), 0));
		this.compositingDrawing.addVertex();
	}

	/** The text of an empty view, in the middle of the rows. */
	private void drawEmptyText() {
		if (this.emptyText == null || this.emptyText.isEmpty()) {
			return;
		}
		final String message = TranslatedText.of(this.emptyText);
		final Vector2f textSize = this.compositingText.calculateSize(message);
		final float bodyHeight = this.size.y() - this.headerHeight;
		this.compositingText.setColor(themeColor("empty-text", themeColor("headerText", Color.GRAY)));
		this.compositingText.setClippingWidth(Vector2f.ZERO, new Vector2f(this.size.x(), bodyHeight));
		this.compositingText.setPos(new Vector2f(Math.max(0.0f, (this.size.x() - textSize.x()) / 2.0f),
				Math.max(0.0f, (bodyHeight - textSize.y()) / 2.0f)));
		this.compositingText.print(message);
		this.compositingText.setClippingMode(false);
	}

	private void drawRows() {
		final Color textColor = themeColor("text", Color.BLACK);
		final float viewportTop = this.size.y() - this.headerHeight;

		// Clip all row content below the header area so nothing
		// bleeds into the fixed header zone
		this.compositingDrawing.setClippingWidth(
				new Vector2f(0, 0), new Vector2f(this.size.x(), viewportTop));
		// no column given: the labels of the nodes, over the whole width
		final List<TreeColumn> drawnColumns;
		if (this.columns.isEmpty()) {
			this.implicitColumn.setWidth(this.size.x() / Ewol.getUiScale());
			drawnColumns = List.of(this.implicitColumn);
		} else {
			drawnColumns = this.columns;
		}

		// only the rows of the view are drawn (and given to the renderers): start at the first one the scroll shows
		final int firstRow = Math.max(0, (int) (this.scrollOrigin.y() / this.rowHeight) - 1);
		for (int rowIndex = firstRow; rowIndex < this.visibleRows.size(); rowIndex++) {
			final TreeNode<?> node = this.visibleRows.get(rowIndex);

			// Calculate Y position (top-down, OpenGL Y=0 at bottom)
			// Row 0 starts just below the header
			final float cumulativeY = rowIndex * this.rowHeight;
			final float startY = viewportTop + this.scrollOrigin.y()
					- cumulativeY - this.rowHeight;

			// Viewport clipping — skip rows below visible area
			if (startY + this.rowHeight < 0) {
				break;
			}
			// Skip rows above viewport (hidden behind header)
			if (startY >= viewportTop) {
				continue;
			}

			final boolean isSelected = this.selection.contains(node);
			final int depth = node.getDepth() - (this.showRoot ? 0 : 1);

			// Row background
			drawRowBackground(rowIndex, startY, isSelected);

			// Draw indent guide lines at this row
			drawIndentGuides(node, depth, startY);

			// Set text color
			this.compositingText.setColor(textColor);

			// Draw columns
			float xOffset = -this.scrollOrigin.x();
			for (int colIndex = 0; colIndex < drawnColumns.size(); colIndex++) {
				final TreeColumn col = drawnColumns.get(colIndex);
				final float cellX = xOffset;
				final float cellWidth = this.columnWidths[colIndex];

				// Compute text clip height capped at viewport top
				final float clipBottom = Math.max(startY, 0);
				final float clipTop = Math.min(
						startY + this.rowHeight, viewportTop);
				final float clipHeight = clipTop - clipBottom;

				if (colIndex == 0 && !this.flat) {
					// Tree column: indent + chevron + renderer
					final float indent = depth * indentPx();
					drawChevron(node, cellX + indent, startY);
					final float contentX = cellX + indent
							+ px(CHEVRON_SIZE) + px(CHEVRON_MARGIN) * 2;
					final float contentWidth = cellWidth - indent
							- px(CHEVRON_SIZE) - px(CHEVRON_MARGIN) * 2;
					if (contentWidth > 0 && clipHeight > 0) {
						this.compositingText.setClipping(
								new Vector2f(contentX, clipBottom),
								new Vector2f(contentX + contentWidth,
										clipTop));
						col.getRenderer().render(
								this.compositingDrawing,
								this.compositingText,
								node,
								new Vector2f(contentX,
										startY + px(ROW_PADDING_Y)),
								new Vector2f(contentWidth,
										this.rowHeight - px(ROW_PADDING_Y) * 2),
								isSelected);
						this.compositingText.setClippingMode(false);
					}
				} else {
					// Non-tree columns
					if (clipHeight > 0) {
						this.compositingText.setClipping(
								new Vector2f(cellX, clipBottom),
								new Vector2f(cellX + cellWidth, clipTop));
						col.getRenderer().render(
								this.compositingDrawing,
								this.compositingText,
								node,
								new Vector2f(cellX + px(ROW_PADDING_X),
										startY + px(ROW_PADDING_Y)),
								new Vector2f(
										cellWidth - px(ROW_PADDING_X) * 2,
										this.rowHeight - px(ROW_PADDING_Y) * 2),
								isSelected);
						this.compositingText.setClippingMode(false);
					}
				}

				// Reset text color after renderer may have changed it
				this.compositingText.setColor(textColor);
				xOffset += cellWidth;
			}
		}

		// Disable viewport clipping after drawing all rows
		this.compositingDrawing.setClippingMode(false);
	}

	private void drawRowBackground(final int rowIndex, final float startY,
			final boolean isSelected) {
		final Color bgColor;
		if (isSelected) {
			bgColor = themeColor("selected", Color.BLUE);
		} else if (this.hoverRows && rowIndex == this.hoverRow) {
			bgColor = themeColor("hover", themeColor("background2", Color.WHITE));
		} else if (this.showAlternateRowBackground && rowIndex % 2 != 0) {
			bgColor = themeColor("background2", Color.WHITE);
		} else {
			bgColor = themeColor("background1", Color.WHITE);
		}
		this.compositingDrawing.setColor(bgColor);
		this.compositingDrawing.setPos(new Vector2f(0, startY));
		this.compositingDrawing.rectangleWidth(
				new Vector2f(this.size.x(), this.rowHeight));
	}

	/**
	 * Draw the expand/collapse chevron for a node.
	 * In OpenGL coordinates: Y=0 is bottom, Y grows upward.
	 * Collapsed = right-pointing triangle (>)
	 * Expanded = down-pointing triangle (v)
	 *
	 * Note: uses setPos+addVertex instead of drawQuad because
	 * drawQuad does not call internalSetColor (bug in CompositingDrawing).
	 */
	private void drawChevron(final TreeNode<?> node, final float x,
			final float rowY) {
		if (node.isLeaf() && !node.hasChildren()) {
			return;
		}

		final Color chevronColor = themeColor("chevron", Color.GRAY);
		this.compositingDrawing.setColor(chevronColor);

		final float centerX = x + px(CHEVRON_MARGIN) + px(CHEVRON_SIZE) / 2.0f;
		final float centerY = rowY + this.rowHeight / 2.0f;
		final float h = px(CHEVRON_SIZE) * 0.4f;

		if (node.isExpanded()) {
			// Down-pointing triangle (v)
			this.compositingDrawing.setPos(
					new Vector3f(centerX - h, centerY + h * 0.5f, 0));
			this.compositingDrawing.addVertex();
			this.compositingDrawing.setPos(
					new Vector3f(centerX + h, centerY + h * 0.5f, 0));
			this.compositingDrawing.addVertex();
			this.compositingDrawing.setPos(
					new Vector3f(centerX, centerY - h * 0.5f, 0));
			this.compositingDrawing.addVertex();
		} else {
			// Right-pointing triangle (>)
			this.compositingDrawing.setPos(
					new Vector3f(centerX - h * 0.5f, centerY + h, 0));
			this.compositingDrawing.addVertex();
			this.compositingDrawing.setPos(
					new Vector3f(centerX - h * 0.5f, centerY - h, 0));
			this.compositingDrawing.addVertex();
			this.compositingDrawing.setPos(
					new Vector3f(centerX + h * 0.5f, centerY, 0));
			this.compositingDrawing.addVertex();
		}
	}

	/**
	 * Draw vertical indent guide lines for a row.
	 * For each depth level d from 0 to (depth-1), draw a vertical line
	 * if there are more siblings below at that depth level.
	 */
	private void drawIndentGuides(final TreeNode<?> node, final int depth,
			final float startY) {
		final int baseDepth = this.showRoot ? 0 : 1;
		final Color guideColor = themeColor("indentGuide", Color.GRAY);
		final Color guideHoverColor = themeColor("indentGuideHover", Color.BLUE);

		for (int d = 0; d < depth; d++) {
			if (!shouldDrawGuideAtDepth(node, d, baseDepth)) {
				continue;
			}
			// X position: center of the indent zone at depth d
			final float guideX = (d + 0.5f) * indentPx()
					- this.scrollOrigin.x();
			if (guideX < -px(INDENT_GUIDE_WIDTH) || guideX > this.size.x()) {
				continue;
			}

			// Check if this guide is hovered
			final boolean isHovered = (d == this.hoveredGuideDepth);

			this.compositingDrawing.setColor(
					isHovered ? guideHoverColor : guideColor);
			this.compositingDrawing.setPos(
					new Vector2f(guideX - px(INDENT_GUIDE_WIDTH) * 0.5f,
							startY));
			this.compositingDrawing.rectangleWidth(
					new Vector2f(px(INDENT_GUIDE_WIDTH), this.rowHeight));
		}
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onDraw() {
		this.compositingDrawing.draw();
		this.compositingText.draw();
		super.onDraw();
	}

	// ========================================================================
	// Event handling
	// ========================================================================

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relativePos = relativePosition(
				new Vector2f(event.pos().x(), event.pos().y()));

		computeWidths();

		// Handle column resize drag (must be checked before super
		// to intercept move/up events during drag)
		if (this.resizingColumnIndex >= 0) {
			if (event.inputId() == 1 && event.status() == KeyStatus.move) {
				final TreeColumn dragged = this.columns.get(this.resizingColumnIndex);
				final float deltaX = relativePos.x() - this.resizeDragStartX;
				if (!this.resizeDragMoved) {
					// a jitter of the pointer during a double click is not a drag: the column keeps its flex
					if (Math.abs(deltaX) < px(COLUMN_DRAG_THRESHOLD)) {
						return true;
					}
					this.resizeDragMoved = true;
				}
				final float newWidth = Math.max(minWidthPx(dragged), this.resizeDragStartWidth + deltaX);
				// the drag is in pixels of the screen, a column's width in logical pixels; a flex column
				// dragged keeps the width the user gave it
				dragged.setFlex(false);
				dragged.setWidth(newWidth / Ewol.getUiScale());
				requestRedraw();
				return true;
			}
			if (event.inputId() == 1 && event.status() == KeyStatus.up) {
				this.resizingColumnIndex = -1;
				return true;
			}
		}

		// Let parent handle scrollbar events first
		if (super.onEventInput(event)) {
			if (!this.focusHeldByEditor) {
				requestFocus(FocusCause.POINTER);
			}
			return true;
		}

		// Check for column resize initiation (mouse down on header border)
		if (event.inputId() == 1 && event.status() == KeyStatus.down
				&& this.showHeaders && !this.columns.isEmpty()) {
			final float viewportTop = this.size.y() - this.headerHeight;
			if (relativePos.y() >= viewportTop) {
				// Click is in header area — check for resize zone
				final int resizeCol = hitTestColumnBorder(
						relativePos.x() + this.scrollOrigin.x());
				if (resizeCol >= 0) {
					this.resizingColumnIndex = resizeCol;
					this.resizeDragMoved = false;
					this.resizeDragStartX = relativePos.x();
					this.resizeDragStartWidth = this.columnWidths[resizeCol];
					requestFocus(FocusCause.POINTER);
					return true;
				}
			}
		}

		// the header: a click on a sortable column, a double click on a border fits the column to its content
		if (this.showHeaders && !this.columns.isEmpty()
				&& relativePos.y() >= this.size.y() - this.headerHeight) {
			if (event.inputId() == 1 && (event.status() == KeyStatus.pressSingle
					|| event.status() == KeyStatus.pressDouble)) {
				final int border = hitTestColumnBorder(relativePos.x() + this.scrollOrigin.x());
				if (border >= 0) {
					if (event.status() == KeyStatus.pressDouble) {
						fitColumn(border);
					}
					return true;
				}
				final int header = hitTestColumn(relativePos.x() + this.scrollOrigin.x());
				if (header >= 0 && this.columns.get(header).isSortable()) {
					requestFocus(FocusCause.POINTER);
					emit(HEADER_CLICK, header);
					return true;
				}
			}
			if (this.hoverRow >= 0) {
				this.hoverRow = -1;
				requestRedraw();
			}
			return false;
		}

		if (this.hoverRows && (event.inputId() == 0 || event.status() == KeyStatus.leave)) {
			int over = event.status() == KeyStatus.leave || this.rowHeight <= 0.0f ? -1
					: hitTestRow(new Vector2f(relativePos.x() + this.scrollOrigin.x(),
							this.size.y() - this.headerHeight - relativePos.y() + this.scrollOrigin.y()));
			if (over >= this.visibleRows.size()) {
				over = -1;
			}
			if (over != this.hoverRow) {
				this.hoverRow = over;
				requestRedraw();
			}
		}

		if (this.visibleRows.isEmpty()) {
			return false;
		}

		// Convert to content coordinates (Y inverted, scroll-adjusted)
		final float viewportTop = this.size.y() - this.headerHeight;
		final float contentY = viewportTop - relativePos.y()
				+ this.scrollOrigin.y();
		final Vector2f contentPos = new Vector2f(
				relativePos.x() + this.scrollOrigin.x(),
				contentY);

		// Clear hover on leave event
		if (event.status() == KeyStatus.leave) {
			if (this.hoveredGuideDepth >= 0) {
				this.hoveredGuideDepth = -1;
				this.hoveredGuideParentRowIndex = -1;
				requestRedraw();
			}
			return false;
		}

		// Hover tracking for indent guides (inputId == 0 = cursor movement)
		if (event.inputId() == 0) {
			updateIndentGuideHover(contentPos);
		}

		if (event.status() == KeyStatus.pressSingle && event.inputId() == 1) {
			// Click in header area — ignore
			if (contentPos.y() < 0) {
				return false;
			}
			// a click that ends on a scrollbar scrolled it: it chooses no row under the bar and takes no focus
			if (isOnScrollbar(event.pos())) {
				return false;
			}

			// Find which row was clicked
			final int rowIndex = hitTestRow(contentPos);
			if (rowIndex < 0 || rowIndex >= this.visibleRows.size()) {
				return false;
			}

			final TreeNode<?> clickedNode = this.visibleRows.get(rowIndex);
			// a click gives the tree the focus: the keys go to it, and the selection is drawn stronger
			requestFocus(FocusCause.POINTER);
			final int depth = clickedNode.getDepth()
					- (this.showRoot ? 0 : 1);

			// a click with the modifiers of many choices only chooses
			final boolean toggle = event.specialKey() != null && event.specialKey().getCtrl();
			final boolean range = event.specialKey() != null && event.specialKey().getShift();

			// Check if click is on an indent guide line
			if (!this.flat && handleIndentGuideClick(clickedNode, depth, contentPos,
					relativePos.y())) {
				return true;
			}

			// Check if click is in the chevron zone
			final float chevronStartX = depth * indentPx();
			final float chevronEndX = chevronStartX + px(CHEVRON_SIZE)
					+ px(CHEVRON_MARGIN) * 2;

			if (!this.flat && contentPos.x() >= chevronStartX
					&& contentPos.x() < chevronEndX
					&& !clickedNode.isLeaf()
					&& clickedNode.hasChildren()) {
				// Toggle expand/collapse
				clickedNode.toggleExpanded();
				if (clickedNode.isExpanded()) {
					emit(EXPAND, clickedNode);
				} else {
					emit(COLLAPSE, clickedNode);
				}
				requestRedraw();
				return true;
			}

			// Check which column was clicked
			float colX = 0;
			for (int colIndex = 0; colIndex < this.columns.size();
					colIndex++) {
				final float colWidth = this.columnWidths[colIndex];
				if (contentPos.x() >= colX
						&& contentPos.x() < colX + colWidth) {
					selectNode(clickedNode, toggle, range);
					if (colIndex > 0) {
						emit(COLUMN_ACTION, new TreeColumnAction<>(clickedNode, colIndex));
					}
					return true;
				}
				colX += colWidth;
			}

			// Default: select the node
			selectNode(clickedNode, toggle, range);
			return true;
		}

		// Double-click: expand/collapse non-leaf nodes
		if (event.status() == KeyStatus.pressDouble && event.inputId() == 1) {
			if (contentPos.y() < 0) {
				return false;
			}
			final int rowIndex = hitTestRow(contentPos);
			if (rowIndex < 0 || rowIndex >= this.visibleRows.size()) {
				return false;
			}
			final TreeNode<?> clickedNode = this.visibleRows.get(rowIndex);
			final int clickDepth = clickedNode.getDepth()
					- (this.showRoot ? 0 : 1);

			// Double-click on indent guide: toggle the folder at
			// that guide's depth level
			final TreeNode<?> guideFolder = this.flat ? null : findGuideFolderAtClick(
					clickedNode, clickDepth, contentPos);
			if (guideFolder != null) {
				guideFolder.toggleExpanded();
				if (guideFolder.isExpanded()) {
					emit(EXPAND, guideFolder);
				} else {
					emit(COLLAPSE, guideFolder);
				}
				requestRedraw();
				return true;
			}

			if (!this.flat && (!clickedNode.isLeaf() || clickedNode.hasChildren())) {
				clickedNode.toggleExpanded();
				if (clickedNode.isExpanded()) {
					emit(EXPAND, clickedNode);
				} else {
					emit(COLLAPSE, clickedNode);
				}
				requestRedraw();
			}
			emit(ACTIVATE, clickedNode);
			return true;
		}

		return false;
	}

	// ========================================================================
	// Keyboard
	// ========================================================================

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		requestRedraw();
	}

	/**
	 * Up/Down move the selection, Home/End go to the first/last row, PageUp/PageDown move by a page,
	 * Left collapses the node (or goes to its parent), Right expands it (or goes to its first child),
	 * Enter toggles a node that has children and emits {@link #ACTIVATE}. The selected row is
	 * scrolled into view. A held key repeats the moves, not Enter.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final boolean enter = event.type() == KeyKeyboard.CHARACTER && isEnterKey(event);
		switch (event.type()) {
			case UP:
			case DOWN:
			case PAGE_UP:
			case PAGE_DOWN:
			case START:
			case END:
			case LEFT:
			case RIGHT:
				break;
			case CHARACTER:
				if (!enter && !isSelectAllKey(event)) {
					return false;
				}
				break;
			default:
				return false;
		}
		flattenTree();
		if (this.visibleRows.isEmpty()) {
			return false;
		}
		if (event.type() == KeyKeyboard.CHARACTER && !enter) {
			if (!this.multiSelect) {
				return false;
			}
			selectAll();
			return true;
		}
		if (this.flat && (event.type() == KeyKeyboard.LEFT || event.type() == KeyKeyboard.RIGHT)) {
			return false;
		}
		this.extendWithKey = this.multiSelect && event.specialKey() != null && event.specialKey().getShift();
		final int count = this.visibleRows.size();
		final int current = this.selectedNode == null ? -1 : this.visibleRows.indexOf(this.selectedNode);
		switch (event.type()) {
			case UP:
				moveSelection(current < 0 ? count - 1 : current - 1);
				return true;
			case DOWN:
				moveSelection(current < 0 ? 0 : current + 1);
				return true;
			case PAGE_UP:
				moveSelection(current < 0 ? 0 : current - rowsPerPage());
				return true;
			case PAGE_DOWN:
				moveSelection(current < 0 ? 0 : current + rowsPerPage());
				return true;
			case START:
				moveSelection(0);
				return true;
			case END:
				moveSelection(count - 1);
				return true;
			case LEFT:
				return keyLeft(current);
			case RIGHT:
				return keyRight(current);
			default:
				break;
		}
		// Enter
		// Not taken when it would do nothing (nothing selected, a leaf nobody listens to): the dialog
		// around the tree then presses its default button
		final TreeNode<?> node = this.selectedNode;
		if (node == null || !node.hasChildren() && !hasListener(ACTIVATE)) {
			return false;
		}
		if (event.repeat()) {
			return true;
		}
		if (node.hasChildren()) {
			setExpanded(node, !node.isExpanded());
		}
		emit(ACTIVATE, node);
		return true;
	}

	/** Ctrl+A. */
	private static boolean isSelectAllKey(final EventEntry event) {
		final Character typed = event.getChar();
		return typed != null && event.specialKey() != null && event.specialKey().getCtrl()
				&& (typed == 'a' || typed == 'A' || typed == '\u0001');
	}

	private static boolean isEnterKey(final EventEntry event) {
		final Character typed = event.getChar();
		return typed != null && (typed == '\n' || typed == '\r');
	}

	/** Rows moved by a page: what the viewport shows, less one for the context. */
	private int rowsPerPage() {
		final float rowHeight = effectiveRowHeight();
		return Math.max(1, (int) ((this.size.y() - headerHeightNow(rowHeight)) / rowHeight) - 1);
	}

	private float effectiveRowHeight() {
		if (this.rowHeight <= 0.0f) {
			this.rowHeight = calculateRowHeight();
		}
		return this.rowHeight;
	}

	private float headerHeightNow(final float rowHeight) {
		return this.showHeaders && !this.columns.isEmpty() ? rowHeight + px(4.0f) : 0.0f;
	}

	private void moveSelection(final int index) {
		final int row = Math.max(0, Math.min(this.visibleRows.size() - 1, index));
		this.selectionFromKeyboard = true;
		try {
			selectNode(this.visibleRows.get(row), false, this.extendWithKey);
		} finally {
			this.selectionFromKeyboard = false;
			this.extendWithKey = false;
		}
		ensureRowVisible(row);
		requestRedraw();
	}

	private boolean keyLeft(final int current) {
		if (current < 0) {
			moveSelection(0);
			return true;
		}
		final TreeNode<?> node = this.visibleRows.get(current);
		if (node.hasChildren() && node.isExpanded()) {
			setExpanded(node, false);
			return true;
		}
		final TreeNode<?> parent = node.getParent();
		final int parentRow = parent == null ? -1 : this.visibleRows.indexOf(parent);
		if (parentRow >= 0) {
			moveSelection(parentRow);
		}
		return true;
	}

	private boolean keyRight(final int current) {
		if (current < 0) {
			moveSelection(0);
			return true;
		}
		final TreeNode<?> node = this.visibleRows.get(current);
		if (node.hasChildren() && !node.isExpanded()) {
			setExpanded(node, true);
		} else if (node.hasChildren() && current + 1 < this.visibleRows.size()) {
			moveSelection(current + 1);
		}
		return true;
	}

	private void setExpanded(final TreeNode<?> node, final boolean expanded) {
		if (node.isExpanded() == expanded) {
			return;
		}
		node.setExpanded(expanded);
		if (expanded) {
			emit(EXPAND, node);
		} else {
			emit(COLLAPSE, node);
		}
		// a collapsed node hides the selection below it: the selection goes to the node
		if (!expanded && this.selectedNode != null && this.selectedNode != node
				&& isDescendant(this.selectedNode, node)) {
			selectNode(node);
		}
		requestRedraw();
	}

	private static boolean isDescendant(final TreeNode<?> node, final TreeNode<?> ancestor) {
		for (TreeNode<?> up = node.getParent(); up != null; up = up.getParent()) {
			if (up == ancestor) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Scroll the least so that a row is fully shown (the rows are drawn from the top of the content,
	 * under the header).
	 */
	private void ensureRowVisible(final int row) {
		final float rowHeight = effectiveRowHeight();
		// a row is shown above the horizontal scrollbar (the editor of a table on the last row is not covered)
		final float view = Math.max(rowHeight, rowsViewHeight(rowHeight));
		final float top = row * rowHeight;
		final float bottom = top + rowHeight;
		float scroll = this.scrollOrigin.y();
		if (top < scroll) {
			scroll = top;
		} else if (bottom > scroll + view) {
			scroll = bottom - view;
		}
		final float max = Math.max(0.0f, this.visibleRows.size() * rowHeight - view);
		this.scrollOrigin = this.scrollOrigin.withY(Math.max(0.0f, Math.min(scroll, max)));
	}

	/**
	 * Update the hovered indent guide depth based on cursor position.
	 * Triggers a redraw if the hovered guide changes.
	 */
	private void updateIndentGuideHover(final Vector2f contentPos) {
		if (contentPos.y() < 0) {
			if (this.hoveredGuideDepth >= 0) {
				this.hoveredGuideDepth = -1;
				this.hoveredGuideParentRowIndex = -1;
				requestRedraw();
			}
			return;
		}

		final int rowIndex = hitTestRow(contentPos);
		if (rowIndex < 0 || rowIndex >= this.visibleRows.size()) {
			if (this.hoveredGuideDepth >= 0) {
				this.hoveredGuideDepth = -1;
				this.hoveredGuideParentRowIndex = -1;
				requestRedraw();
			}
			return;
		}

		final TreeNode<?> node = this.visibleRows.get(rowIndex);
		final int baseDepth = this.showRoot ? 0 : 1;
		final int depth = node.getDepth() - baseDepth;

		// Check which indent guide depth the cursor is over
		int newHoveredDepth = -1;
		int newParentRowIndex = -1;
		for (int d = 0; d < depth; d++) {
			final float guideX = (d + 0.5f) * indentPx();
			if (Math.abs(contentPos.x() - guideX) <= indentPx() * 0.4f) {
				if (shouldDrawGuideAtDepth(node, d, baseDepth)) {
					newHoveredDepth = d;
					newParentRowIndex = findGuideParentRowIndex(
							node, d, baseDepth);
					break;
				}
			}
		}

		if (newHoveredDepth != this.hoveredGuideDepth
				|| newParentRowIndex != this.hoveredGuideParentRowIndex) {
			this.hoveredGuideDepth = newHoveredDepth;
			this.hoveredGuideParentRowIndex = newParentRowIndex;
			requestRedraw();
		}
	}

	/**
	 * Handle a click on an indent guide line.
	 * Scrolls to position the next sibling at that depth at the mouse Y.
	 * The next sibling is the node right after the end of the guide bar.
	 * @return true if the click was on an indent guide and was handled.
	 */
	private boolean handleIndentGuideClick(final TreeNode<?> clickedNode,
			final int depth, final Vector2f contentPos,
			final float mouseRelativeY) {
		final int baseDepth = this.showRoot ? 0 : 1;

		for (int d = 0; d < depth; d++) {
			final float guideX = (d + 0.5f) * indentPx();
			if (Math.abs(contentPos.x() - guideX) <= indentPx() * 0.4f) {
				if (!shouldDrawGuideAtDepth(clickedNode, d, baseDepth)) {
					continue;
				}
				// Find the next sibling at this depth in the tree
				final TreeNode<?> nextSibling = findNextSiblingAtGuideDepth(
						clickedNode, d, baseDepth);
				if (nextSibling == null) {
					return true;
				}
				// Find the row index of the next sibling in visibleRows.
				// The next sibling should be visible since its parent is
				// expanded. Scan forward from clicked row to find it.
				int siblingRowIndex = -1;
				final int clickedRowIndex = this.visibleRows.indexOf(
						clickedNode);
				if (clickedRowIndex >= 0) {
					for (int i = clickedRowIndex + 1;
							i < this.visibleRows.size(); i++) {
						if (this.visibleRows.get(i) == nextSibling) {
							siblingRowIndex = i;
							break;
						}
					}
				}
				if (siblingRowIndex < 0) {
					return true;
				}
				// Scroll so that the next sibling row's top edge is at the
				// mouse Y position.
				// Rendering formula: startY = viewportTop + scroll
				//                           - rowIndex * rowHeight - rowHeight
				// We want startY = mouseRelativeY:
				// mouseRelativeY = viewportTop + newScroll
				//                - siblingRowIndex * rowHeight - rowHeight
				// => newScroll = mouseRelativeY - viewportTop
				//              + siblingRowIndex * rowHeight + rowHeight
				final float viewportTop = this.size.y() - this.headerHeight;
				final float newScrollY = mouseRelativeY - viewportTop
						+ siblingRowIndex * this.rowHeight + this.rowHeight;
				final float clampedScrollY = FMath.avg(0.0f,
						newScrollY, this.maxSize.y());
				this.scrollOrigin = new Vector2f(
						this.scrollOrigin.x(), clampedScrollY);
				requestRedraw();
				return true;
			}
		}
		return false;
	}

	/**
	 * Find the folder node that owns the indent guide at the click position.
	 * Returns the parent folder at the guide's depth, or null if not on a guide.
	 */
	private TreeNode<?> findGuideFolderAtClick(final TreeNode<?> node,
			final int depth, final Vector2f contentPos) {
		final int baseDepth = this.showRoot ? 0 : 1;
		for (int d = 0; d < depth; d++) {
			final float guideX = (d + 0.5f) * indentPx();
			if (Math.abs(contentPos.x() - guideX) <= indentPx() * 0.4f) {
				if (!shouldDrawGuideAtDepth(node, d, baseDepth)) {
					continue;
				}
				// The folder that owns this guide is the parent of the
				// ancestor at (baseDepth + d + 1)
				final TreeNode<?> ancestor = findAncestorAtDepth(
						node, d, baseDepth);
				if (ancestor != null && ancestor.getParent() != null) {
					return ancestor.getParent();
				}
				return null;
			}
		}
		return null;
	}

	/**
	 * Check if an X position in content-space is near a column border.
	 * @return the column index whose right border is being targeted,
	 *         or -1 if not near a border.
	 */
	private int hitTestColumnBorder(final float contentX) {
		computeWidths();
		float borderX = 0;
		for (int colIndex = 0; colIndex < this.columns.size(); colIndex++) {
			borderX += this.columnWidths[colIndex];
			if (this.columns.get(colIndex).isResizable() && Math.abs(contentX - borderX) <= px(COLUMN_RESIZE_ZONE)) {
				return colIndex;
			}
		}
		return -1;
	}

	/** @return the column under an X position in content-space, -1 for none */
	private int hitTestColumn(final float contentX) {
		float left = 0;
		for (int colIndex = 0; colIndex < this.columns.size(); colIndex++) {
			if (contentX >= left && contentX < left + this.columnWidths[colIndex]) {
				return colIndex;
			}
			left += this.columnWidths[colIndex];
		}
		return -1;
	}

	/**
	 * Fit a column to its content: as wide as its header and its widest cell (the text its
	 * {@link TreeColumn#getTextOf() textOf} gives for each row), as the user does with a double click on its border.
	 * A flex column fitted keeps that width. Does not emit.
	 * @param index the column, 0 to the count of columns less one
	 * @throws IndexOutOfBoundsException for another index
	 */
	public void fitColumn(final int index) {
		if (index < 0 || index >= this.columns.size()) {
			throw new IndexOutOfBoundsException("TreeView.fitColumn(" + index + "): the view has " + this.columns.size()
					+ " columns (indexes 0 to " + (this.columns.size() - 1) + ")");
		}
		final TreeColumn col = this.columns.get(index);
		flattenTree();
		float widest = this.compositingText.calculateSize(TranslatedText.of(col.getName())).x()
				+ (col.isSortable() ? sortArrowSizePx() + sortArrowGapPx() : 0.0f);
		final Function<TreeNode<?>, String> textOf = col.getTextOf();
		if (textOf != null) {
			// the first column of a tree also holds the indent of the row and its chevron
			final boolean treeColumn = index == 0 && !this.flat;
			for (final TreeNode<?> node : this.visibleRows) {
				final String text = textOf.apply(node);
				if (text != null && !text.isEmpty()) {
					float cell = this.compositingText.calculateSize(text).x();
					if (treeColumn) {
						final int depth = node.getDepth() - (this.showRoot ? 0 : 1);
						cell += depth * indentPx() + px(CHEVRON_SIZE) + px(CHEVRON_MARGIN) * 2;
					}
					widest = Math.max(widest, cell);
				}
			}
		}
		final float fitted = Math.max(minWidthPx(col), widest + px(ROW_PADDING_X) * 2.0f);
		col.setFlex(false);
		col.setWidth(fitted / Ewol.getUiScale());
		requestRedraw();
	}

	/**
	 * @param index the column, 0 to the count of columns less one
	 * @return the width of the column on the screen, in logical pixels (the width of a flex column is what the others
	 *         leave it)
	 * @throws IndexOutOfBoundsException for another index
	 */
	public float getColumnWidth(final int index) {
		if (index < 0 || index >= this.columns.size()) {
			throw new IndexOutOfBoundsException("TreeView.getColumnWidth(" + index + "): the view has " + this.columns.size()
					+ " columns (indexes 0 to " + (this.columns.size() - 1) + ")");
		}
		computeWidths();
		return this.columnWidths[index] / Ewol.getUiScale();
	}

	/** The resize arrow over the border of a column, and while one is dragged. */
	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (this.resizingColumnIndex >= 0) {
			return Cursor.resizeColumn;
		}
		if (this.showHeaders && !this.columns.isEmpty() && !isDisabled()) {
			final Vector2f rel = relativePosition(pos);
			if (rel.y() >= this.size.y() - this.headerHeight
					&& hitTestColumnBorder(rel.x() + this.scrollOrigin.x()) >= 0) {
				return Cursor.resizeColumn;
			}
		}
		return super.getCursorAt(pos);
	}

	/**
	 * The node {@code row} is scrolled into view, and the point of the window where a click selects it: on its text,
	 * past its chevron. Null when the node is not shown (not in the tree, or under a collapsed node).
	 */
	@Override
	protected Vector2f rowClickPoint(final Object row) {
		final int index = this.visibleRows.indexOf(row);
		if (index < 0) {
			return null;
		}
		ensureRowVisible(index);
		final float rowHeightNow = effectiveRowHeight();
		final float viewportTop = this.size.y() - this.headerHeight;
		final float relativeY = viewportTop + this.scrollOrigin.y() - (index + 0.5f) * rowHeightNow;
		final TreeNode<?> node = this.visibleRows.get(index);
		final int depth = node.getDepth() - (this.showRoot ? 0 : 1);
		final float textX = this.flat ? px(ROW_PADDING_X)
				: depth * indentPx() + px(CHEVRON_SIZE) + px(CHEVRON_MARGIN) * 2 + px(4.0f);
		return new Vector2f(this.origin.x() + textX - this.scrollOrigin.x(), this.origin.y() + relativeY);
	}

	// ========================================================================
	// Drag and drop
	// ========================================================================

	/**
	 * @return whether the user moves the nodes by drag and drop
	 */
	public boolean isReorderable() {
		return this.reorderable;
	}

	/**
	 * Let the user move the nodes by drag and drop: on the middle of a folder (a node that is not a leaf) the node
	 * goes into it, the folder lit; between two rows it goes there, a line shows where. A node never goes under
	 * itself, the root does not move. Each move sends {@link #MOVE}. Off by default.
	 * @param reorderable true to let the user move the nodes
	 */
	public void setReorderable(final boolean reorderable) {
		this.reorderable = reorderable;
		if (!reorderable) {
			DragSource.remove(this);
			DropTarget.remove(this);
			return;
		}
		DragSource.at(this, this::payloadAt);
		DropTarget.of(this, payloadKind()).place(new DropTarget.Place() {
			@Override
			public boolean accepts(final DragPayload payload, final Vector2f pos, final Widget source) {
				return source == TreeView.this && findDrop(pos);
			}

			@Override
			public DropTarget.Mark mark() {
				return TreeView.this.dropParent == null ? null : TreeView.this.dropMark;
			}

			@Override
			public void drop(final DropTarget.Drop drop) {
				takeDrop();
			}

			@Override
			public void clear() {
				TreeView.this.dropParent = null;
				TreeView.this.dropIndex = -1;
				TreeView.this.dropMark = null;
			}
		});
	}

	/**
	 * Fluent form of {@link #setReorderable(boolean)}.
	 * @param reorderable true to let the user move the nodes
	 * @return this view for chaining
	 */
	public TreeView<T> reorderable(final boolean reorderable) {
		setReorderable(reorderable);
		return this;
	}

	private String payloadKind() {
		return "ewol/tree-node@" + Integer.toHexString(System.identityHashCode(this));
	}

	/** The height in the rows (0 at the top of the first row) of a point of the window. */
	private float contentY(final Vector2f pos) {
		return this.size.y() - headerHeightNow(effectiveRowHeight()) - relativePosition(pos).y() + this.scrollOrigin.y();
	}

	/** The payload of the row pressed: its node (null out of the rows, on the header, on the scrollbar, or on the root). */
	@SuppressWarnings("unchecked")
	private DragPayload payloadAt(final Vector2f pos) {
		final float rowHeight = effectiveRowHeight();
		final Vector2f relative = relativePosition(pos);
		final boolean scrollbar = relative.x() >= this.size.x() - px(SCROLLBAR_WIDTH)
				&& (this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0.0f);
		final float y = contentY(pos);
		final int row = y < 0 ? -1 : (int) (y / rowHeight);
		if (scrollbar || row < 0 || row >= this.visibleRows.size()
				|| relative.y() > this.size.y() - headerHeightNow(rowHeight)) {
			return null;
		}
		final TreeNode<T> node = (TreeNode<T>) this.visibleRows.get(row);
		if (node == this.rootNode || node.getParent() == null) {
			return null;
		}
		this.dragNode = node;
		return DragPayload.of(payloadKind(), node, node.getLabel());
	}

	/** Where the node dragged goes for a point of the window: sets the drop parent, index and mark. */
	@SuppressWarnings("unchecked")
	private boolean findDrop(final Vector2f pos) {
		this.dropParent = null;
		this.dropIndex = -1;
		this.dropMark = null;
		final TreeNode<T> node = this.dragNode;
		if (node == null || this.visibleRows.isEmpty()) {
			return false;
		}
		final float rowHeight = effectiveRowHeight();
		final float y = Math.max(0.0f, contentY(pos));
		final int row = (int) (y / rowHeight);
		final float rowsTop = this.origin.y() + this.size.y() - headerHeightNow(rowHeight) + this.scrollOrigin.y();
		final float indent = indentPx();
		TreeNode<T> parent;
		int index;
		float lineY;
		int depth;
		if (row >= this.visibleRows.size()) {
			// under the rows: the end of the root
			parent = this.rootNode;
			index = parent == null ? 0 : parent.getChildren().size();
			lineY = rowsTop - this.visibleRows.size() * rowHeight;
			depth = this.showRoot ? 1 : 0;
		} else {
			final TreeNode<T> target = (TreeNode<T>) this.visibleRows.get(row);
			final float within = (y - row * rowHeight) / rowHeight;
			final float rowBottom = rowsTop - (row + 1) * rowHeight;
			if (!target.isLeaf() && within >= 0.25f && within <= 0.75f) {
				// the middle of a folder: into it, at its end
				if (!target.canHold(node)) {
					return false;
				}
				this.dropParent = target;
				this.dropIndex = target.getChildren().size() - (node.getParent() == target ? 1 : 0);
				this.dropMark = new DropTarget.Mark(new Vector2f(this.origin.x(), rowBottom),
						new Vector2f(this.size.x(), rowHeight), false);
				return true;
			}
			final boolean after = within > 0.5f;
			if (after && !target.isLeaf() && target.isExpanded() && target.hasChildren()) {
				// under an open folder: its first child
				parent = target;
				index = 0;
				depth = target.getDepth() + 1;
			} else {
				parent = target.getParent();
				index = parent == null ? -1 : parent.getChildren().indexOf(target) + (after ? 1 : 0);
				depth = target.getDepth();
			}
			lineY = after ? rowBottom : rowBottom + rowHeight;
		}
		if (parent == null || index < 0 || !parent.canHold(node)) {
			return false;
		}
		if (node.getParent() == parent && parent.getChildren().indexOf(node) < index) {
			index--;
		}
		this.dropParent = parent;
		this.dropIndex = index;
		final float lineX = this.origin.x() + (this.showRoot ? depth : depth - 1) * indent - this.scrollOrigin.x();
		final float left = Math.max(this.origin.x(), lineX);
		this.dropMark = new DropTarget.Mark(new Vector2f(left, lineY),
				new Vector2f(this.origin.x() + this.size.x() - left, 0.0f), true);
		return true;
	}

	/** Move the node dragged where {@link #findDrop} said, and say it. */
	private void takeDrop() {
		final TreeNode<T> node = this.dragNode;
		final TreeNode<T> parent = this.dropParent;
		final int index = this.dropIndex;
		if (node == null || parent == null || index < 0) {
			return;
		}
		final TreeNode<T> fromParent = node.getParent();
		final int fromIndex = fromParent == null ? -1 : fromParent.getChildren().indexOf(node);
		if (fromParent == parent && fromIndex == index) {
			return;
		}
		parent.insertChild(index, node);
		// the node stays in sight: its new folder opens
		parent.setExpanded(true);
		requestRedraw();
		emit(MOVE, new Move(node, fromParent, fromIndex, parent, index));
	}

	@Override
	boolean autoScroll(final float dy) {
		final float rowHeight = effectiveRowHeight();
		final float view = Math.max(rowHeight, rowsViewHeight(rowHeight));
		final float max = Math.max(0.0f, this.visibleRows.size() * rowHeight - view);
		final float before = this.scrollOrigin.y();
		final float after = Math.max(0.0f, Math.min(max, before + dy));
		if (after == before) {
			return false;
		}
		this.scrollOrigin = this.scrollOrigin.withY(after);
		requestRedraw();
		return true;
	}

	/**
	 * Add a listener of {@link #MOVE}, called for each node the user moves by drag and drop.
	 * @param listener called with the move (not null)
	 * @return this view for chaining
	 */
	public TreeView<T> onMove(final Consumer<Move> listener) {
		subscribe(MOVE, listener);
		return this;
	}

	private int hitTestRow(final Vector2f contentPos) {
		// contentPos.y is in content-space (Y inverted, scroll adjusted)
		// Header occupies the top of the widget (high Y in content space)
		// Rows start at y = headerHeight in content space
		if (contentPos.y() < 0) {
			return -1;
		}
		return (int) (contentPos.y() / this.rowHeight);
	}

	// ========================================================================
	// Default renderer
	// ========================================================================

	/**
	 * Creates a default cell renderer that displays the node's label as text.
	 * @return A TreeCellRenderer that prints node.getLabel().
	 */
	public static TreeCellRenderer defaultLabelRenderer() {
		return (final CompositingDrawing gc, final CompositingText text,
				final TreeNode<?> node, final Vector2f pos,
				final Vector2f cellSize, final boolean selected) -> {
			text.setPos(pos);
			text.print(TranslatedText.of(node.getLabel()));
		};
	}

	// ========================================================================
	// Factory and Fluent API
	// ========================================================================

	/**
	 * @param <T> the type of the data of the nodes
	 * @return a new tree view
	 */
	public static <T> TreeView<T> create() {
		return new TreeView<>();
	}

	/**
	 * A tree view showing the given tree: its type of data comes from the root ({@code TreeView.create(root)} is a
	 * {@code TreeView<String>} for a {@code TreeNode<String>} root, where {@code TreeView.create().rootNode(root)}
	 * needs {@code TreeView.<String>create()}).
	 * @param <T> the type of the data of the nodes
	 * @param root the root of the tree
	 * @return a new tree view showing that tree
	 */
	public static <T> TreeView<T> create(final TreeNode<T> root) {
		final TreeView<T> view = new TreeView<>();
		view.setRootNode(root);
		return view;
	}

	public TreeView<T> rootNode(final TreeNode<T> root) {
		setRootNode(root);
		return this;
	}

	public TreeView<T> column(final String name, final float width,
			final TreeCellRenderer renderer) {
		addColumn(new TreeColumn(name, width, renderer));
		return this;
	}

	/**
	 * Add a column described by the caller (alignment, least width, flex, sort...).
	 * @param column the column
	 * @return this view for chaining
	 */
	public TreeView<T> column(final TreeColumn column) {
		addColumn(column);
		return this;
	}

	/**
	 * @param flat true for a list without hierarchy
	 * @return this view for chaining
	 * @see #setFlat(boolean)
	 */
	public TreeView<T> flat(final boolean flat) {
		setFlat(flat);
		return this;
	}

	/**
	 * @param multiSelect true to let Ctrl and Shift choose many nodes
	 * @return this view for chaining
	 * @see #setMultiSelect(boolean)
	 */
	public TreeView<T> multiSelect(final boolean multiSelect) {
		setMultiSelect(multiSelect);
		return this;
	}

	/**
	 * @param hoverRows true to highlight the row under the pointer
	 * @return this view for chaining
	 * @see #setHoverRows(boolean)
	 */
	public TreeView<T> hoverRows(final boolean hoverRows) {
		setHoverRows(hoverRows);
		return this;
	}

	/**
	 * @param emptyText the text shown while there is no row, null for none
	 * @return this view for chaining
	 * @see #setEmptyText(String)
	 */
	public TreeView<T> emptyText(final String emptyText) {
		setEmptyText(emptyText);
		return this;
	}

	/**
	 * Add a listener of {@link #HEADER_CLICK}, called with the index of the column for each click of the user on the
	 * header of a sortable column.
	 * @param listener called with the column (not null)
	 * @return this view for chaining
	 */
	public TreeView<T> onHeaderClick(final Consumer<Integer> listener) {
		subscribe(HEADER_CLICK, listener);
		return this;
	}

	public TreeView<T> showRoot(final boolean show) {
		setShowRoot(show);
		return this;
	}

	public TreeView<T> showHeaders(final boolean show) {
		setShowHeaders(show);
		return this;
	}

	public TreeView<T> stripedRows(final boolean show) {
		setStripedRows(show);
		return this;
	}

	/**
	 * Add a listener of {@link #SELECT}, called for each node the user selects. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(SELECT, listener)} returns a subscription that removes it.
	 * @param listener called with the node selected (not null)
	 * @return this view for chaining
	 */
	public TreeView<T> onSelect(final Consumer<TreeNode<T>> listener) {
		subscribe(SELECT, typed(listener));
		return this;
	}

	/**
	 * Add a listener of {@link #ACTIVATE}, called for each node the user activates (a double click, Enter).
	 * @param listener called with the node activated (not null)
	 * @return this view for chaining
	 */
	public TreeView<T> onActivate(final Consumer<TreeNode<T>> listener) {
		subscribe(ACTIVATE, typed(listener));
		return this;
	}

	/**
	 * Add a listener of {@link #EXPAND}, called for each node the user expands.
	 * @param listener called with the node expanded (not null)
	 * @return this view for chaining
	 */
	public TreeView<T> onExpand(final Consumer<TreeNode<T>> listener) {
		subscribe(EXPAND, typed(listener));
		return this;
	}

	/**
	 * Add a listener of {@link #COLLAPSE}, called for each node the user collapses.
	 * @param listener called with the node collapsed (not null)
	 * @return this view for chaining
	 */
	public TreeView<T> onCollapse(final Consumer<TreeNode<T>> listener) {
		subscribe(COLLAPSE, typed(listener));
		return this;
	}

	/**
	 * Add a listener of {@link #COLUMN_ACTION}, called for each click of the user in a column after the first one.
	 * @param listener called with the node and the column (not null)
	 * @return this view for chaining
	 */
	@SuppressWarnings("unchecked")
	public TreeView<T> onColumnAction(final Consumer<TreeColumnAction<T>> listener) {
		subscribe(COLUMN_ACTION, listener == null ? null
				: (final TreeColumnAction<?> action) -> listener.accept((TreeColumnAction<T>) action));
		return this;
	}

	/** A listener of the nodes of this tree as a listener of the event (every node of the tree holds a T). */
	@SuppressWarnings("unchecked")
	private Consumer<TreeNode<?>> typed(final Consumer<TreeNode<T>> listener) {
		return listener == null ? null : (final TreeNode<?> node) -> listener.accept((TreeNode<T>) node);
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public TreeView<T> onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public TreeView<T> onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public TreeView<T> id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public TreeView<T> tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public TreeView<T> tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public TreeView<T> shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public TreeView<T> visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public TreeView<T> grow() {
		super.grow();
		return this;
	}

	@Override
	public TreeView<T> grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public TreeView<T> stretch() {
		super.stretch();
		return this;
	}

	@Override
	public TreeView<T> stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public TreeView<T> align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public TreeView<T> minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public TreeView<T> minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public TreeView<T> minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public TreeView<T> maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public TreeView<T> maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public TreeView<T> maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public TreeView<T> width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public TreeView<T> height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public TreeView<T> widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public TreeView<T> heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public TreeView<T> clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public TreeView<T> clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public TreeView<T> focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public TreeView<T> tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public TreeView<T> style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public TreeView<T> disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public TreeView<T> cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
