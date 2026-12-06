package sample.atriasoft.ewol;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.DragPayload;
import org.atriasoft.ewol.widget.DropTarget;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;

/**
 * Drag and drop: a list the user reorders, two lists that exchange rows (a move, or a copy with Ctrl), a tree whose nodes
 * go into a folder or beside a row, a zone that takes the files of the file manager, and a target that refuses.
 */
final class ShowcaseDragDropPage extends ShowcasePage {
	/** The kind of the rows the two lists exchange. */
	private static final String TASK = "showcase/task";

	@Override
	String titleKey() {
		return "showcase.page.dragdrop";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("dragdrop", 6);
	}

	@Override
	void fill(final List<Widget> sections) {
		// a list the user reorders: a drag with a line, or Ctrl+Up / Ctrl+Down on the selected row
		final Label reorderStatus = Label.muted(tr("showcase.dragdrop.none"));
		final List<String> steps = new ArrayList<>();
		for (int iii = 1; iii <= 5; iii++) {
			steps.add(tr("showcase.dragdrop.step." + iii));
		}
		final ListView<String> reorder = ListView.create(steps).reorderable(true).onMove(move -> reorderStatus
				.setText(tr("showcase.dragdrop.reordered", move.item(), move.fromIndex() + 1, move.toIndex() + 1)));
		reorder.minSize(260, 170);
		sections.add(section(tr("showcase.dragdrop.reorder"), reorder, reorderStatus));

		// two lists of one kind: a row moves from one to the other, Ctrl held at the release copies it
		final Label betweenStatus = Label.muted(tr("showcase.dragdrop.none"));
		final ListView<String> todo = ListView.create(tr("showcase.dragdrop.task.1"), tr("showcase.dragdrop.task.2"),
				tr("showcase.dragdrop.task.3"), tr("showcase.dragdrop.task.4")).reorderable(true).dragKind(TASK);
		final ListView<String> done = ListView.create(tr("showcase.dragdrop.task.5"), tr("showcase.dragdrop.task.6"))
				.reorderable(true).dragKind(TASK);
		todo.onMove(move -> betweenStatus.setText(moveText(move)));
		done.onMove(move -> betweenStatus.setText(moveText(move)));
		todo.minSize(200, 170);
		done.minSize(200, 170);
		// a target that takes none of the kinds: the cursor says not allowed, the frame is red
		final Box refuser = Box.panel(Label.create(tr("showcase.dragdrop.refuse")));
		DropTarget.of(refuser, "showcase/nothing");
		sections.add(section(tr("showcase.dragdrop.between"),
				row(section(tr("showcase.dragdrop.todo"), todo).grow(), section(tr("showcase.dragdrop.done"), done).grow()),
				betweenStatus));
		sections.add(section(tr("showcase.dragdrop.refused"), refuser));

		// a tree: a node goes into a folder (its middle) or before / after a row (its top / bottom)
		final Label treeStatus = Label.muted(tr("showcase.dragdrop.none"));
		final TreeNode<String> root = new TreeNode<>(null, "Project", false);
		final TreeNode<String> src = new TreeNode<>(null, "src", false);
		src.addChild(new TreeNode<>("Main.java", "Main.java", true));
		src.addChild(new TreeNode<>("Utils.java", "Utils.java", true));
		final TreeNode<String> docs = new TreeNode<>(null, "docs", false);
		docs.addChild(new TreeNode<>("readme.md", "readme.md", true));
		root.addChild(src);
		root.addChild(docs);
		root.addChild(new TreeNode<>(null, "assets", false));
		root.addChild(new TreeNode<>("LICENSE", "LICENSE", true));
		final TreeView<String> tree = TreeView.create(root).showRoot(false).reorderable(true)
				.onMove(move -> treeStatus.setText(tr("showcase.dragdrop.tree.moved", move.node().getLabel(),
						move.toParent().getLabel(), move.toIndex() + 1)));
		tree.expandAll();
		tree.minSize(260, 200);
		sections.add(section(tr("showcase.dragdrop.tree"), tree, treeStatus));

		// files dropped from the file manager: the zone takes the kind "files" and lists their names
		final Label filesHint = Label.create(tr("showcase.dragdrop.files.hint"));
		final ListView<String> dropped = ListView.<String>create().placeholder(tr("showcase.dragdrop.files.empty"));
		dropped.minSize(260, 110);
		final Box zone = Box.panel(stack(filesHint, dropped));
		DropTarget.of(zone, DragPayload.FILES).onDrop(drop -> {
			final List<String> names = new ArrayList<>();
			for (final Path file : drop.payload().files()) {
				names.add(file.getFileName() == null ? file.toString() : file.getFileName().toString());
			}
			dropped.setItems(names);
			filesHint.setText(tr("showcase.dragdrop.files.count", names.size()));
		});
		sections.add(section(tr("showcase.dragdrop.files"), zone));
	}

	/** What the status says of a row the user moved or copied into a list. */
	private static String moveText(final ListView.Move move) {
		return tr(move.copy() ? "showcase.dragdrop.copied" : "showcase.dragdrop.moved", move.item(), move.toIndex() + 1);
	}
}
