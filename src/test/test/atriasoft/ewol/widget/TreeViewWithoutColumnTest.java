/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A tree given no column draws the labels of its nodes (it drew only the chevrons: the labels came from the columns).
 */
class TreeViewWithoutColumnTest {
	/** A node that notes when its label is read: the label renderer reads it to print it. */
	private static final class NotedNode extends TreeNode<String> {
		private final List<String> printed;

		NotedNode(final String label, final boolean leaf, final List<String> printed) {
			super(label, label, leaf);
			this.printed = printed;
		}

		@Override
		public String getLabel() {
			this.printed.add(super.getLabel());
			return super.getLabel();
		}
	}

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@Test
	void aTreeWithoutColumnPrintsTheLabelOfEachRow() {
		final List<String> printed = new ArrayList<>();
		final NotedNode root = new NotedNode("Cities", false, printed);
		root.addChild(new NotedNode("Paris", true, printed));
		root.addChild(new NotedNode("Berlin", true, printed));
		root.setExpanded(true);
		HeadlessUi.show(() -> Window.create("Tree").size(300, 200)
				.content(Column.of(TreeView.create(root).showRoot(false))));
		assertEquals(List.of("Paris", "Berlin"), printed.stream().distinct().toList());
	}
}
