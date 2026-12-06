package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.ChartModel;
import org.atriasoft.ewol.widget.chart.ChartSeries;
import org.atriasoft.ewol.widget.chart.ChartType;
import org.atriasoft.ewol.widget.chart.LegendPosition;

public final class Charts {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing yet").id("status");
		// the data: categories shared by the series; a change of the model redraws the charts that show it
		final ChartModel sales = ChartModel.of("Jan", "Feb", "Mar", "Apr", "May", "Jun")
				.add(ChartSeries.of("North", 12, 18, 9, 24, 20, 27))
				.add(ChartSeries.of("South", 7, 11, -4, 15, 12, 9))                 // below zero: under the zero line
				.add(ChartSeries.of("Target", 15, 15, 18, 20, 22, 25).kind(ChartType.LINE));   // a line over the bars
		final Chart bars = Chart.create(sales).yTitle("k€").id("bars")
				.onSelect(index -> status.setText("Month " + sales.getCategory(index)))     // a click or Enter
				.onSeriesToggle(series -> status.setText(series.getName() + (series.isVisible() ? " shown" : " hidden")));
		final ButtonGroup layout = ButtonGroup.single("Grouped", "Stacked").id("layout")
				.onChange(index -> bars.setStacked(index == 1));
		layout.setSelectedIndex(0);
		// points (x, y): a numeric x axis; fixed limits, the label of a value
		final Chart speed = Chart.create(new ChartModel()
				.add(ChartSeries.xy("Speed", new double[] { 0, 1, 2, 4, 6, 9 }, new double[] { 0, 12, 30, 41, 38, 50 })))
				.type(ChartType.LINE).showPoints(true).area(true).smooth(true).legend(LegendPosition.NONE)
				.yRange(0.0, 60.0).yFormat(value -> Math.round(value) + " km/h").xTitle("Time (s)").id("speed")
				.onPointAt(index -> status.setText(index < 0 ? "Left" : "Point " + index));    // -1: the pointer left
		return Window.create("Charts").size(820, 420).content(Column.of(
				layout,
				Row.of(bars.grow().stretch(), speed.grow().stretch()).gap(16).grow().stretch(),
				status
		).gap(12).padding(14));
	}
}
