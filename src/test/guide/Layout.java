package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class Layout {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		return Window.create("Layout").size(640, 480).content(Column.of(
				// a toolbar: the field takes the free width, the button keeps its size
				Row.of(Label.create("Search"), TextField.create().grow(), Button.create("Go")).gap(8),
				// a list grows and stretches by itself: it takes the free height
				ListView.create("Alpha", "Beta", "Gamma"),
				// a fixed width, centered in its slot
				Label.create("Centered, 200 px wide").width(200).align(Alignment.CENTER),
				// half of the width of the column
				TextField.create().placeholder("Half of the width").widthPercent(50),
				// buttons pushed to the right by a spacer that grows
				Row.of(Spacer.flex(), Button.create("Cancel"), Button.primary("OK", () -> {})).gap(8)
		).gap(8).padding(12));
	}
}
