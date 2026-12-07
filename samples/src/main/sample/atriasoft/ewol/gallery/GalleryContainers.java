package sample.atriasoft.ewol.gallery;

import java.util.List;

import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Widget;

/** The gallery entries that place other widgets: rows, grids, stacks, scrolling, splitting. */
public final class GalleryContainers {
	private GalleryContainers() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.CONTAINERS;
		final Class<?> source = GalleryContainers.class;
		return List.of(
				new GalleryEntry("rowcolumn", family, source, GalleryContainers::rowColumn),
				new GalleryEntry("grid", family, source, GalleryContainers::grid),
				new GalleryEntry("stack", family, source, GalleryContainers::stack),
				new GalleryEntry("box", family, source, GalleryContainers::box),
				new GalleryEntry("section", family, source, GalleryContainers::section),
				new GalleryEntry("scrollview", family, source, GalleryContainers::scrollView),
				new GalleryEntry("splitpane", family, source, GalleryContainers::splitPane),
				new GalleryEntry("resizable", family, source, GalleryContainers::resizable),
				new GalleryEntry("spacer", family, source, GalleryContainers::spacer),
				new GalleryEntry("floatingpanel", family, source, GalleryContainers::floatingPanel));
	}

	static Widget rowColumn() {
		// gallery:begin rowcolumn
		final Row bar = Row.of(Button.create("Open"), Button.create("Save"), Spacer.flex(), Button.primary("Run"))
				.gap(8).stretch();
		final Row body = Row.of(Label.create("Left"), Label.create("The middle grows").grow(), Label.create("Right"))
				.gap(8).stretch();
		return Column.of(bar, body).gap(8).stretch();
		// gallery:end
	}

	static Widget grid() {
		// gallery:begin grid
		return Grid.create().columns(0, 1).gap(8)
				.addRow(Label.create("Wood"), ProgressBar.create().progress(0.7f).stretch())
				.addRow(Label.create("Stone"), ProgressBar.create().progress(0.3f).stretch())
				.addRow(Label.create("Iron"), ProgressBar.create().progress(0.5f).stretch());
		// gallery:end
	}

	static Widget stack() {
		// gallery:begin stack
		return Stack.create().add(
				Label.muted("new").align(Alignment.TOP_RIGHT),
				Box.panel(Label.create("A card under its badge")).minSize(200, 80));
		// gallery:end
	}

	static Widget box() {
		// gallery:begin box
		return Box.panel(Column.of(
				Label.heading("A panel"),
				Label.create("A Box draws the panel of the theme around its content.")).gap(4)).padding(8);
		// gallery:end
	}

	static Widget section() {
		// gallery:begin section
		return Section.create("Sound").checkable(true).checked(true)
				.add(Slider.create().range(0, 100).value(80).stretch(), CheckBox.create("Mute the music"));
		// gallery:end
	}

	static Widget scrollView() {
		// gallery:begin scrollview
		final Column lines = Column.create().gap(4);
		for (int line = 1; line <= 40; line++) {
			lines.add(Label.create("Line " + line));
		}
		final ScrollView scroll = ScrollView.create().content(lines).showHorizontal(false);
		scroll.height(150);
		return scroll;
		// gallery:end
	}

	static Widget splitPane() {
		// gallery:begin splitpane
		final SplitPane split = SplitPane.horizontal()
				.first(Box.panel(Label.create("Drag the bar")))
				.second(Box.panel(Label.create("between the two panes")))
				.splitPosition(0.4f);
		split.height(120);
		return split;
		// gallery:end
	}

	static Widget resizable() {
		// gallery:begin resizable
		return Resizable.of(Box.panel(Label.create("Drag my right and bottom edges")).minSize(200, 70))
				.edges(Resizable.Edge.RIGHT, Resizable.Edge.BOTTOM).gripVisible(true);
		// gallery:end
	}

	static Widget spacer() {
		// gallery:begin spacer
		return Column.of(
				Row.of(Label.create("Left"), Spacer.flex(), Label.create("Right")).stretch(),
				Row.of(Label.create("A"), Spacer.of(40), Label.create("40 pixels later")).stretch()).gap(8).stretch();
		// gallery:end
	}

	static Widget floatingPanel() {
		// gallery:begin floatingpanel
		final Label state = Label.muted("The panel is closed");
		final FloatingPanel tools = FloatingPanel.create("Tools")
				.content(Column.of(Label.create("Brush"), Button.create("Clear")).gap(8).padding(8))
				.bounds(40, 80, 260, 180)
				.onMove(bounds -> state.setText("Moved to " + Math.round(bounds.x()) + ", " + Math.round(bounds.y())))
				.onClose(() -> state.setText("The panel is closed"));
		return Column.of(Button.create("Show the panel", tools::show), state).gap(8);
		// gallery:end
	}
}
