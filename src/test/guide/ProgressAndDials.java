package guide;

import java.time.Duration;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.ProgressLabel;
import org.atriasoft.ewol.widget.ProgressSize;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.TimerFormat;
import org.atriasoft.ewol.widget.Window;

public final class ProgressAndDials {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label heading = Label.create("Heading: 0°").id("heading");
		// a dial: drag the handle, click the ring, arrows and Home/End; snapped to 15 degrees
		final AngleSlider dial = AngleSlider.create().step(15).id("dial")
				.onChange(angle -> heading.setText("Heading: " + Math.round(angle) + "°"));
		// a bar with its value written in it, and one for a wait of unknown length
		final ProgressBar download = ProgressBar.create().range(0, 200).progress(50)
				.label(ProgressLabel.INSIDE).size(ProgressSize.LARGE).stretch().id("download");
		final ProgressBar waiting = ProgressBar.create().indeterminate(true).stretch().id("waiting");
		// a round one: the arc of a value, with the value in the middle
		final ProgressCircle level = ProgressCircle.create().progress(0.4f).showValue(true).id("level");
		final ProgressCircle busy = ProgressCircle.create().indeterminate(true).size(ProgressSize.SMALL);
		// a countdown with its own buttons; onEnd fires once, when it reaches 0
		final Label end = Label.muted("Running").id("end");
		final Timer countdown = Timer.countdown(Duration.ofSeconds(90)).buttons(true).id("countdown")
				.onEnd(() -> end.setText("Time is up"));
		final Timer stopwatch = Timer.stopwatch().format(TimerFormat.TENTHS).id("stopwatch");
		return Window.create("Progress and dials").size(520, 480).content(Column.of(
				Row.of(dial, heading).gap(12),
				download,
				waiting,
				Row.of(level, busy).gap(12),
				Row.of(countdown, end).gap(12),
				stopwatch
		).gap(12).padding(14));
	}
}
