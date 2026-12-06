package sample.atriasoft.ewol;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.ProgressLabel;
import org.atriasoft.ewol.widget.ProgressSize;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.TimerFormat;
import org.atriasoft.ewol.widget.Widget;

/**
 * Progress and dials: an angle slider (snapped, and a gauge), progress bars of every size (determinate and
 * indeterminate), progress circles, a countdown and a stopwatch.
 */
final class ShowcaseProgressPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.progress";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("progress", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		// Dials
		final Label heading = Label.muted(tr("showcase.progress.dial.none"));
		final AngleSlider snapped = AngleSlider.create().step(15)
				.onChange(angle -> heading.setText(tr("showcase.progress.dial.changed", Math.round(angle))))
				.onChangeEnd(angle -> heading.setText(tr("showcase.progress.dial.ended", Math.round(angle))));
		final AngleSlider gauge = AngleSlider.create().range(0, 270).startAngle(225).value(135)
				.valueFormat(value -> Math.round(value / 270.0 * 100.0) + "%");
		final AngleSlider off = AngleSlider.create().value(200).disabled(true);
		sections.add(section(tr("showcase.progress.dials"),
				row(snapped, gauge, off),
				heading,
				Label.muted(tr("showcase.progress.dials.note"))));

		// Bars: one slider gives the value of the bars and the circles of the page
		final Label level = Label.muted(tr("showcase.progress.level", 40));
		final Slider slider = Slider.create().range(0, 1).value(0.4);
		final ProgressBar small = ProgressBar.create().size(ProgressSize.SMALL).progress(0.4f).stretch();
		final ProgressBar medium = ProgressBar.create().progress(0.4f).label(ProgressLabel.BESIDE).stretch();
		final ProgressBar large = ProgressBar.create().size(ProgressSize.LARGE).progress(0.4f)
				.label(ProgressLabel.INSIDE).stretch();
		final ProgressBar custom = ProgressBar.create().range(0, 200).progress(80)
				.label(ProgressLabel.BESIDE, value -> tr("showcase.progress.megabytes", Math.round(value))).stretch();
		final ProgressBar waitSmall = ProgressBar.create().size(ProgressSize.SMALL).indeterminate(true).stretch();
		final ProgressBar waitMedium = ProgressBar.create().indeterminate(true).stretch();
		final ProgressBar waitLarge = ProgressBar.create().size(ProgressSize.LARGE).indeterminate(true).stretch();

		// Circles
		final ProgressCircle circleSmall = ProgressCircle.create().size(ProgressSize.SMALL).progress(0.4f);
		final ProgressCircle circleMedium = ProgressCircle.create().progress(0.4f).showValue(true);
		final ProgressCircle circleLarge = ProgressCircle.create().size(ProgressSize.LARGE).progress(0.4f)
				.showValue(true);
		final ProgressCircle waitCircle = ProgressCircle.create().indeterminate(true);
		final ProgressCircle waitLargeCircle = ProgressCircle.create().size(ProgressSize.LARGE).indeterminate(true);

		slider.onChange(value -> {
			final float fraction = value.floatValue();
			small.setProgress(fraction);
			medium.setProgress(fraction);
			large.setProgress(fraction);
			custom.setProgress(fraction * 200.0f);
			circleSmall.setProgress(fraction);
			circleMedium.setProgress(fraction);
			circleLarge.setProgress(fraction);
			level.setText(tr("showcase.progress.level", Math.round(value * 100.0)));
		});
		sections.add(section(tr("showcase.progress.bars"),
				row(slider.grow(), level),
				small, medium, large, custom,
				Label.muted(tr("showcase.progress.bars.wait")),
				waitSmall, waitMedium, waitLarge));
		sections.add(section(tr("showcase.progress.circles"),
				row(circleSmall, circleMedium, circleLarge),
				Label.muted(tr("showcase.progress.circles.wait")),
				row(waitCircle, waitLargeCircle, ProgressCircle.create().size(ProgressSize.SMALL)
						.indeterminate(true))));

		// Timers
		final Label ended = Label.muted(tr("showcase.progress.timer.running"));
		final Timer countdown = Timer.countdown(Duration.ofSeconds(10)).buttons(true)
				.onEnd(() -> {
					ended.setText(tr("showcase.progress.timer.ended"));
					info(tr("showcase.progress.timer"), tr("showcase.progress.timer.ended"));
				})
				.onTick(left -> {
					if (left.isZero()) {
						return;
					}
					ended.setText(tr("showcase.progress.timer.running"));
				});
		final Timer stopwatch = Timer.stopwatch().format(TimerFormat.TENTHS).buttons(true);
		sections.add(section(tr("showcase.progress.timers"),
				// a grid: the names are as wide as the longer one, in any language, and the clocks line up
				Grid.create().columns(0, 0, 1).gap(8)
						.addRow(Label.create(tr("showcase.progress.countdown")), countdown, ended)
						.addRow(Label.create(tr("showcase.progress.stopwatch")), stopwatch),
				Label.muted(tr("showcase.progress.timers.note"))));
	}
}
