/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * A node of the tree a {@link TreeView} shows: its data, its label, its children, expanded or not.
 * <pre>{@code
 * final TreeNode<City> france = new TreeNode<>(null, "France");      // data, label
 * france.addChild(new TreeNode<>(paris, "Paris", true));            // true: a leaf
 * france.setExpanded(true);
 * }</pre>
 * <p>A change of a node (a child added or removed, the label, the data, a state) redraws the view.</p>
 * @param <T> The type of data stored in this node.
 */
public class TreeNode<T> {
	private T data;
	private String label;
	private final List<TreeNode<T>> children;
	private TreeNode<T> parent;
	private boolean expanded;
	private boolean leaf;
	/** The views that show the tree, on its root only (null elsewhere, or when no view shows it). */
	private List<WeakReference<TreeView<?>>> views = null;

	/**
	 * Create a tree node with data and label.
	 * @param data The payload data.
	 * @param label The display label.
	 */
	public TreeNode(final T data, final String label) {
		this.data = data;
		this.label = label;
		this.children = new ArrayList<>();
		this.parent = null;
		this.expanded = false;
		this.leaf = false;
	}

	/**
	 * Create a tree node with data, label, and leaf flag.
	 * @param data The payload data.
	 * @param label The display label.
	 * @param leaf True if this node is a leaf (no expand chevron).
	 */
	public TreeNode(final T data, final String label, final boolean leaf) {
		this.data = data;
		this.label = label;
		this.children = new ArrayList<>();
		this.parent = null;
		this.expanded = false;
		this.leaf = leaf;
	}

	public T getData() {
		return this.data;
	}

	public void setData(final T data) {
		this.data = data;
		changed();
	}

	public String getLabel() {
		return this.label;
	}

	public void setLabel(final String label) {
		this.label = label;
		changed();
	}

	public List<TreeNode<T>> getChildren() {
		return Collections.unmodifiableList(this.children);
	}

	public TreeNode<T> getParent() {
		return this.parent;
	}

	public boolean isExpanded() {
		return this.expanded;
	}

	public void setExpanded(final boolean expanded) {
		if (this.expanded == expanded) {
			return;
		}
		this.expanded = expanded;
		changed();
	}

	public boolean isLeaf() {
		return this.leaf;
	}

	public void setLeaf(final boolean leaf) {
		this.leaf = leaf;
		changed();
	}

	/**
	 * Add a child node. Sets the child's parent to this node (it leaves its previous parent).
	 * @param child The child node to add.
	 * @throws IllegalArgumentException for a null child, or this node or one that holds it (a node has one place
	 *         in the tree)
	 */
	public void addChild(final TreeNode<T> child) {
		if (child == null) {
			throw new IllegalArgumentException("TreeNode.addChild(null): give a node");
		}
		insertChild(child.parent != this ? this.children.size() : this.children.size() - 1, child);
	}

	/**
	 * Insert a child node at a place among the children. The child leaves its previous parent first: a node moved
	 * inside the same parent goes to {@code index} of the children without it (moving the first of three to index 2
	 * makes it the last).
	 * @param index where it goes among the children (without it), 0 to their count
	 * @param child The child node to insert.
	 * @throws IllegalArgumentException for a null child, or this node or one that holds it (a node has one place
	 *         in the tree)
	 * @throws IndexOutOfBoundsException for an index out of 0 to the count of the children (without it)
	 */
	public void insertChild(final int index, final TreeNode<T> child) {
		if (child == null) {
			throw new IllegalArgumentException("TreeNode.insertChild(" + index + ", null): give a node");
		}
		if (!canHold(child)) {
			throw new IllegalArgumentException("TreeNode.insertChild(" + child.label
					+ "): the node holds '" + this.label + "' (or is it): a node cannot be under itself");
		}
		final int count = this.children.size() - (child.parent == this ? 1 : 0);
		if (index < 0 || index > count) {
			throw new IndexOutOfBoundsException("TreeNode.insertChild(" + index + ", " + child.label + "): '"
					+ this.label + "' has " + count + " other children (indexes 0 to " + count + ")");
		}
		final TreeNode<T> oldParent = child.parent;
		if (oldParent != null) {
			if (oldParent.root() != root()) {
				// another tree loses the node: its views must hear of it
				oldParent.removeChild(child);
			} else {
				oldParent.children.remove(child);
			}
		}
		child.parent = this;
		this.children.add(index, child);
		changed();
	}

