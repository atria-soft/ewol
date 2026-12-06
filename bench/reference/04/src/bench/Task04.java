package bench;

import java.util.List;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

/** Reference solution of task 04: a game options menu. */
public final class Task04 {
	private Task04() {
	}

	public static Window window() {
		Uri.setApplication(Task04.class, "bench/");
		final Select<String> scale = Select.create("100%", "125%", "150%").value("100%").id("scale");
		final Select<String> theme = Select.create("Light", "Dark", "Parchment").value("Light").id("theme");
		final Slider volume = Slider.create().range(0, 100).step(1).value(70).id("volume");
		final Label volumeText = Label.create("Volume: 70").id("volume-text");
		final TextField forward = TextField.create().text("W").id("key-forward");
		final TextField back = TextField.create().text("S").id("key-back");
		final TextField left = TextField.create().text("A").id("key-left");
		final TextField right = TextField.create().text("D").id("key-right");
		final Label summary = Label.muted("").id("summary");
		final Runnable refresh = () -> {
			final int level = (int) Math.round(volume.getValue());
			volumeText.setText("Volume: " + level);
			summary.setText("Scale " + scale.getValue() + " | Theme " + theme.getValue() + " | Volume " + level + " | Keys "
					+ forward.getText() + " " + back.getText() + " " + left.getText() + " " + right.getText());
		};
		scale.onChange(value -> {
			Ewol.setUiScale(Integer.parseInt(value.replace("%", "")) / 100f);
			refresh.run();
		});
		theme.onChange(value -> {
			switch (value) {
				case "Dark" -> ThemeManager.set(Theme.DARK);
				case "Parchment" -> ThemeManager.set(ThemeManager.load(new Uri("DATA", "theme/parchment.json", "bench")));
				default -> ThemeManager.set(Theme.LIGHT);
			}
			refresh.run();
		});
		volume.onChange(value -> refresh.run());
		for (final TextField field : List.of(forward, back, left, right)) {
			field.onChange(text -> refresh.run());
		}
		final Button reset = Button.create("Reset keys", () -> {
			forward.setText("W");
			back.setText("S");
			left.setText("A");
			right.setText("D");
			refresh.run();
		});
		refresh.run();
		return Window.create("Options").size(720, 800).content(Column.of(
				Form.create()
						.row("UI scale", scale)
						.row("Theme", theme)
						.row("Volume", Row.of(volume.grow(), volumeText).gap(8))
						.row("Forward", forward)
						.row("Back", back)
						.row("Left", left)
						.row("Right", right),
				reset,
				summary
		).gap(12).padding(12));
	}
}
