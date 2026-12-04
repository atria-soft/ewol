package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.gale.key.KeyKeyboard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

/** A tree view follows its model by itself: a change of a node redraws it, a removed selection goes. */
class TreeViewModelTest {
	private TreeView<String> tree;
	private TreeNode<String> root;
	private TreeNode<String> alpha;
	private TreeNode<String> beta;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.root = new TreeNode<>("root", "root");
		this.alpha = new TreeNode<>("alpha", "alpha");
		this.beta = new TreeNode<>("beta", "beta");
		this.root.addChild(this.alpha);
		this.root.addChild(this.beta);
		this.root.setExpanded(true);
		this.tree = new TreeView<>();
		WidgetInternals.setSize(this.tree, new Vector2f(300, 200));
		this.tree.setRootNode(this.root);
		// the setup itself asked for a drawing: it is done
		TestAccess.consumeRedraw(this.tree);
		assertFalse(TestAccess.consumeRedraw(this.tree));
	}

	@Test
	void aChangeOfTheModelMarksTheViewToRedrawByItself() {
		this.root.addChild(new TreeNode<>("gamma", "gamma"));
		assertTrue(TestAccess.consumeRedraw(this.tree), "addChild");
		this.root.removeChild(this.beta);
		assertTrue(TestAccess.consumeRedraw(this.tree), "removeChild");
		this.alpha.setLabel("alpha 2");
		assertTrue(TestAccess.consumeRedraw(this.tree), "setLabel");
		this.alpha.setExpanded(true);
		assertTrue(TestAccess.consumeRedraw(this.tree), "setExpanded");
		assertFalse(TestAccess.consumeRedraw(this.tree), "nothing changed since");
	}

	@Test
	void aChangeDeepInTheTreeReachesTheViewToo() {
		final TreeNode<String> deep = new TreeNode<>("deep", "deep");
		this.alpha.addChild(deep);
		TestAccess.consumeRedraw(this.tree);
		deep.setLabel("deeper");
		assertTrue(TestAccess.consumeRedraw(this.tree));
	}

	@Test
	void aRemovedSelectedNodeClearsTheSelectionWithoutSelect() {
		final List<String> selected = new ArrayList<>();
		this.tree.onSelect(node -> selected.add(node.getData()));
		this.tree.setSelectedNode(this.beta);
		this.root.removeChild(this.beta);
		assertNull(this.tree.getSelectedNode());
		assertTrue(selected.isEmpty(), "the removal is not a selection: " + selected);
		// and the selection of a node of the tree goes on
		this.tree.setSelectedNode(this.alpha);
		this.alpha.addChild(new TreeNode<>("a1", "a1"));
		assertSame(this.alpha, this.tree.getSelectedNode());
	}

	@Test
	void theSelectListenerGetsTheNodeOfTheTypeOfTheTreeWithNoCast() {
		final List<String> upper = new ArrayList<>();
		this.tree.onSelect((final TreeNode<String> node) -> upper.add(node.getData().toUpperCase()));
		this.tree.setSelectedNode(this.root);
		UserInput.key(this.tree, KeyKeyboard.DOWN);
		assertEquals(List.of("ALPHA"), upper);
	}

	@Test
	void createFromTheRootTakesTheTypeOfItsData() {
		// TreeView.create().rootNode(root) would be a TreeView<Object>: create(root) infers TreeView<String>
		final TreeView<String> view = TreeView.create(this.root).showRoot(false);
		assertSame(this.root, view.getRootNode());
		view.setSelectedNode(this.alpha);
		final TreeNode<String> selected = view.getSelectedNode();
		assertEquals("alpha", selected.getData());
	}

	@Test
	void twoViewsOfOneTreeBothFollowItAndLeaveEachOtherAlone() {
		final TreeView<String> other = new TreeView<>();
		WidgetInternals.setSize(other, new Vector2f(300, 200));
		other.setRootNode(this.root);
		TestAccess.consumeRedraw(other);
		this.alpha.setLabel("alpha 2");
		assertTrue(TestAccess.consumeRedraw(this.tree), "the first view");
		assertTrue(TestAccess.consumeRedraw(other), "the second view");
		// the first view shows another tree: the second one still follows this one
		this.tree.setRootNode(new TreeNode<>("other", "other"));
		TestAccess.consumeRedraw(this.tree);
		this.beta.setLabel("beta 2");
		assertTrue(TestAccess.consumeRedraw(other), "the second view after the first left");
		assertFalse(TestAccess.consumeRedraw(this.tree), "the first view does not show this tree any more");
	}

	@Test
	void aNodeCannotBeUnderItself() {
		final TreeNode<String> deep = new TreeNode<>("deep", "deep");
		this.alpha.addChild(deep);
		final IllegalArgumentException self = assertThrows(IllegalArgumentException.class,
				() -> this.alpha.addChild(this.alpha));
		assertTrue(self.getMessage().contains("cannot be under itself"), self.getMessage());
		assertThrows(IllegalArgumentException.class, () -> deep.addChild(this.root));
		assertSame(this.alpha, deep.getParent());
	}
}
