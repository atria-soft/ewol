package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;

public final class Containers {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a grid: rows from the top, the free width goes to the columns by weight (here the second one)
		final Grid stock = Grid.create().columns(0, 1).gap(8)
				.addRow(Label.create("Wood"), ProgressBar.create().progress(0.7f).stretch())
				.addRow(Label.create("Stone"), ProgressBar.create().progress(0.3f).stretch());
		// a long column in a scroll view: it scrolls when the room is short
		final Column lines = Column.create().gap(4);
		for (int iii = 1; iii <= 40; iii++) {
			lines.add(Label.create("Line " + iii));
		}
		// a stack: its children on top of each other, each placed by its own align
		final Stack badge = Stack.create().add(
				Label.muted("new").align(Alignment.TOP_RIGHT),       // the first child is on top
				Box.panel(Label.create("Card")).minSize(160, 80));
		// a section: a titled group; checkable, its tick shows or hides its content
		final Section sound = Section.create("Sound").checkable(true).checked(true)
				.add(Slider.create().range(0, 100).value(80).stretch());
		final Column left = Column.of(Label.heading("Stock"), stock, badge, sound).gap(12).padding(12);
		// a split pane: two panes and a bar the user drags; the panes fill their half
		return Window.create("Containers").size(720, 480).content(
				SplitPane.horizontal().first(left).second(ScrollView.create().content(lines)).splitPosition(0.55f));
	}
}
