/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A node of the tree of values of a {@link Sunburst}: a name, and a value or children.
 * <pre>{@code
 * final ChartNode budget = ChartNode.of("Budget",
 *         ChartNode.of("Research", ChartNode.of("Lab A", 40), ChartNode.of("Lab B", 25)),
 *         ChartNode.of("Sales", 30));
 * }</pre>
 *
 * <p>A leaf has the value it was given. A parent has the sum of its children, unless it was given a value of its own
 * ({@link #setValue(double)}): then the children take their share of that value, and the part they leave empty is an
 * empty part of the ring. A negative or not finite value counts as zero. A node is a plain value: build the tree, then
 * give it to the sunburst; a change made afterwards shows with {@link Sunburst#setRoot(ChartNode)} again.</p>
 */
public final class ChartNode {
	private final String name;
	private final List<ChartNode> children = new ArrayList<>();
	private double value = Double.NaN;
	private ChartNode parent = null;

	private ChartNode(final String name) {
		this.name = name == null ? "" : name;
	}

	/**
	 * A leaf.
	 * @param name the name shown in the section
	 * @param value its value
	 * @return the node
	 */
	public static ChartNode of(final String name, final double value) {
		final ChartNode node = new ChartNode(name);
		node.value = value;
		return node;
	}

	/**
	 * A parent whose value is the sum of its children.
	 * @param name the name shown in the section
	 * @param children its children, in order
	 * @return the node
	 */
	public static ChartNode of(final String name, final ChartNode... children) {
		final ChartNode node = new ChartNode(name);
		for (final ChartNode child : children) {
			node.add(child);
		}
		return node;
	}

	/** @return the name */
	public String getName() {
		return this.name;
	}

	/**
	 * Add a child (before the tree is given to a sunburst).
	 * @param child the child (not null, not this node, not an ancestor of it, and without a parent yet)
	 * @return this node
	 * @throws IllegalArgumentException when the child is null, this node, an ancestor of this node (a cycle), or already
	 *         the child of a node
	 */
	public ChartNode add(final ChartNode child) {
		if (child == null || child == this) {
			throw new IllegalArgumentException("a node cannot be added to itself, nor be null");
		}
		if (child.parent != null) {
			throw new IllegalArgumentException("the node '" + child.name + "' already has a parent");
		}
		for (ChartNode up = this.parent; up != null; up = up.parent) {
			if (up == child) {
				throw new IllegalArgumentException("the node '" + child.name + "' is an ancestor of '" + this.name + "'");
			}
		}
		child.parent = this;
		this.children.add(child);
		return this;
	}

	/**
	 * Give a parent a value of its own (else it is the sum of its children). When that value is smaller than the sum of
	 * the values of its children, the sum is used instead (the children fill the whole of the parent's part of the ring,
	 * and the shares of the tooltip are taken from that sum); a larger value leaves the rest of the part empty.
	 * @param value the value
	 * @return this node
	 */
	public ChartNode setValue(final double value) {
		this.value = value;
		return this;
	}

	/** @return the children, in order (read only) */
	public List<ChartNode> getChildren() {
		return Collections.unmodifiableList(this.children);
	}

	/** @return true for a node without children */
	public boolean isLeaf() {
		return this.children.isEmpty();
	}

	/** @return the value: the one given, else the sum of the values of the children; never negative */
	public double getValue() {
		if (Double.isFinite(this.value)) {
			return Math.max(0.0, this.value);
		}
		double sum = 0.0;
		for (final ChartNode child : this.children) {
			sum += child.getValue();
		}
		return sum;
	}

	/** @return the value the children share: the larger of the value of the node and the sum of its children's values */
	double getTotal() {
		double sum = 0.0;
		for (final ChartNode child : this.children) {
			sum += child.getValue();
		}
		return Math.max(getValue(), sum);
	}

	/** @return the number of levels of the tree under this node, this one included (a leaf: 1) */
	public int getDepth() {
		int deepest = 0;
		for (final ChartNode child : this.children) {
			deepest = Math.max(deepest, child.getDepth());
		}
		return deepest + 1;
	}

	@Override
	public String toString() {
		return this.name + "=" + this.getValue();
	}
}
