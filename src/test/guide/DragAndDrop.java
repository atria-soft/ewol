package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DragPayload;
import org.atriasoft.ewol.widget.DragSource;
import org.atriasoft.ewol.widget.DropTarget;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class DragAndDrop {
	static final String TASK = "guide/task";

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Drag a task");
		// two lists of one kind: a drag moves a task from one to the other, Ctrl held at the release copies it;
		// reorderable: a drag inside a list (or Ctrl+Up/Down on the selected row) reorders it. The list changes its
		// own items, onMove tells the application what the user did (a setter or the code never emits it)
		final ListView<String> todo = ListView.create("Write", "Test", "Ship").reorderable(true).dragKind(TASK)
				.onMove(move -> status.setText((move.copy() ? "Copied " : "Moved ") + move.item() + " to row " + move.toIndex()));
		final ListView<String> done = ListView.create("Plan").reorderable(true).dragKind(TASK)
				.onMove(move -> status.setText((move.copy() ? "Copied " : "Moved ") + move.item() + " to row " + move.toIndex()));
		// a widget of your own as the source of a drag: a payload (a kind, the object, its text), the text of the ghost
		final Label note = Label.create("Drag this note");
		DragSource.of(note, DragPayload.text("Buy bread")).label("Buy bread")
				.onDragEnd(end -> status.setText(end.dropped() ? "The note was taken" : "Nobody took the note"));
		// and as a target: the kinds it takes; the style shows drop-ok or drop-refused while a drag is over it
		final Label inbox = Label.create("Drop text here");
		DropTarget.of(inbox, DragPayload.TEXT, DragPayload.FILES).onDrop(drop -> {
			inbox.setText(drop.payload().is(DragPayload.FILES) ? drop.payload().files().size() + " files"
					: drop.payload().text());
		});
		return Window.create("Drag and drop").size(560, 420).content(Column.of(
				Row.of(todo, done).gap(8).grow(),
				note,
				inbox,
				status
		).gap(8).padding(12));
	}
}
