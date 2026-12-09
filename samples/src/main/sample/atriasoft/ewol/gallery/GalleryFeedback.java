package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.ProgressLabel;
import org.atriasoft.ewol.widget.ProgressSize;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.Widget;

/** The gallery entries that tell the user how far a task is, or that something is on its way. */
public final class GalleryFeedback {
	private GalleryFeedback() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.FEEDBACK;
		final Class<?> source = GalleryFeedback.class;
		return List.of(
				new GalleryEntry("progressbar", family, source, GalleryFeedback::progressBar)
						.scenario(GalleryFeedback::progressBarScenario),
				new GalleryEntry("progresscircle", family, source, GalleryFeedback::progressCircle),
				new GalleryEntry("spinner", family, source, GalleryFeedback::spinner)
						.scenario(user -> user.pause(Duration.ofMillis(1600))),
				new GalleryEntry("skeleton", family, source, GalleryFeedback::skeleton),
				new GalleryEntry("skeletonloader", family, source, GalleryFeedback::skeletonLoader));
	}

	static Widget progressBar() {
		// gallery:begin progressbar
		final ProgressBar download = ProgressBar.create().range(0, 200).progress(50)
				.label(ProgressLabel.INSIDE).size(ProgressSize.LARGE).stretch();
		final ProgressBar waiting = ProgressBar.create().indeterminate(true).stretch();
		final Row buttons = Row.of(Button.create("+25", () -> download.setProgress(download.getProgress() + 25)),
				Button.create("Reset", () -> download.setProgress(0))).gap(8);
		return Column.of(download, waiting, buttons).gap(10).stretch();
		// gallery:end
	}

	static Widget progressCircle() {
		// gallery:begin progresscircle
		final ProgressCircle level = ProgressCircle.create().progress(0.4f).showValue(true);
		final ProgressCircle busy = ProgressCircle.create().indeterminate(true).size(ProgressSize.SMALL);
		return Row.of(level, busy).gap(16);
		// gallery:end
	}

	static Widget spinner() {
		// gallery:begin spinner
		return Column.of(Spinner.create("Loading..."), Spinner.create()).gap(8);
		// gallery:end
	}

	static Widget skeleton() {
		// gallery:begin skeleton
		return Row.of(
				Skeleton.circle(48),
				Column.of(Skeleton.lines(3), Skeleton.block(160, 24)).gap(8)).gap(12);
		// gallery:end
	}

	static Widget skeletonLoader() {
		// gallery:begin skeletonloader
		final SkeletonLoader loader = SkeletonLoader.of(Skeleton.lines(3));
		final Button load = Button.primary("Load", () -> loader.ready(Label.create("Here is your content.")));
		final Button again = Button.create("Wait again", loader::loading);
		return Column.of(loader, Row.of(load, again).gap(8)).gap(8);
		// gallery:end
	}

	private static void progressBarScenario(final GalleryDriver user) {
		user.pause(Duration.ofMillis(500));
		user.click(user.button("+25")).pause(Duration.ofMillis(500));
		user.click(user.button("+25")).pause(Duration.ofMillis(500));
		user.click(user.button("Reset")).pause(Duration.ofMillis(600));
	}
}
