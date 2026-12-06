package bench;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

/** Reference solution of task 08: the medieval look comes from a theme file. */
public final class Task08 {
	private Task08() {
	}

	public static Window window() {
		Uri.setApplication(Task08.class, "bench/");
		ThemeManager.set(ThemeManager.load(new Uri("DATA", "theme/medieval.json", "bench")));
		final Label motto = Label.create("Speak, friend, and enter").id("motto");
		final TextField name = TextField.create().placeholder("Your name").id("name");
		final Button enter = Button.create("Enter", () -> motto.setText("Welcome, " + name.getText())).id("enter");
		final Button retreat = Button.create("Retreat").id("retreat");
		return Window.create("Castle Gate").size(480, 360).content(Column.of(
				Label.title("Castle Gate").id("banner"),
				motto,
				name,
				Row.of(enter, retreat).gap(8)
		).gap(12).padding(12));
	}
}
