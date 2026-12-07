package sample.atriasoft.ewol.gallery;

import java.util.List;

import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.ChartModel;
import org.atriasoft.ewol.widget.chart.ChartSeries;
import org.atriasoft.ewol.widget.chart.ChartType;
import org.atriasoft.ewol.widget.chart.LegendPosition;

/** The gallery entries that draw data. */
public final class GalleryCharts {
	private GalleryCharts() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.CHARTS;
		final Class<?> source = GalleryCharts.class;
		return List.of(
				new GalleryEntry("chartbars", family, source, GalleryCharts::chartBars),
				new GalleryEntry("chartline", family, source, GalleryCharts::chartLine));
	}

	static Widget chartBars() {
		// gallery:begin chartbars
		final Label status = Label.muted("Click a bar, or a name of the legend");
		final ChartModel sales = ChartModel.of("Jan", "Feb", "Mar", "Apr", "May", "Jun")
				.add(ChartSeries.of("North", 12, 18, 9, 24, 20, 27))
				.add(ChartSeries.of("South", 7, 11, -4, 15, 12, 9))
				.add(ChartSeries.of("Target", 15, 15, 18, 20, 22, 25).kind(ChartType.LINE));
		final Chart bars = Chart.create(sales).yTitle("k euros")
				.onSelect(index -> status.setText("Month " + sales.getCategory(index)))
				.onSeriesToggle(series -> status.setText(series.getName() + (series.isVisible() ? " shown" : " hidden")));
		bars.minSize(380, 220);
		final ButtonGroup layout = ButtonGroup.single("Grouped", "Stacked")
				.onChange(index -> bars.setStacked(index == 1));
		layout.setSelectedIndex(0);
		return Column.of(layout, bars, status).gap(8);
		// gallery:end
	}

	static Widget chartLine() {
		// gallery:begin chartline
		final Label status = Label.muted("Move the pointer over the line");
		final Chart speed = Chart.create(new ChartModel()
				.add(ChartSeries.xy("Speed", new double[] {0, 1, 2, 4, 6, 9}, new double[] {0, 12, 30, 41, 38, 50})))
				.type(ChartType.LINE).showPoints(true).area(true).smooth(true).legend(LegendPosition.NONE)
				.yRange(0.0, 60.0).yFormat(value -> Math.round(value) + " km/h").xTitle("Time (s)")
				.onPointAt(index -> status.setText(index < 0 ? "Left" : "Point " + index));
		speed.minSize(380, 220);
		return Column.of(speed, status).gap(8);
		// gallery:end
	}
}
