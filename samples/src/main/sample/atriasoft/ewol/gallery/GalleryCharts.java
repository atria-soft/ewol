package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.ChartModel;
import org.atriasoft.ewol.widget.chart.ChartNode;
import org.atriasoft.ewol.widget.chart.ChartSeries;
import org.atriasoft.ewol.widget.chart.ChartType;
import org.atriasoft.ewol.widget.chart.LegendPosition;
import org.atriasoft.ewol.widget.chart.Sunburst;

/** The gallery entries that draw data. */
public final class GalleryCharts {
	private GalleryCharts() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.CHARTS;
		final Class<?> source = GalleryCharts.class;
		return List.of(
				new GalleryEntry("chartbars", family, source, GalleryCharts::chartBars),
				new GalleryEntry("chartline", family, source, GalleryCharts::chartLine),
				new GalleryEntry("sunburst", family, source, GalleryCharts::sunburst).scenario(GalleryCharts::sunburstScenario)
							.canvas(560, 560));
	}

	static Widget sunburst() {
		// gallery:begin sunburst
		final Label status = Label.muted("Click a section to zoom, the centre goes up");
		final ChartNode budget = ChartNode.of("Budget",
				ChartNode.of("Research", ChartNode.of("Lab A", ChartNode.of("Staff", 28), ChartNode.of("Gear", 12)),
						ChartNode.of("Lab B", ChartNode.of("Staff", 16), ChartNode.of("Gear", 9))),
				ChartNode.of("Sales", ChartNode.of("North", ChartNode.of("Ads", 11), ChartNode.of("Travel", 7)),
						ChartNode.of("South", ChartNode.of("Ads", 8), ChartNode.of("Travel", 4))),
				ChartNode.of("Ops", ChartNode.of("Team X", ChartNode.of("Cloud", 10), ChartNode.of("Tools", 5)),
						ChartNode.of("Team Y", ChartNode.of("Cloud", 9), ChartNode.of("Tools", 6))));
		final Sunburst chart = Sunburst.create(budget).rings(3).id("sunburst")
				.valueFormat(value -> Math.round(value) + " k")
				.onSelect(node -> status.setText(node.getName() + ": " + Math.round(node.getValue()) + " k"));
		chart.minSize(520, 500);
		return Column.of(chart, status).gap(8);
		// gallery:end
	}

	private static void sunburstScenario(final GalleryDriver user) {
		final Sunburst chart = user.findById(Sunburst.class, "sunburst");
		user.click(chart).pause(Duration.ofMillis(400));
		user.press("right").pause(Duration.ofMillis(500));
		// the film ends on the zoomed ring, held about a second; the loop then goes back to the root (a new chart)
		user.press("enter").pause(Duration.ofMillis(1000));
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
