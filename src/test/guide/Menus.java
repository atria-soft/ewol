package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;

public final class Menus {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Ready");
		// a menu bar: each menu is built when it opens; the shortcut of an item runs it from anywhere in the window
		final MenuBar bar = MenuBar.create()
				.menu("File", () -> Menu.create()
						.item("New", "add", "ctrl+n", () -> status.setText("New"))     // text, icon, shortcut, action
						.item("Save", null, "ctrl+s", () -> status.setText("Saved"))   // no icon: null
						.separator()
						.item("Quit", () -> Ewol.getContext().exit(0)))
				.menu("Edit", () -> Menu.create()
						.item("Undo", null, "ctrl+z", () -> status.setText("Undone"))
						.disabledItem("Redo"));
		// a menu under a button
		final Button more = Button.create("More");
		more.onClick(() -> Menu.create()
				.item("Rename", () -> status.setText("Rename"))
				.item("Delete", "delete", () -> status.setText("Delete"))
				.anchorBelow(more)
				.show());
		return Window.create("Menus").size(480, 320)
				.content(Column.of(bar, Column.of(more, status).gap(8).padding(12)))
				.shortcut("F5", () -> status.setText("Refreshed"));                // a shortcut of the whole window
	}
}