	/**
	 * Whether a node can become a child of this one: it is not this node nor one of its parents (the tree has no
	 * cycle).
	 * @param child the node
	 * @return true when {@link #insertChild(int, TreeNode)} takes it
	 */
	public boolean canHold(final TreeNode<?> child) {
		if (child == null) {
			return false;
		}
		for (TreeNode<T> up = this; up != null; up = up.parent) {
			if (up == child) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Remove a child node. Clears the child's parent reference.
	 * @param child The child node to remove.
	 */
	public void removeChild(final TreeNode<T> child) {
		if (this.children.remove(child)) {
			child.parent = null;
			changed();
		}
	}

	/**
	 * Remove all children and clear their parent references.
	 */
	public void removeAllChildren() {
		for (final TreeNode<T> child : this.children) {
			child.parent = null;
		}
		this.children.clear();
		changed();
	}

	/**
	 * Put the children in another order (one change for the views, the selection is kept).
	 * @param order the order of two children
	 */
	public void sortChildren(final Comparator<? super TreeNode<T>> order) {
		this.children.sort(order);
		changed();
	}

	/**
	 * Add many children at once: one change for the views, not one per child.
	 * @param nodes the nodes to add at the end (each leaves its previous parent)
	 * @throws IllegalArgumentException for a null node, a node that holds this one (or is it) or a node given twice;
	 *         nothing is changed then
	 */
	public void addChildren(final List<? extends TreeNode<T>> nodes) {
		// every node is checked before the tree changes
		final Set<TreeNode<T>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (final TreeNode<T> child : nodes) {
			if (child == null || !canHold(child)) {
				throw new IllegalArgumentException("TreeNode.addChildren: a node is null or holds '" + this.label + "'");
			}
			if (!seen.add(child)) {
				throw new IllegalArgumentException("TreeNode.addChildren: '" + child.label + "' is given twice");
			}
		}
		for (final TreeNode<T> child : nodes) {
			if (child.parent != null) {
				child.parent.removeChild(child);
			}
			child.parent = this;
			this.children.add(child);
		}
		changed();
	}

	/**
	 * Get the depth of this node in the tree (root = 0).
	 * @return The depth level.
	 */
	public int getDepth() {
		int depth = 0;
		TreeNode<T> current = this.parent;
		while (current != null) {
			depth++;
			current = current.parent;
		}
		return depth;
	}

	/**
	 * Check if this node has children.
	 * @return True if this node has at least one child.
	 */
	public boolean hasChildren() {
		return !this.children.isEmpty();
	}

	/**
	 * Toggle the expanded state. No-op if this is a leaf node without children.
	 */
	public void toggleExpanded() {
		if (this.leaf && !hasChildren()) {
			return;
		}
		this.expanded = !this.expanded;
		changed();
	}

	/** Shown by one more view (this node is the root of its tree). */
	void attachView(final TreeView<?> view) {
		if (this.views == null) {
			this.views = new ArrayList<>(1);
		}
		this.views.add(new WeakReference<>(view));
	}

	/** No more shown by this view (and forget the views gone). */
	void detachView(final TreeView<?> view) {
		if (this.views == null) {
			return;
		}
		this.views.removeIf(ref -> ref.get() == null || ref.get() == view);
		if (this.views.isEmpty()) {
			this.views = null;
		}
	}

	private TreeNode<T> root() {
		TreeNode<T> top = this;
		while (top.parent != null) {
			top = top.parent;
		}
		return top;
	}

	/** Tell the views that show the tree (held by its root) that a node changed. */
	private void changed() {
		final TreeNode<T> top = root();
		if (top.views == null) {
			return;
		}
		for (final WeakReference<TreeView<?>> ref : new ArrayList<>(top.views)) {
			final TreeView<?> view = ref.get();
			if (view != null) {
				view.onModelChanged();
			}
		}
	}
}
