package guide;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Theming {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a style of the application: it follows the palette of the theme, light or dark
		ThemeManager.defineStyle("Button.success", StyleDefinition.create()
				.extend("Button.primary")
				.set("background", "@success")
				.set(StyleState.HOVER, "background", "mix(@base, @shade, 0.12)"));
		return Window.create("Themes").size(480, 300).content(Column.of(
				Label.title("Settings"),
				Row.of(
						Button.create("Light", () -> ThemeManager.set(Theme.LIGHT)),
						Button.create("Dark", () -> ThemeManager.set(Theme.DARK))).gap(8),
				Button.create("Confirm", () -> {}).style("Button.success"),            // a style by its name
				Box.panel(Label.create("A card of the theme")),
				Label.create("A color set by the application wins").textColor(Color.ORANGE)
		).gap(12).padding(16));
	}
}
