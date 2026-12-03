package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuPopup;

/** Lists and trees: a TreeView, a AbstractCellList, both driven by the keyboard, and a MenuBar with menus. */
final class ShowcaseListsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.lists";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("lists", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Label menuStatus = Label.muted(tr("showcase.lists.menu.none"));
		final MenuBar bar = MenuBar.create()
				.menu(tr("showcase.lists.menu.file"), () -> MenuPopup.create()
						.item(tr("showcase.lists.menu.new"), null, "ctrl+n", () -> picked(menuStatus, "File > New"))
						.item(tr("showcase.lists.menu.open"), "folder", "ctrl+o", () -> picked(menuStatus, "File > Open"))
						.item(tr("showcase.lists.menu.save"), "save", "ctrl+s", () -> picked(menuStatus, "File > Save"))
						.separator()
						.disabledItem(tr("showcase.lists.menu.recent"))
						.separator()
						.item(tr("showcase.lists.menu.quit"), null, "alt+F4", () -> picked(menuStatus, "File > Quit")))
				.menu(tr("showcase.lists.menu.edit"), () -> MenuPopup.create()
						.item(tr("showcase.lists.menu.undo"), null, "ctrl+z", () -> picked(menuStatus, "Edit > Undo"))
						.item(tr("showcase.lists.menu.redo"), null, "ctrl+shift+z", () -> picked(menuStatus, "Edit > Redo"))
						.separator()
						.item(tr("showcase.lists.menu.copy"), null, "ctrl+c", () -> picked(menuStatus, "Edit > Copy"))
						.item(tr("showcase.lists.menu.paste"), null, "ctrl+v", () -> picked(menuStatus, "Edit > Paste")))
				.menu(tr("showcase.lists.menu.help"), () -> MenuPopup.create()
						.item(tr("showcase.lists.menu.about"), () -> picked(menuStatus, "Help > About")));
		bar.expand(false, false).fill(false, false).gravity(Gravity.LEFT);
		sections.add(section(tr("showcase.lists.menu"), bar, menuStatus));

		// The tree of the TestWidgetTreeView sample.
		final Label treeStatus = Label.muted(tr("showcase.lists.nothing"));
		final TreeView tree = (TreeView) new TestWidgetTreeView().getWidget();
		tree.onSelect(node -> treeStatus.setPropertyValue(tr("showcase.lists.selected", node.getLabel())))
				.onActivate(node -> info(tr("showcase.lists.activated"), node.getLabel()));
		tree.setPropertyMinSize(new Dimension2f(new Vector2f(280, 240), Distance.PIXEL));
		tree.expand(true, false).fill(true, false);
		final Widget treeSection = section(tr("showcase.lists.tree"), tree, treeStatus);

		final List<String> items = new ArrayList<>();
		for (int iii = 1; iii <= 40; iii++) {
			items.add(tr("showcase.lists.item", iii));
		}
		final Label listStatus = Label.muted(tr("showcase.lists.nothing"));
		final ShowcaseList list = new ShowcaseList(items,
				index -> listStatus.setPropertyValue(tr("showcase.lists.selected", items.get(index))),
				index -> info(tr("showcase.lists.activated"), items.get(index)));
		list.setPropertyMinSize(new Dimension2f(new Vector2f(280, 240), Distance.PIXEL));
		list.expand(true, false).fill(true, false);
		sections.add(row(treeSection, section(tr("showcase.lists.list"), list, listStatus)));
	}

	private static void picked(final Label status, final String path) {
		status.setPropertyValue(tr("showcase.lists.menu.picked", path));
	}
}
