/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TreeColumn;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The tree view: the lead node after a toggle, refused lists left untouched, the fit of a column, the sort arrow. */
class TreeViewSelectionTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static TreeColumn column(final String name, final boolean sortable) {
		final TreeColumn column = new TreeColumn(name, 100.0f, (gc, text, node, pos, size, selected) -> {
		});
		column.setTextOf(TreeNode::getLabel);
		column.setSortable(sortable);
		return column;
	}

	private static HeadlessUi show(final TreeView<String> tree) {
		return HeadlessUi.show(() -> Window.create("Tree").size(500, 400).content(Column.of(tree.grow())));
	}

	private static TreeNode<String> flatRoot(final String... labels) {
		final TreeNode<String> root = new TreeNode<>("root", "root");
		for (final String label : labels) {
			root.addChild(new TreeNode<>(label, label, true));
		}
		root.setExpanded(true);
		return root;
	}

	@Test
	void aControlClickThatRemovesTheLeadMovesItToAnotherChosenNode() {
		final TreeNode<String> root = flatRoot("alpha", "beta", "gamma");
		final TreeNode<String> alpha = root.getChildren().get(0);
		final TreeNode<String> beta = root.getChildren().get(1);
		final TreeView<String> tree = TreeView.create(root).showRoot(false).multiSelect(true);
		final List<String> events = new ArrayList<>();
		tree.onSelect(node -> events.add(node.getLabel()));
		final HeadlessUi ui = show(tree);
		ui.select(tree, alpha);
		ui.click(WidgetInternals.rowClickPoint(tree, beta), "ctrl");
		assertSame(beta, tree.getSelectedNode());
		assertEquals(List.of(alpha, beta), tree.getSelectedNodes());
		// the lead is toggled off: it is no longer the lead of a selection that does not hold it
		ui.click(WidgetInternals.rowClickPoint(tree, beta), "ctrl");
		assertEquals(List.of(alpha), tree.getSelectedNodes());
		assertSame(alpha, tree.getSelectedNode(), "the lead is still a chosen node");
		ui.click(WidgetInternals.rowClickPoint(tree, alpha), "ctrl");
		assertTrue(tree.getSelectedNodes().isEmpty());
		assertNull(tree.getSelectedNode(), "nothing is chosen: no lead");
		assertEquals(List.of("alpha", "beta", "beta", "alpha"), events, "each click tells the node it acted on");
	}

	@Test
	void aRefusedListOfNodesLeavesTheSelectionAsItWas() {
		final TreeNode<String> root = flatRoot("alpha", "beta");
		final TreeNode<String> alpha = root.getChildren().get(0);
		final TreeView<String> tree = TreeView.create(root).showRoot(false).multiSelect(true);
		show(tree);
		tree.setSelectedNode(alpha);
		final TreeNode<String> stranger = new TreeNode<>("x", "x");
		final List<TreeNode<String>> bad = List.of(root.getChildren().get(1), stranger);
		assertThrows(IllegalArgumentException.class, () -> tree.setSelectedNodes(bad));
		assertEquals(List.of(alpha), tree.getSelectedNodes());
		assertSame(alpha, tree.getSelectedNode());
	}

	@Test
	void aRefusedListOfChildrenChangesNothing() {
		final TreeNode<String> root = flatRoot("alpha");
		final TreeNode<String> fresh = new TreeNode<>("fresh", "fresh");
		final TreeNode<String> other = new TreeNode<>("other", "other");
		final TreeNode<String> owner = new TreeNode<>("owner", "owner");
		owner.addChild(other);
		final List<TreeNode<String>> withNull = new ArrayList<>();
		withNull.add(other);
		withNull.add(null);
		assertThrows(IllegalArgumentException.class, () -> root.addChildren(withNull));
		assertSame(owner, other.getParent(), "a node of the refused list kept its parent");
		assertThrows(IllegalArgumentException.class, () -> root.addChildren(List.of(fresh, other, fresh)));
		assertEquals(1, root.getChildren().size());
		assertNull(fresh.getParent());
		assertSame(owner, other.getParent());
		final TreeNode<String> alpha = root.getChildren().get(0);
		assertThrows(IllegalArgumentException.class, () -> alpha.addChildren(List.of(fresh, root)));
		assertTrue(alpha.getChildren().isEmpty());
		root.addChildren(List.of(fresh, other));
		assertEquals(3, root.getChildren().size());
	}

	@Test
	void fitColumnCountsTheIndentOfTheTreeColumn() {
		final TreeNode<String> root = new TreeNode<>("root", "root");
		final TreeNode<String> item = new TreeNode<>("item", "item");
		root.addChild(item);
		root.setExpanded(true);
		final TreeView<String> tree = TreeView.create(root).showRoot(false).column(column("Name", false));
		show(tree);
		tree.fitColumn(0);
		final float flat = tree.getColumnWidth(0);
		final TreeNode<String> deeper = new TreeNode<>("item", "item", true);
		item.addChild(deeper);
		item.setExpanded(true);
		tree.fitColumn(0);
		assertEquals(20.0f * Ewol.getUiScale(), tree.getColumnWidth(0) - flat, 1.5f,
				"the cell of the deeper node is one indent wider");
	}

	@Test
	void fitColumnKeepsTheRoomOfTheSortArrow() {
		final TreeNode<String> root = flatRoot("a");
		final TreeView<String> tree = TreeView.create(root).showRoot(false).column(column("A very long header", true))
				.column(column("A very long header", false));
		show(tree);
		tree.fitColumn(0);
		tree.fitColumn(1);
		assertEquals((10.0f + 6.0f) * Ewol.getUiScale(), tree.getColumnWidth(0) - tree.getColumnWidth(1), 1.0f,
				"the arrow and its gap");
	}

	@Test
	void theSortArrowOfARightAlignedColumnIsBeforeItsText() {
		final TreeView<String> tree = TreeView.create(flatRoot("a")).showRoot(false);
		show(tree);
		final float scale = Ewol.getUiScale();
		// a column from 100 to 200, its text from 140 to 190
		final float after = TestAccess.sortArrowX(tree, false, 100.0f, 100.0f * scale, 110.0f);
		final float before = TestAccess.sortArrowX(tree, true, 100.0f, 100.0f * scale, 140.0f);
		assertEquals(100.0f + 100.0f * scale - 16.0f * scale, after, 0.5f, "after the text: at the end of the column");
		assertEquals(140.0f - 16.0f * scale, before, 0.5f, "before the text, a gap away from it");
		assertTrue(before + 10.0f * scale <= 140.0f - 5.0f * scale);
	}

	@Test
	void aOnePixelJitterOnAColumnBorderKeepsTheFlexColumn() {
		final TreeColumn flex = column("Flex", false);
		flex.setFlex(true);
		final TreeColumn fixed = column("Fixed", false);
		fixed.setWidth(80.0f);
		final TreeView<String> tree = TreeView.create(flatRoot("a")).showRoot(false).column(flex).column(fixed);
		final HeadlessUi ui = show(tree);
		final float width = tree.getColumnWidth(0);
		final Vector2f border = new Vector2f(tree.getOrigin().x() + width, tree.getOrigin().y() + tree.getSize().y() - 6.0f);
		ui.drag(border, new Vector2f(border.x() + 1.0f, border.y()));
		assertTrue(flex.isFlex(), "a press and a jitter of one pixel is no resize");
		ui.resize(700, 400);
		ui.frame();
		assertTrue(tree.getColumnWidth(0) > width + 50.0f, "the flex column follows the window: " + tree.getColumnWidth(0));
		// a real drag still fixes the width
		final float wider = tree.getColumnWidth(0);
		final Vector2f edge = new Vector2f(tree.getOrigin().x() + wider, tree.getOrigin().y() + tree.getSize().y() - 6.0f);
		ui.drag(edge, new Vector2f(edge.x() - 40.0f, edge.y()));
		assertTrue(!flex.isFlex());
		assertEquals(wider - 40.0f, tree.getColumnWidth(0), 2.0f);
	}
}
