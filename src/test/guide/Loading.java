package guide;

import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.notification.Toast;

public final class Loading {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final ProgressBar progress = ProgressBar.create().stretch();
		final ListView<String> items = ListView.create();
		final Button load = Button.primary("Load", () -> {});
		load.onClick(() -> {
			load.setDisabled(true);
			// the slow work on a thread of its own; every widget call goes back to the UI thread
			new Thread(() -> {
				final List<String> loaded = new ArrayList<>();
				for (int iii = 1; iii <= 20; iii++) {
					loaded.add("Item " + iii);
					sleep(50);                                   // the slow part
					final float done = iii / 20.0f;
					Ewol.runLater(() -> progress.setProgress(done));
				}
				Ewol.runLater(() -> {
					items.setItems(loaded);
					load.setDisabled(false);
					Toast.info("Loaded", loaded.size() + " items").show();
				});
			}, "loader").start();
		});
		// a timer of a widget: it runs while the label is shown, and goes with it
		final Label clock = Label.muted("");
		clock.every(Duration.ofSeconds(1),
				() -> clock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))));
		return Window.create("Loading").size(480, 360).content(
				Column.of(load, progress, items, clock).gap(8).padding(12));
	}

	private static void sleep(final long millis) {
		try {
			Thread.sleep(millis);
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}
}
