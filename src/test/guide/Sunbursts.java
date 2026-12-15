package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.ChartNode;
import org.atriasoft.ewol.widget.chart.Sunburst;

public final class Sunbursts {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Click a section").id("status");
		// a tree: a parent is the sum of its children; the root is the centre, its children the first ring
		final ChartNode budget = ChartNode.of("Budget",
				ChartNode.of("Research", ChartNode.of("Lab A", 40), ChartNode.of("Lab B", 25)),
				ChartNode.of("Sales", ChartNode.of("North", 18), ChartNode.of("South", 12)),
				ChartNode.of("Ops", ChartNode.of("Team X", ChartNode.of("Item 1", 10), ChartNode.of("Item 2", 5)), ChartNode.of("Team Y", 15)));
		// up to 4 rings; a click zooms into a section, the centre goes up; onSelect is for the user's actions only
		final Sunburst chart = Sunburst.create(budget).rings(3).valueFormat(value -> Math.round(value) + " k€").id("sunburst")
				.onSelect(node -> status.setText(node.getName() + ": " + Math.round(node.getValue()) + " k€"));
		return Window.create("Sunburst").size(480, 520).content(Column.of(chart.grow().stretch(), status).gap(12).padding(14));
	}
}
