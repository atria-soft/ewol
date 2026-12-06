package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.DrawerMode;
import org.atriasoft.ewol.widget.DrawerSide;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.SidebarVariant;
import org.atriasoft.ewol.widget.Window;

public final class Navigation {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label page = Label.create("Home").id("page").stretch();
		// the sidebar: groups of items, a count, an action shown on hover, sub-items that fold
		final Sidebar sidebar = new Sidebar().id("sidebar")
				.header(Label.heading("My app"))
				.add(SidebarGroup.create("Platform").add(
						SidebarItem.create("home", "Home").key("home"),
						SidebarItem.create("folder", "Inbox").key("inbox").badge(12)
								.action("plus", () -> page.setText("New message")),
						SidebarItem.create("folder", "Projects").add(
								SidebarItem.create(null, "Atria").key("atria"),
								SidebarItem.create(null, "Ewol").key("ewol"))))
				.add(SidebarItem.create("settings", "Settings").key("settings"))
				.variant(SidebarVariant.PLAIN)
				.side(DrawerSide.LEFT)
				.active("home");
		// onSelect is for the user only: setActive("home") above emitted nothing
		sidebar.onSelect(key -> page.setText(key));
		// the trigger collapses it to a rail (Ctrl+B does too); under 720 pixels it opens it as a drawer
		final Button trigger = sidebar.trigger().id("trigger");
		sidebar.setContent(Column.of(trigger, page).stretch());
		return Window.create("Navigation").size(900, 500).content(sidebar);
	}

	/** A drawer for the filters of a page: over the content, dimmed, closed by Escape, a click outside or its button. */
	static Window drawerWindow() {
		final Drawer drawer = new Drawer().id("drawer").side(DrawerSide.RIGHT).mode(DrawerMode.OVER).panelSize(280)
				.panel(Label.create("Filters"))
				.content(Label.create("The page").stretch());
		drawer.onOpen(() -> System.out.println("opened by the user"));   // setOpen(true) emits nothing
		final Button filters = drawer.hamburger().id("filters");
		return Window.create("Drawer").size(600, 400).content(Column.of(Row.of(filters), drawer.grow(1.0f)));
	}
}
