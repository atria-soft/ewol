package guide;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.etranslate.Formats;
import org.atriasoft.etranslate.Formats.ByteUnits;
import org.atriasoft.etranslate.Formats.DurationStyle;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Formatting {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label size = Label.create("").id("size");
		final Label count = Label.create("").id("count");
		final Label elapsed = Label.create("").id("elapsed");
		final Label items = Label.create("").id("items");
		// a label that tells "3 minutes ago" and keeps it right as time passes, and when the language changes
		final RelativeTimeLabel sent = new RelativeTimeLabel(Instant.now().minus(Duration.ofMinutes(3))).id("sent");
		final Runnable write = () -> {
			size.setText(Formats.bytes(1_500_000) + " / " + Formats.bytes(1_572_864, ByteUnits.BINARY));
			count.setText(Formats.number(1234567.891, 2) + " / " + Formats.percent(0.256));
			elapsed.setText(Formats.duration(Duration.ofMinutes(65)) + " / "
					+ Formats.duration(Duration.ofSeconds(7509), DurationStyle.CLOCK) + " / "
					+ Formats.duration(Duration.ofDays(3), DurationStyle.LONG));
			items.setText(Formats.list(List.of("red", "green", "blue")));
		};
		write.run();
		final Window window = Window.create("Formats").size(520, 260).content(Column.of(
				size, count, elapsed, items, sent,
				Row.of(Button.create("English", () -> ETranslate.setLanguage("EN")),
						Button.create("Français", () -> ETranslate.setLanguage("FR"))).gap(8)
		).gap(8).padding(12));
		// a text written by Formats is a string the widget keeps: write it again when the language changes
		ETranslate.onLanguageChange(window, (self, language) -> write.run());
		return window;
	}
}
