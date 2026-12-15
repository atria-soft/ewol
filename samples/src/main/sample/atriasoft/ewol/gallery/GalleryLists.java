package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.atriasoft.ewol.widget.CellEditor;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;

/** The gallery entries that show many items: lists, trees, tables, and the bars around them. */
public final class GalleryLists {
	private GalleryLists() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.LISTS;
		final Class<?> source = GalleryLists.class;
		return List.of(
				new GalleryEntry("listview", family, source, GalleryLists::listView),
				new GalleryEntry("treeview", family, source, GalleryLists::treeView),
				new GalleryEntry("table", family, source, GalleryLists::table),
				new GalleryEntry("tableedit", family, source, GalleryLists::tableEdit)
						.scenario(GalleryLists::tableEditScenario),
				new GalleryEntry("toolbar", family, source, GalleryLists::toolbar),
				new GalleryEntry("statusbar", family, source, GalleryLists::statusBar));
	}

	static Widget listView() {
		// gallery:begin listview
		record City(String name, String country) {
		}
		final List<City> all = List.of(new City("Paris", "France"), new City("Lyon", "France"),
				new City("Berlin", "Germany"), new City("Hamburg", "Germany"), new City("Rome", "Italy"));
		final Label status = Label.muted("Select a city");
		final ListView<City> cities = ListView.<City>create().items(all).itemText(City::name)
				.placeholder("No city matches")
				.onSelect(city -> status.setText(city.name() + " is in " + city.country()))
				.onActivate(city -> status.setText("Opened " + city.name()));
		final TextField filter = TextField.create().placeholder("Filter").stretch()
				.onChange(text -> cities.setItems(all.stream()
						.filter(city -> city.name().toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT))).toList()));
		cities.minHeight(150);
		return Column.of(filter, cities, status).gap(8);
		// gallery:end
	}

	static Widget treeView() {
		// gallery:begin treeview
		final Label status = Label.muted("Select a file");
		final TreeNode<String> root = new TreeNode<>(null, "Project");
		final TreeNode<String> src = new TreeNode<>(null, "src");
		src.addChild(new TreeNode<>("Main.java", "Main.java", true));
		src.addChild(new TreeNode<>("Util.java", "Util.java", true));
		root.addChild(src);
		root.addChild(new TreeNode<>("pom.xml", "pom.xml", true));
		final TreeView<String> tree = TreeView.create(root)
				.onSelect(node -> status.setText(node.getLabel()));
		tree.expandAll();
		tree.minHeight(150);
		return Column.of(tree, status).gap(8);
		// gallery:end
	}

	static Widget table() {
		// gallery:begin table
		record Planet(String name, long distance) {
		}
		final Label status = Label.muted("Click a header to sort");
		final Table<Planet> planets = Table.<Planet>create().multiSelect(true)
				.rows(List.of(new Planet("Mercury", 58), new Planet("Venus", 108), new Planet("Earth", 150),
						new Planet("Mars", 228)))
				.column(TableColumn.<Planet>of("Name", Planet::name).width(160)
						.comparator(Comparator.comparing(Planet::name)))
				.column(TableColumn.<Planet>of("Million km", planet -> String.valueOf(planet.distance())).width(120)
						.comparator(Comparator.comparingLong(Planet::distance)))
				.emptyText("Nothing to show")
				.onSelectionChange(rows -> status.setText(rows.size() + " selected"));
		planets.minHeight(160);
		return Column.of(planets, status).gap(8);
		// gallery:end
	}

	/** One row of the editable table of the gallery. */
	private static final class Supply {
		private String name;
		private double quantity;
		private boolean done;

		Supply(final String name, final double quantity, final boolean done) {
			this.name = name;
			this.quantity = quantity;
			this.done = done;
		}
	}

	static Widget tableEdit() {
		// gallery:begin tableedit
		final Label status = Label.muted("F2 or a double click edits a cell");
		final List<Supply> supplies = List.of(new Supply("Paper", 20, false), new Supply("Pens", 8, true),
				new Supply("Glue", 3, false), new Supply("Tape", 5, false), new Supply("Scissors", 2, true),
				new Supply("Stapler", 1, false));
		final Table<Supply> table = Table.<Supply>create().editable(true).rows(supplies)
				.column(TableColumn.<Supply>of("Item", supply -> supply.name).width(75)
						.editor(CellEditor.<Supply>text((supply, text) -> supply.name = text)
								.validate(text -> text.isBlank() ? "A name is needed" : null)))
				.column(TableColumn.<Supply>of("Done", supply -> supply.done ? "yes" : "no").width(60)
						.editor(CellEditor.<Supply>bool(supply -> supply.done, (supply, done) -> supply.done = done)))
				.column(TableColumn.<Supply>of("Qty", supply -> String.valueOf((int) supply.quantity)).width(55)
						.editor(CellEditor.<Supply>number(supply -> supply.quantity, (supply, quantity) -> supply.quantity = quantity)
								.range(0, 999).decimals(0)))
				.onCellEdit(edit -> status.setText("Column " + edit.column() + ": " + edit.oldText() + " -> " + edit.newText()));
		table.minHeight(190);
		return Column.of(table, status).gap(8);
		// gallery:end
	}

	private static void tableEditScenario(final GalleryDriver user) {
		user.pause(Duration.ofMillis(300));
		// the click on the middle of the table lands on a check cell (the Done column spans it) and toggles that row, which
		// also gives the table the focus; then the keys: Down chooses the first row, F2 edits the name, Tab goes to the quantity
		user.click(user.find(Table.class)).pause(Duration.ofMillis(700));
		user.press("down").press("F2").pause(Duration.ofMillis(500));
		user.type("Pencils").pause(Duration.ofMillis(500));
		user.press("tab").pause(Duration.ofMillis(500));
		user.type("12").pause(Duration.ofMillis(500));
		user.press("enter").pause(Duration.ofMillis(900));
	}

	static Widget toolbar() {
		// gallery:begin toolbar
		final Label status = Label.muted("Press a tool");
		final String noShortcut = null;
		final Toolbar tools = Toolbar.horizontal()
				.button("save", "save", "Save", () -> status.setText("Saved"))
				.button("delete", "delete", "Delete", () -> status.setText("Deleted"))
				.separator()
				.toggle("grid", "view-sidebar", "Show the grid", noShortcut, true,
						on -> status.setText(on ? "Grid shown" : "Grid hidden"));
		return Column.of(tools, status).gap(8);
		// gallery:end
	}

	static Widget statusBar() {
		// gallery:begin statusbar
		final StatusBar bar = StatusBar.create()
				.flexSection("message", "Ready")
				.section("line", "Line 12")
				.rightSection("encoding", "UTF-8");
		bar.stretch();
		return bar;
		// gallery:end
	}
}
