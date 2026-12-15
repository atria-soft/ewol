package sample.atriasoft.ewol;

import java.time.Duration;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Random;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.ChartModel;
import org.atriasoft.ewol.widget.chart.ChartNode;
import org.atriasoft.ewol.widget.chart.ChartSeries;
import org.atriasoft.ewol.widget.chart.ChartType;
import org.atriasoft.ewol.widget.chart.LegendPosition;
import org.atriasoft.ewol.widget.chart.Sunburst;

/**
 * Charts: bars grouped or stacked, lines with their options, bars and a line together, fixed and automatic limits, a
 * live series fed by a timer.
 */
final class ShowcaseChartsPage extends ShowcasePage {
	private static final float CHART_HEIGHT = 280.0f;
	private static final float SMALL_HEIGHT = 220.0f;
	/** The values the live chart keeps. */
	private static final int LIVE_KEEP = 80;
	/** The points of the long series. */
	private static final int LONG_COUNT = 2000;

	@Override
	void fill(final List<Widget> sections) {
		sections.add(barsSection());
		sections.add(linesSection());
		sections.add(mixedSection());
		sections.add(limitsSection());
		sections.add(liveSection());
		sections.add(sunburstSection());
	}

	private static Widget sunburstSection() {
		final Label events = Label.muted(tr("showcase.charts.sunburst.none"));
		final ChartNode budget = ChartNode.of(tr("showcase.charts.sunburst.budget"),
				ChartNode.of(tr("showcase.charts.sunburst.research"),
						ChartNode.of("Lab A", ChartNode.of(tr("showcase.charts.sunburst.staff"), 28), ChartNode.of(tr("showcase.charts.sunburst.gear"), 12)),
						ChartNode.of("Lab B", ChartNode.of(tr("showcase.charts.sunburst.staff"), 16), ChartNode.of(tr("showcase.charts.sunburst.gear"), 9))),
				ChartNode.of(tr("showcase.charts.sunburst.sales"),
						ChartNode.of("North", ChartNode.of(tr("showcase.charts.sunburst.ads"), 11), ChartNode.of(tr("showcase.charts.sunburst.travel"), 7)),
						ChartNode.of("South", ChartNode.of(tr("showcase.charts.sunburst.ads"), 8), ChartNode.of(tr("showcase.charts.sunburst.travel"), 4))),
				ChartNode.of(tr("showcase.charts.sunburst.ops"),
						ChartNode.of("Team X", ChartNode.of("Cloud", 10), ChartNode.of(tr("showcase.charts.sunburst.tools"), 5)),
						ChartNode.of("Team Y", ChartNode.of("Cloud", 9), ChartNode.of(tr("showcase.charts.sunburst.tools"), 6))));
		final Sunburst chart = Sunburst.create(budget).rings(3).valueFormat(value -> Math.round(value) + " k€")
				.onSelect(node -> events.setText(tr("showcase.charts.event.select", node.getName())));
		chart.stretch().height(CHART_HEIGHT + 100.0f);
		final ButtonGroup rings = ButtonGroup.single("1", "2", "3", "4").select(2).onChange(index -> chart.setRings(index + 1));
		return section(tr("showcase.charts.sunburst"),
				Label.muted(tr("showcase.charts.sunburst.text")),
				row(Label.muted(tr("showcase.charts.sunburst.rings")), rings),
				events,
				chart);
	}

	/** The first months of the year, in the language of the moment. */
	private static ChartModel months(final int count) {
		final String[] names = new String[count];
		for (int iii = 0; iii < count; iii++) {
			names[iii] = Month.of(iii + 1).getDisplayName(TextStyle.SHORT, ETranslate.getLocale());
		}
		return ChartModel.of(names);
	}

	private static Widget barsSection() {
		final Label events = Label.muted(tr("showcase.charts.events.none"));
		final ChartModel model = months(6).add(ChartSeries.of(tr("showcase.charts.north"), 12, 18, 9, 24, 20, 27))
				.add(ChartSeries.of(tr("showcase.charts.south"), 7, 11, -4, 15, 12, 9))
				.add(ChartSeries.of(tr("showcase.charts.west"), 5, 8, 6, -3, 10, 14));
		final Chart chart = Chart.create(model).yTitle(tr("showcase.charts.sales"))
				.onSelect(index -> events.setText(tr("showcase.charts.event.select", model.getCategory(index))))
				.onPointAt(index -> events.setText(index < 0 ? tr("showcase.charts.event.left")
						: tr("showcase.charts.event.point", model.getCategory(index))))
				.onSeriesToggle(series -> events.setText(tr(series.isVisible() ? "showcase.charts.event.shown"
						: "showcase.charts.event.hidden", series.getName())));
		chart.stretch().height(CHART_HEIGHT);
		final ButtonGroup layout = ButtonGroup.single(tr("showcase.charts.grouped"), tr("showcase.charts.stacked"))
				.select(0).onChange(index -> chart.setStacked(index == 1));
		final ButtonGroup legend = ButtonGroup.single(tr("showcase.charts.legend.top"), tr("showcase.charts.legend.bottom"),
				tr("showcase.charts.legend.right"), tr("showcase.charts.legend.none"))
				.select(0).onChange(index -> chart.setLegend(LegendPosition.values()[index]));
		return section(tr("showcase.charts.bars"),
				row(layout, Label.muted(tr("showcase.charts.legend")), legend),
				events,
				chart);
	}

