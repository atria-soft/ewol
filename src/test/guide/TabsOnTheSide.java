package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TabPlacement;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Window;

public final class TabsOnTheSide {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Open");
		// the bar at the left: a column of tabs; closable tabs show a cross on the tab shown and under the pointer
		final TabView files = TabView.create()
				.tabsAt(TabPlacement.LEFT)
				.closableTabs(true)
				.tab("Main.java", "file", Label.create("class Main {}"))
				.tab("Notes.txt", "file", Label.create("Things to do"))
				.iconTab("settings", "Settings", Label.create("The settings"));
		// the view never removes a tab itself: the application decides, and the next tab comes
		files.onClose(index -> {
			status.setText("Closed " + files.getTabText(index));
			files.removeTab(index);
		});
		// a "+" under the last tab
		files.afterTabs(Button.icon("add", () -> {
			files.tab("New " + (files.getTabCount() + 1), "file", Label.create("An empty file"));
			files.select(files.getTabCount() - 1);
		}).tooltip("New file"));
		return Window.create("Tabs on the side").size(520, 320)
				.content(Column.of(files.grow(), status).gap(8).padding(12));
	}
}
