package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;

/** Lists and trees: a TreeView, a AbstractCellList, both driven by the keyboard, a MenuBar with menus, a ListView. */
final class ShowcaseListsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.lists";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("lists", 7);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Label menuStatus = Label.muted(tr("showcase.lists.menu.none"));
		final MenuBar bar = MenuBar.create()
				.menu(tr("showcase.lists.menu.file"), () -> Menu.create()
						.item(tr("showcase.lists.menu.new"), null, "ctrl+n", () -> picked(menuStatus, "File > New"))
						.item(tr("showcase.lists.menu.open"), "folder", "ctrl+o", () -> picked(menuStatus, "File > Open"))
						.item(tr("showcase.lists.menu.save"), "save", "ctrl+s", () -> picked(menuStatus, "File > Save"))
						.separator()
						.disabledItem(tr("showcase.lists.menu.recent"))
						.separator()
						.item(tr("showcase.lists.menu.quit"), null, "alt+F4", () -> picked(menuStatus, "File > Quit")))
				.menu(tr("showcase.lists.menu.edit"), () -> Menu.create()
						.item(tr("showcase.lists.menu.undo"), null, "ctrl+z", () -> picked(menuStatus, "Edit > Undo"))
						.item(tr("showcase.lists.menu.redo"), null, "ctrl+shift+z", () -> picked(menuStatus, "Edit > Redo"))
						.separator()
						.item(tr("showcase.lists.menu.copy"), null, "ctrl+c", () -> picked(menuStatus, "Edit > Copy"))
						.item(tr("showcase.lists.menu.paste"), null, "ctrl+v", () -> picked(menuStatus, "Edit > Paste")))
				.menu(tr("showcase.lists.menu.help"), () -> Menu.create()
						.item(tr("showcase.lists.menu.about"), () -> picked(menuStatus, "Help > About")));
		bar.stretch(false).align(Alignment.LEFT);
		sections.add(section(tr("showcase.lists.menu"), bar, menuStatus));

		// The tree of the TestWidgetTreeView sample.
		final Label treeStatus = Label.muted(tr("showcase.lists.nothing"));
		@SuppressWarnings("unchecked")
		final TreeView<String> tree = (TreeView<String>) new TestWidgetTreeView().getWidget();
		tree.onSelect(node -> treeStatus.setText(tr("showcase.lists.selected", node.getLabel())))
				.onActivate(node -> info(tr("showcase.lists.activated"), node.getLabel()));
		tree.minSize(280, 240);
		// the tree and the list share the width of the page
		final Widget treeSection = section(tr("showcase.lists.tree"), tree, treeStatus).grow();

		final List<String> items = new ArrayList<>();
		for (int iii = 1; iii <= 40; iii++) {
			items.add(tr("showcase.lists.item", iii));
		}
		final Label listStatus = Label.muted(tr("showcase.lists.nothing"));
		final ShowcaseList list = new ShowcaseList(items,
				index -> listStatus.setText(tr("showcase.lists.selected", items.get(index))),
				index -> info(tr("showcase.lists.activated"), items.get(index)));
		list.minSize(280, 240);
		sections.add(row(treeSection, section(tr("showcase.lists.list"), list, listStatus).grow()));

		// A ListView: items of any type (here the cities of the form page), added and removed by the buttons.
		final Label viewStatus = Label.muted(tr("showcase.lists.nothing"));
		final ListView<String> cities = ListView.create(ShowcaseFormPage.CITIES)
				.placeholder(tr("showcase.lists.view.empty"))
				.onSelect(city -> viewStatus.setText(tr("showcase.lists.selected", city)))
				.onActivate(city -> info(tr("showcase.lists.activated"), city));
		cities.minHeight(240);
		final TextField newCity = TextField.create().placeholder(tr("showcase.lists.view.new"));
		final Runnable addCity = () -> {
			final String text = newCity.getText().strip();
			if (!text.isEmpty()) {
				cities.add(text).selectedItem(text);
				newCity.setText("");
			}
		};
		newCity.onSubmit(text -> addCity.run());
		final LinearLayout controls = row(newCity.grow(), Button.create(tr("showcase.lists.view.add"), addCity),
				Button.create(tr("showcase.lists.view.remove"), () -> cities.remove(cities.getSelectedItem())),
				Button.create(tr("showcase.lists.view.clear"), cities::clear));
		sections.add(section(tr("showcase.lists.view"), cities, viewStatus, controls));
	}

	private static void picked(final Label status, final String path) {
		status.setText(tr("showcase.lists.menu.picked", path));
	}
}
