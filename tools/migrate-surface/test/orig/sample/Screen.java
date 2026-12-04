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
		panel.subWidgetAdd(label);
		final int index = panel.subWidgetAdd(new Label("x"));
		panel.subWidgetAddStart(new Label("first"));
		panel.subWidgetRemove(label);
		panel.subWidgetRemoveAll();
		box.setSubWidget(label);
		box.child(label);
		final Widget inside = box.getSubWidget();
		box.subWidgetRemove();
		final List<Widget> children = panel.getSubWidgets();
		final Window window = label.getWindows();
		final Window shown = Ewol.getContext().getWindows();
		final Widget focused = Ewol.getContext().getWidgetManager().focusGet();
		children.forEach(Widget::markToRedraw);
		if (!label.isDestroyed()) {
			label.destroy();
		}
		label.setMouseLimit(2);
		inside.requestUpdateSize();
		return index + (window == shown ? 1 : 0) + (focused == null ? 0 : 1);
	}

	public static void containers(final Window window, final SplitPane split, final Grid grid, final Label label) {
		window.setSubWidget(split);
		split.setFirstWidget(label);
		split.setSecondWidget(grid);
		final Widget first = split.getFirstWidget();
		grid.subWidgetRemove(first);
		grid.subWidgetRemoveAll();
		Ewol.getContext().requestUpdateSize();
	}

	public static void later(final Column panel, final Label label) {
		Ewol.runLater(() -> panel.subWidgetAdd(label));
		List.of(label).forEach(panel::subWidgetAdd);
	}
}
