package sample;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/** A widget user: containers, the window, the focus. */
public class Screen {
	public static int build(final Column panel, final Box box, final Label label) {
		panel.add(label);
		final int index = panel.subWidgetAdd(new Label("x"));
		panel.insert(0, new Label("first"));
		panel.remove(label);
		panel.clear();
		box.setContent(label);
		box.content(label);
		final Widget inside = box.getContent();
		box.setContent(null);
		final List<Widget> children = panel.getChildren();
		final Window window = label.getWindow();
		final Window shown = Ewol.getContext().getWindow();
		final Widget focused = Ewol.getContext().getFocusedWidget();
		children.forEach(Widget::requestRedraw);
		if (!label.isDisposed()) {
			label.dispose();
		}
		label.setMaxClickCount(2);
		inside.requestLayout();
		return index + (window == shown ? 1 : 0) + (focused == null ? 0 : 1);
	}

	public static void containers(final Window window, final SplitPane split, final Grid grid, final Label label) {
		window.setContent(split);
		split.setFirst(label);
		split.setSecond(grid);
		final Widget first = split.getFirst();
		grid.remove(first);
		grid.clear();
		Ewol.getContext().requestLayout();
	}

	public static void later(final Column panel, final Label label) {
		Ewol.runLater(() -> panel.add(label));
		List.of(label).forEach(panel::add);
	}
}
