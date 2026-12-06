package guide;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class WindowSettings {
	public static void main(final String[] args) {
		// what the window manager sees, before run (the window does not exist yet): the class of the window, and its icon
		Ewol.setApplicationName("Report");
		Ewol.setIcon(Uri.valueOf("DATA:report-icon.svg"));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// the title of the window of the system, and its size in logical pixels (the platform's when there is none)
		final Window window = Window.create("Report").size(640, 400);
		final Label saved = Label.muted("Not saved");
		final Button save = Button.create("Save", () -> {
			saved.setText("Saved");
			window.title("Report (saved)");                           // the title changes at once
		});
		// the size of the system window, in pixels of the screen, at any time: the content follows (stretch, grow)
		final Button wider = Button.create("Wider", () -> Ewol.getContext().setSize(new Vector2f(900, 500)));
		return window.content(Column.of(
				TextField.create().placeholder("Notes").stretch(),     // as wide as the window, whatever its size
				Row.of(save, wider, saved).gap(8)
		).gap(8).padding(12));
	}
}
