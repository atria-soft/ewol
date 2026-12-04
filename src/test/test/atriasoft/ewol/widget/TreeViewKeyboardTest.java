package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The keys of a tree: arrows, Home/End, pages, expand and collapse, Enter, and the scroll that keeps
 * the selection in view.
 */
class TreeViewKeyboardTest {
	/** A tree that shows its scroll. */
	private static final class ProbeTree extends TreeView<String> {
		float scrollY() {
			return this.scrollOrigin.y();
		}
	}

	private ProbeTree tree;
	private TreeNode<String> root;
	private TreeNode<String> alpha;
	private TreeNode<String> alpha1;
	private TreeNode<String> alpha2;
	private TreeNode<String> beta;
	private TreeNode<String> gamma;
	private final List<String> events = new ArrayList<>();
	private final List<Subscription> subscriptions = new ArrayList<>();

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.events.clear();
		this.root = new TreeNode<>("root", "root");
		this.alpha = new TreeNode<>("alpha", "alpha");
		this.alpha1 = new TreeNode<>("alpha1", "alpha1", true);
		this.alpha2 = new TreeNode<>("alpha2", "alpha2", true);
		this.beta = new TreeNode<>("beta", "beta", true);
		this.gamma = new TreeNode<>("gamma", "gamma", true);
		this.alpha.addChild(this.alpha1);
		this.alpha.addChild(this.alpha2);
		this.root.addChild(this.alpha);
		this.root.addChild(this.beta);
		this.root.addChild(this.gamma);
		this.root.setExpanded(true);
		this.tree = new ProbeTree();
		WidgetInternals.setSize(this.tree, new Vector2f(300, 200));
		this.tree.setRootNode(this.root);
		this.subscriptions.clear();
		this.subscriptions
				.add(this.tree.subscribe(TreeView.EXPAND, node -> this.events.add("expand " + node.getLabel())));
		this.subscriptions
				.add(this.tree.subscribe(TreeView.COLLAPSE, node -> this.events.add("collapse " + node.getLabel())));
		this.subscriptions
				.add(this.tree.subscribe(TreeView.ACTIVATE, node -> this.events.add("activate " + node.getLabel())));
	}

	private boolean key(final KeyKeyboard type) {
		return WidgetInternals.systemEventEntry(this.tree, new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
	}

	private boolean enter(final boolean repeat) {
		return WidgetInternals.systemEventEntry(this.tree, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r', repeat));
	}

	@Test
	void downAndUpMoveTheSelection() {
		assertTrue(key(KeyKeyboard.DOWN));
		assertSame(this.root, this.tree.getSelectedNode());
		key(KeyKeyboard.DOWN);
		assertSame(this.alpha, this.tree.getSelectedNode());
		key(KeyKeyboard.DOWN);
		// alpha is collapsed: its children are not rows
		assertSame(this.beta, this.tree.getSelectedNode());
		key(KeyKeyboard.UP);
		assertSame(this.alpha, this.tree.getSelectedNode());
	}

	@Test
	void upWithoutSelectionGoesToTheLastRowAndTheSelectionStopsAtTheEnds() {
		key(KeyKeyboard.UP);
		assertSame(this.gamma, this.tree.getSelectedNode());
		key(KeyKeyboard.DOWN);
		assertSame(this.gamma, this.tree.getSelectedNode());
		key(KeyKeyboard.START);
		assertSame(this.root, this.tree.getSelectedNode());
		key(KeyKeyboard.UP);
		assertSame(this.root, this.tree.getSelectedNode());
		key(KeyKeyboard.END);
		assertSame(this.gamma, this.tree.getSelectedNode());
	}

	@Test
	void rightExpandsThenGoesToTheFirstChild() {
		this.tree.setSelectedNode(this.alpha);
		key(KeyKeyboard.RIGHT);
		assertTrue(this.alpha.isExpanded());
		assertSame(this.alpha, this.tree.getSelectedNode());
		assertEquals(List.of("expand alpha"), this.events);
		key(KeyKeyboard.RIGHT);
		assertSame(this.alpha1, this.tree.getSelectedNode());
		// a leaf: nothing more
		key(KeyKeyboard.RIGHT);
		assertSame(this.alpha1, this.tree.getSelectedNode());
	}

	@Test
	void leftCollapsesThenGoesToTheParent() {
		this.alpha.setExpanded(true);
		this.tree.setSelectedNode(this.alpha2);
		key(KeyKeyboard.LEFT);
		assertSame(this.alpha, this.tree.getSelectedNode());
		key(KeyKeyboard.LEFT);
		assertFalse(this.alpha.isExpanded());
		assertEquals(List.of("collapse alpha"), this.events);
		key(KeyKeyboard.LEFT);
		assertSame(this.root, this.tree.getSelectedNode());
		// the root has no parent
		key(KeyKeyboard.LEFT);
		assertSame(this.root, this.tree.getSelectedNode());
	}

	@Test
	void enterActivatesAndTogglesAFolderButNotOnRepeat() {
		this.tree.setSelectedNode(this.alpha);
		assertTrue(enter(false));
		assertTrue(this.alpha.isExpanded());
		assertEquals(List.of("expand alpha", "activate alpha"), this.events);
		enter(true);
		assertEquals(2, this.events.size(), "a held Enter does not activate again");
		this.tree.setSelectedNode(this.beta);
		enter(false);
		assertEquals("activate beta", this.events.get(this.events.size() - 1));
		assertFalse(this.beta.isExpanded());
	}

	@Test
	void enterWithoutSelectionOrWithNothingToDoIsLeftToTheDialog() {
		assertFalse(enter(false));
		assertTrue(this.events.isEmpty());
		this.tree.setSelectedNode(this.beta);
		for (final Subscription subscription : this.subscriptions) {
			subscription.unsubscribe();
		}
		this.events.clear();
		assertFalse(enter(false), "a leaf nobody listens to: not taken");
	}

	@Test
	void pagesMoveByMoreThanARow() {
		for (int iii = 0; iii < 60; iii++) {
			this.root.addChild(new TreeNode<>("n" + iii, "n" + iii, true));
		}
		key(KeyKeyboard.START);
		key(KeyKeyboard.PAGE_DOWN);
		final int firstPage = this.root.getChildren().indexOf(this.tree.getSelectedNode());
		assertTrue(firstPage > 2, "a page is more than a row: " + firstPage);
		key(KeyKeyboard.PAGE_UP);
		assertSame(this.root, this.tree.getSelectedNode());
	}

	@Test
	void theSelectionIsScrolledIntoView() {
		for (int iii = 0; iii < 60; iii++) {
			this.root.addChild(new TreeNode<>("n" + iii, "n" + iii, true));
		}
		key(KeyKeyboard.START);
		assertEquals(0.0f, this.tree.scrollY(), 0.01f);
		key(KeyKeyboard.END);
		assertTrue(this.tree.scrollY() > 0.0f, "the last row is out of the first screen");
		key(KeyKeyboard.START);
		assertEquals(0.0f, this.tree.scrollY(), 0.01f);
	}

	@Test
	void otherKeysAreLeftToTheOthers() {
		assertFalse(key(KeyKeyboard.F1));
		assertFalse(WidgetInternals.systemEventEntry(this.tree, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), 'a')));
	}
}