	/** A signal of {@link #LONG_COUNT} points: a slow wave, a faster one, some noise. */
	private static double[] longSignal() {
		final Random random = new Random(7);
		final double[] values = new double[LONG_COUNT];
		for (int iii = 0; iii < LONG_COUNT; iii++) {
			values[iii] = 40.0 * Math.sin(iii * 0.006) + 12.0 * Math.sin(iii * 0.05) + random.nextGaussian() * 4.0;
		}
		return values;
	}

	private static Widget linesSection() {
		final ChartModel monthly = months(12)
				.add(ChartSeries.of(tr("showcase.charts.visitors"), 120, 135, 128, 160, 190, 240, 310, 295, 210, 170, 140, 150))
				.add(ChartSeries.of(tr("showcase.charts.members"), 40, 52, 61, 70, 84, 95, 110, 118, 121, 126, 130, 141));
		final ChartModel signal = new ChartModel().add(ChartSeries.of(tr("showcase.charts.signal"), longSignal()));
		final Chart chart = Chart.create(monthly).type(ChartType.LINE).showPoints(true);
		chart.stretch().height(CHART_HEIGHT);
		final CheckBox points = CheckBox.create(tr("showcase.charts.points")).checked(true)
				.onChange(on -> chart.setShowPoints(on));
		final CheckBox area = CheckBox.create(tr("showcase.charts.area")).onChange(on -> chart.setArea(on));
		final CheckBox smooth = CheckBox.create(tr("showcase.charts.smooth")).onChange(on -> chart.setSmooth(on));
		final ButtonGroup data = ButtonGroup.single(tr("showcase.charts.data.monthly"), tr("showcase.charts.data.long", LONG_COUNT))
				.select(0).onChange(index -> chart.setModel(index == 0 ? monthly : signal));
		return section(tr("showcase.charts.lines"),
				row(points, area, smooth, data),
				chart);
	}

	private static Widget mixedSection() {
		final ChartModel model = months(6).add(ChartSeries.of(tr("showcase.charts.rain"), 62, 48, 55, 40, 71, 33))
				.add(ChartSeries.of(tr("showcase.charts.temperature"), 4, 6, 10, 14, 18, 23).kind(ChartType.LINE));
		final Chart chart = Chart.create(model).yFormat(value -> String.valueOf(Math.round(value)))
				.xTitle(tr("showcase.charts.mixed.axis"));
		chart.stretch().height(CHART_HEIGHT);
		return section(tr("showcase.charts.mixed"),
				Label.muted(tr("showcase.charts.mixed.text")),
				chart);
	}

	private static Widget limitsSection() {
		final double[] values = { 41, 44, 39, 47, 52, 49, 55, 51 };
		final Chart automatic = Chart.create(months(8).add(ChartSeries.of(tr("showcase.charts.score"), values)))
				.type(ChartType.LINE).area(true).legend(LegendPosition.NONE).yTitle(tr("showcase.charts.auto"));
		final Chart fixed = Chart.create(months(8).add(ChartSeries.of(tr("showcase.charts.score"), values)))
				.type(ChartType.LINE).area(true).legend(LegendPosition.NONE).yRange(0.0, 100.0).yTicks(4)
				.yFormat(value -> Math.round(value) + " %").yTitle(tr("showcase.charts.fixed"));
		automatic.grow().height(SMALL_HEIGHT);
		fixed.grow().height(SMALL_HEIGHT);
		return section(tr("showcase.charts.limits"),
				Label.muted(tr("showcase.charts.limits.text")),
				Row.of(automatic, fixed).gap(16).stretch());
	}

	private static Widget liveSection() {
		final Random random = new Random(3);
		final ChartSeries load = ChartSeries.of(tr("showcase.charts.load"));
		final ChartSeries average = ChartSeries.of(tr("showcase.charts.average"));
		final ChartModel model = new ChartModel().add(load).add(average);
		final Chart chart = Chart.create(model).type(ChartType.LINE).area(true).yRange(0.0, 100.0).legend(LegendPosition.RIGHT)
				.yFormat(value -> Math.round(value) + " %");
		chart.stretch().height(SMALL_HEIGHT);
		final CheckBox pause = CheckBox.create(tr("showcase.charts.pause"));
		final double[] state = { 50.0, 50.0 };
		// the chart holds its timer: it runs while the chart is on screen
		chart.every(Duration.ofMillis(250), () -> {
			if (pause.isChecked()) {
				return;
			}
			state[0] = Math.max(2.0, Math.min(98.0, state[0] + random.nextGaussian() * 9.0));
			state[1] = state[1] * 0.85 + state[0] * 0.15;
			load.push(state[0], LIVE_KEEP);
			average.push(state[1], LIVE_KEEP);
		});
		return section(tr("showcase.charts.live"),
				row(pause, Label.muted(tr("showcase.charts.live.text"))),
				chart);
	}
}
