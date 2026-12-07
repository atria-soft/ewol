package sample.atriasoft.ewol.gallery;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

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
