package guide;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.atriasoft.etranslate.Formats;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.SortDirection;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.Window;

public final class Tables {
	record Entry(String name, long size) {}

	static final List<Entry> ENTRIES = entries(2000);

	static List<Entry> entries(final int count) {
		final List<Entry> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			list.add(new Entry(String.format("file-%04d.txt", (i * 7919) % count), (i * 4099L) % 100_000));
		}
		return list;
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a table: a column is a header, a text from a row, and the way to compare two rows (what a click on its header sorts)
		final Table<Entry> table = Table.<Entry>create().multiSelect(true).rows(ENTRIES).grow()
				.column(TableColumn.<Entry>of("Name", Entry::name).width(200).comparator(Comparator.comparing(Entry::name)))
				.column(TableColumn.<Entry>of("Size", entry -> Formats.bytes(entry.size())).width(100)
						.comparator(Comparator.comparingLong(Entry::size)))
				.emptyText("Nothing to show");
		// a status bar: sections named by an id, a text each; the last one is pushed to the right
		final StatusBar status = StatusBar.create().flexSection("selection", "No selection").rightSection("sort", "Not sorted");
		table.onSelectionChange(rows -> status.setText("selection", rows.size() + " selected"));    // the user's choice only
		table.onSortChange(change -> status.setText("sort", change.direction() == SortDirection.NONE ? "Not sorted"
				: "Sorted on column " + change.column()));
		// a toolbar: an icon, the text of its tooltip, the keys; a toggle tells its new state when the user presses it
		final Toolbar tools = Toolbar.horizontal().stretch()
				.button("clear", "delete", "Clear the selection", () -> {
					table.clearSelection();                          // a setter fires nothing: say it to the status bar
					status.setText("selection", "No selection");
				})
				.separator()
				.toggle("zebra", "view-sidebar", "Striped rows", null, true, table::setZebra);
		return Window.create("Tables").size(520, 420).content(Column.of(tools, table, status.stretch()));
	}
}
