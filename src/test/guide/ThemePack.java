package guide;

import java.nio.file.Path;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class ThemePack {
	// themes/medieval/theme.json and its files (images/, fonts/, sounds/), or themes/medieval.zip of the same tree
	static Path packs = Path.of("themes");

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label problems = Label.create("");
		return Window.create("Theme packs").size(480, 240).content(Column.of(
				Label.title("A game"),
				Button.create("Medieval", () -> {
					final Theme theme = ThemeManager.load(packs.resolve("medieval"));   // every widget restyles itself
					// what was wrong, each with its fix: "Button 'border-radus': unknown key, did you mean ...?"
					problems.setText(String.join("\n", theme.validate()));
				}),
				Button.create("Light", () -> ThemeManager.set(Theme.LIGHT)),
				problems
		).gap(12).padding(16));
	}
}
