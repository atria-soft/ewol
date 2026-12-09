package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadialItem;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.menu.MenuSeparator;

/** The gallery entries that offer a choice of actions: menus and rings. */
public final class GalleryMenus {
	private GalleryMenus() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.MENUS;
		final Class<?> source = GalleryMenus.class;
		return List.of(
				new GalleryEntry("menubar", family, source, GalleryMenus::menuBar).scenario(GalleryMenus::menuBarScenario),
				new GalleryEntry("menu", family, source, GalleryMenus::menu).scenario(GalleryMenus::menuScenario),
				new GalleryEntry("menuitem", family, source, GalleryMenus::menuItem),
				new GalleryEntry("menuseparator", family, source, GalleryMenus::menuSeparator),
				new GalleryEntry("radialmenu", family, source, GalleryMenus::radialMenu).scenario(GalleryMenus::radialMenuScenario));
	}

	static Widget menuBar() {
		// gallery:begin menubar
		final Label status = Label.muted("Ready");
		final MenuBar bar = MenuBar.create()
				.menu("File", () -> Menu.create()
						.item("New", "add", "ctrl+n", () -> status.setText("New"))
						.shortcutItem("Save", "ctrl+s", () -> status.setText("Saved"))
						.separator()
						.item("Quit", () -> status.setText("Quit")))
				.menu("Edit", () -> Menu.create()
						.shortcutItem("Undo", "ctrl+z", () -> status.setText("Undone"))
						.disabledItem("Redo"));
		return Column.of(bar, status).gap(8);
		// gallery:end
	}

	static Widget menu() {
		// gallery:begin menu
		final Label status = Label.muted("Press the button");
		final Button more = Button.create("More");
		more.onClick(() -> Menu.create()
				.item("Rename", () -> status.setText("Rename"))
				.item("Delete", "delete", () -> status.setText("Delete"))
				.anchorBelow(more)
				.show());
		return Row.of(more, status).gap(12);
		// gallery:end
	}

	static Widget menuItem() {
		// gallery:begin menuitem
		final Label status = Label.muted("Click an item");
		return Column.of(
				MenuItem.create("Save").icon("save").shortcut("ctrl+s").onClick(() -> status.setText("Saved")),
				MenuItem.create("Open").shortcut("ctrl+o").onClick(() -> status.setText("Opened")),
				status).gap(2);
		// gallery:end
	}

	static Widget menuSeparator() {
		// gallery:begin menuseparator
		return Column.of(MenuItem.create("Open"), MenuItem.create("Save"), MenuSeparator.create(),
				MenuItem.create("Quit")).gap(2);
		// gallery:end
	}

	static Widget radialMenu() {
		// gallery:begin radialmenu
		final Label status = Label.muted("Nothing chosen");
		final RadialMenu ring = RadialMenu.create(
				RadialItem.of("Attack", "edit").shortcut('a'),
				RadialItem.of("Heal", "plus"),
				RadialItem.of("Spells", "settings").sub(RadialItem.of("Fire"), RadialItem.of("Ice")),
				RadialItem.of("Drop", "delete").disabled(true))
				.onSelect(item -> status.setText("Chose " + item.getLabel()))
				.onCancel(() -> status.setText("Cancelled"));
		final Button open = Button.create("Open the ring",
				() -> ring.open(Ewol.getContext().getWindow(), 260, 180));
		return Row.of(open, status).gap(12);
		// gallery:end
	}

	private static void menuBarScenario(final GalleryDriver user) {
		user.click(user.button("File")).pause(Duration.ofMillis(400));
		user.press("down").pause(Duration.ofMillis(300));
		user.press("down").pause(Duration.ofMillis(400));
		user.press("up").pause(Duration.ofMillis(300));
		user.press("enter").pause(Duration.ofMillis(700));
		user.click(user.button("Edit")).pause(Duration.ofMillis(600));
		user.press("escape").pause(Duration.ofMillis(400));
	}

	private static void menuScenario(final GalleryDriver user) {
		user.click(user.button("More")).pause(Duration.ofMillis(500));
		user.press("down").pause(Duration.ofMillis(300));
		user.press("down").pause(Duration.ofMillis(400));
		user.press("up").pause(Duration.ofMillis(300));
		user.press("enter").pause(Duration.ofMillis(700));
	}

	private static void radialMenuScenario(final GalleryDriver user) {
		user.click(user.button("Open the ring")).pause(Duration.ofMillis(900));
		user.press("a").pause(Duration.ofMillis(500));
	}
}
