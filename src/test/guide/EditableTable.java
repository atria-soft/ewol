package guide;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.CellEditor;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.Window;

public final class EditableTable {
	static final class Task {
		String title;
		double hours;
		String priority;
		boolean done;

		Task(final String title, final double hours, final String priority, final boolean done) {
			this.title = title;
			this.hours = hours;
			this.priority = priority;
			this.done = done;
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final List<Task> tasks = new ArrayList<>(List.of(new Task("Write the guide", 3, "High", false), new Task("Fix the theme", 1.5, "Low", true)));
		final Label log = Label.create("Nothing edited yet");
		// a column is edited when it has an editor: text, number, choice or check mark; F2 or a double click starts, Enter writes, Escape drops
		final Table<Task> table = Table.<Task>create().editable(true).rows(tasks).grow().stretch()
				.column(TableColumn.<Task>of("Title", task -> task.title).width(200)
						.editor(CellEditor.<Task>text((task, text) -> task.title = text).validate(text -> text.isBlank() ? "A title is needed" : null)))
				.column(TableColumn.<Task>of("Hours", task -> String.valueOf(task.hours)).width(80)
						.editor(CellEditor.<Task>number(task -> task.hours, (task, hours) -> task.hours = hours).range(0, 100).step(0.5).decimals(1)))
				.column(TableColumn.<Task>of("Priority", task -> task.priority).width(100)
						.editor(CellEditor.<Task, String>choice(List.of("Low", "Normal", "High"), task -> task.priority, value -> value,
								(task, value) -> task.priority = value)))
				.column(TableColumn.<Task>of("Done", task -> task.done ? "yes" : "no").width(60)
						.editor(CellEditor.<Task>bool(task -> task.done, (task, done) -> task.done = done)));
		// the setter has already written the row when this is told, and only the user's edits are told, never a setter of the code
		table.onCellEdit(edit -> log.setText("Column " + edit.column() + ": " + edit.oldText() + " -> " + edit.newText()));
		return Window.create("Editable table").size(520, 320).content(Column.of(table, log.stretch()));
	}
}
