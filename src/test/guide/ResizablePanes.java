package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.Resizable.Edge;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Window;

public final class ResizablePanes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label size = Label.create("400 x 160").id("size");
		// a box the user resizes: the right and bottom edges by default, here every edge, between 360x100 and 600x320
		final Resizable notes = Resizable.of(Box.panel(TextArea.create().placeholder("Notes")))
				.edges(Edge.LEFT, Edge.RIGHT, Edge.TOP, Edge.BOTTOM)
				.width(400).height(160).minSize(360, 100).maxSize(600, 320)
				// the user's drag or keys only, never a setter: the new size and the edges dragged
				.onResize(resize -> size.setText(Math.round(resize.width()) + " x " + Math.round(resize.height())));
		// an invisible grip: the edge band is still there (and the cursor shows it), nothing is drawn until the focus
		final Resizable quiet = Resizable.of(Box.panel(Label.create("No grip"))).gripVisible(false)
				.edges(Edge.RIGHT).width(160).minWidth(100).maxWidth(320);
		return Window.create("Resizable").size(760, 440).content(Column.of(
				Row.of(Label.create("Size:"), size, Button.create("Reset", () -> notes.width(400).height(160))).gap(8),
				Row.of(notes, quiet).gap(24)
		).gap(12).padding(16));
	}
}
