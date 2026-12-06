package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.junit.jupiter.api.Test;

class Task06Acceptance extends AcceptanceBase {
	@SuppressWarnings("unchecked")
	private static TreeView<Object> tree(final HeadlessUi ui) {
		return byId(ui, TreeView.class, "tree");
	}

	private static TreeNode<Object> node(final HeadlessUi ui, final String label) {
		final List<TreeNode<Object>> todo = new ArrayList<>();
		todo.add(tree(ui).getRootNode());
		final List<String> seen = new ArrayList<>();
		while (!todo.isEmpty()) {
			final TreeNode<Object> node = todo.remove(0);
			if (label.equals(node.getLabel())) {
				return node;
			}
			seen.add(node.getLabel());
			todo.addAll(node.getChildren());
		}
		throw new AssertionError("no node of the tree is labelled \"" + label + "\"; the nodes: " + seen);
	}

	private static void open(final HeadlessUi ui, final String file) {
		ui.select(tree(ui), node(ui, file));
	}

	private static String title(final HeadlessUi ui) {
		return byId(ui, Label.class, "title").getText();
	}

	private static String status(final HeadlessUi ui) {
		return byId(ui, Label.class, "status").getText();
	}

	private static TextField editor(final HeadlessUi ui) {
		return byId(ui, TextField.class, "editor");
	}

	private static void append(final HeadlessUi ui, final String text) {
		ui.click(editor(ui)).press("end").type(text);
	}

	@Test
	void startState() {
		final HeadlessUi ui = show("bench.Task06");
		assertEquals("No file", title(ui));
		assertEquals("Ready", status(ui));
		assertEquals("", editor(ui).getText());
		assertTrue(ui.button("Save").isDisabled(), "Save is disabled with no file");
		node(ui, "Main.java");
		node(ui, "Util.java");
		node(ui, "readme.md");
		final double window = ui.getWindow().getSize().x();
		final double width = tree(ui).getSize().x();
		assertTrue(width > window * 0.15 && width < window * 0.35, "the tree takes about a quarter of the window: " + width + " of " + window);
		assertTrue(ui.button("File") != null && ui.button("Help") != null, "the menus File and Help");
	}

	@Test
	void choosingAFileShowsIt() {
		final HeadlessUi ui = show("bench.Task06");
		open(ui, "Main.java");
		assertEquals("Main.java", title(ui));
		assertEquals("contents of Main.java", editor(ui).getText());
		assertEquals("Ready", status(ui));
		open(ui, "readme.md");
		assertEquals("readme.md", title(ui));
		assertEquals("contents of readme.md", editor(ui).getText());
		ui.checkLayout();
	}

	@Test
	void editingSavingAndKeepingTheText() {
		final HeadlessUi ui = show("bench.Task06");
		open(ui, "Main.java");
		append(ui, "!");
		assertEquals("contents of Main.java!", editor(ui).getText());
		assertEquals("Modified", status(ui));
		assertFalse(ui.button("Save").isDisabled(), "Save is enabled with an unsaved change");

		open(ui, "Util.java");
		assertEquals("contents of Util.java", editor(ui).getText());
		assertEquals("Ready", status(ui), "Util.java has no unsaved change");
		assertTrue(ui.button("Save").isDisabled());
		open(ui, "Main.java");
		assertEquals("contents of Main.java!", editor(ui).getText(), "the edited text is kept");
		assertEquals("Modified", status(ui));

		ui.press("ctrl+s");
		assertEquals("Saved Main.java", status(ui), "Ctrl+S saves while the text field has the focus");
		assertTrue(ui.button("Save").isDisabled(), "nothing left to save");
		open(ui, "Util.java");
		open(ui, "Main.java");
		assertEquals("contents of Main.java!", editor(ui).getText(), "the saved text stays");
		assertEquals("Ready", status(ui));
	}

	@Test
	void theThreeWaysToSave() {
		final HeadlessUi ui = show("bench.Task06");
		open(ui, "Util.java");
		append(ui, "1");
		ui.click(ui.button("Save"));
		assertEquals("Saved Util.java", status(ui), "the toolbar button saves");
		append(ui, "2");
		assertEquals("Modified", status(ui));
		ui.click(ui.button("File"));
		ui.selectMenuItem("Save");
		assertEquals("Saved Util.java", status(ui), "the File menu saves");
		assertEquals("contents of Util.java12", editor(ui).getText());
		ui.checkLayout();
	}

	@Test
	void newFiles() {
		final HeadlessUi ui = show("bench.Task06");
		open(ui, "Main.java");
		append(ui, "!");
		ui.press("ctrl+n");
		assertEquals("untitled.txt", title(ui));
		assertEquals("", editor(ui).getText());
		assertEquals("Ready", status(ui));
		node(ui, "untitled.txt");
		append(ui, "hello");
		assertEquals("Modified", status(ui));
		ui.click(ui.button("New"));
		assertEquals("untitled-2.txt", title(ui), "the toolbar button creates a file too");
		ui.click(ui.button("File"));
		ui.selectMenuItem("New");
		assertEquals("untitled-3.txt", title(ui), "the File menu creates a file too");
		open(ui, "untitled.txt");
		assertEquals("hello", editor(ui).getText(), "the first new file kept its text");
		open(ui, "Main.java");
		assertEquals("contents of Main.java!", editor(ui).getText());
		ui.checkLayout();
	}
}
