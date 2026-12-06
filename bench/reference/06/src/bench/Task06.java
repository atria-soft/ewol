package bench;

import java.util.HashMap;
import java.util.Map;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;

/** Reference solution of task 06: an editor shell. */
public final class Task06 {
	private final Map<String, String> saved = new HashMap<>();
	private final Map<String, String> edited = new HashMap<>();
	private String current;
	private final TreeNode<String> root = new TreeNode<>(null, "project");
	private TreeView<String> tree;
	private final Label title = Label.heading("No file").id("title");
	private final TextField editor = TextField.create().placeholder("").stretch().id("editor");
	private final Label status = Label.muted("Ready").id("status");
	private final Button saveButton = Button.create("Save");
	private boolean loading;

	private Task06() {
	}

	public static Window window() {
		return new Task06().build();
	}

	private void addFile(final TreeNode<String> folder, final String name) {
		this.saved.put(name, "contents of " + name);
		folder.addChild(new TreeNode<>(name, name, true));
	}

	private Window build() {
		final TreeNode<String> src = new TreeNode<>(null, "src");
		final TreeNode<String> doc = new TreeNode<>(null, "doc");
		addFile(src, "Main.java");
		addFile(src, "Util.java");
		addFile(doc, "readme.md");
		this.root.addChild(src);
		this.root.addChild(doc);
		this.tree = TreeView.<String>create(this.root).showRoot(false).id("tree")
				.onSelect(node -> {
					if (node.getData() != null) {
						open(node.getData());
					}
				});
		this.tree.expandAll();
		this.editor.onChange(text -> {
			if (this.current != null && !this.loading) {
				this.edited.put(this.current, text);
				refresh(null);
			}
		});
		this.saveButton.onClick(this::save);
		this.saveButton.setDisabled(true);
		final MenuBar bar = MenuBar.create()
				.menu("File", () -> Menu.create()
						.shortcutItem("New", "ctrl+n", this::newFile)
						.shortcutItem("Save", "ctrl+s", this::save))
				.menu("Help", () -> Menu.create().item("About", () -> { }));
		final Row toolbar = Row.of(Button.create("New", this::newFile), this.saveButton).gap(8).padding(4);
		final SplitPane split = SplitPane.horizontal().first(this.tree)
				.second(Column.of(this.title, this.editor).gap(8).padding(8)).splitPosition(0.25f).grow();
		return Window.create("Editor").size(900, 600)
				.content(Column.of(bar, toolbar, split.stretch(), Column.of(this.status).padding(4)))
				.shortcut("ctrl+s", this::save)
				.shortcut("ctrl+n", this::newFile);
	}

	private void open(final String name) {
		this.current = name;
		this.title.setText(name);
		this.loading = true;
		this.editor.setText(this.edited.getOrDefault(name, this.saved.get(name)));
		this.loading = false;
		refresh(null);
	}

	private boolean modified() {
		return this.current != null && !this.edited.getOrDefault(this.current, this.saved.get(this.current)).equals(this.saved.get(this.current));
	}

	private void refresh(final String message) {
		this.status.setText(message != null ? message : modified() ? "Modified" : "Ready");
		this.saveButton.setDisabled(!modified());
	}

	private void save() {
		if (!modified()) {
			return;
		}
		this.saved.put(this.current, this.edited.get(this.current));
		this.edited.remove(this.current);
		refresh("Saved " + this.current);
	}

	private void newFile() {
		String name = "untitled.txt";
		for (int iii = 2; this.saved.containsKey(name); iii++) {
			name = "untitled-" + iii + ".txt";
		}
		this.saved.put(name, "");
		final TreeNode<String> node = new TreeNode<>(name, name, true);
		this.root.addChild(node);
		this.tree.setSelectedNode(node);
		open(name);
	}
}
