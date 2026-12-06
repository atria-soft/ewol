package guide;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;

public final class Lists {
	record City(String name, String country) {}

	static final List<City> CITIES = List.of(new City("Paris", "France"), new City("Lyon", "France"),
			new City("Berlin", "Germany"), new City("Hamburg", "Germany"), new City("Rome", "Italy"));

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Select a city");
		// a list of records: itemText says what a row shows
		final ListView<City> cities = ListView.<City>create().items(CITIES).itemText(City::name)
				.placeholder("No city matches")
				.onSelect(city -> status.setText(city.name() + " is in " + city.country()))
				.onActivate(city -> status.setText("Opened " + city.name()));    // double click or Enter
		// a filter: the list shows a new list of items, the selection follows its item; a setter never fires onSelect,
		// so the code that takes the selected item out says it itself
		final TextField filter = TextField.create().placeholder("Filter").stretch().onChange(text -> {
			final City before = cities.getSelectedItem();
			cities.setItems(CITIES.stream().filter(city -> city.name().toLowerCase().contains(text.toLowerCase())).toList());
			if (before != null && cities.getSelectedItem() == null) {
				status.setText("Select a city");
			}
		});
		// a tree: a model of nodes (data, label); a change of the model redraws the view
		final TreeNode<City> root = new TreeNode<>(null, "Cities");
		for (final String country : List.of("France", "Germany", "Italy")) {
			final TreeNode<City> group = new TreeNode<>(null, country);
			CITIES.stream().filter(city -> city.country().equals(country))
					.forEach(city -> group.addChild(new TreeNode<>(city, city.name(), true)));   // true: a leaf
			root.addChild(group);
		}
		final TreeView<City> tree = TreeView.create(root).showRoot(false)
				.onSelect(node -> status.setText(node.getData() == null ? node.getLabel() : node.getData().name()));
		tree.expandAll();
		return Window.create("Lists").size(560, 420).content(Column.of(
				filter,                                         // stretch(): the whole width of the column
				Row.of(cities, tree).gap(8).grow(),             // the row takes the free height, the lists fill it
				status
		).gap(8).padding(12));
	}
}
