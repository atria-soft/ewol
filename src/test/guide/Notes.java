package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Window;

public final class Notes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("0 characters").id("status");
		final TextArea notes = TextArea.create().id("notes")
				.placeholder("Write your notes: Enter breaks the line, Ctrl+Enter saves")
				.rows(6).maxLength(2000)
				.onChange(text -> status.setText(text.length() + " characters"))    // each edit of the user
				.onSubmit(text -> status.setText("Saved " + text.lines().count() + " lines")); // Ctrl+Enter
		final TextArea log = TextArea.create().id("log")
				.text("12:00 server started on port 8080 with the default configuration\n12:01 first client")
				.wrap(false)            // each line whole, scrolled sideways
				.readOnly(true)         // the cursor moves, the text is selected and copied, never changed
				.rows(3);
		final Button clear = Button.create("Clear", () -> {
			notes.setText("");          // a setter never emits: no onChange
			status.setText("0 characters");
		});
		return Window.create("Notes").size(520, 420).content(Column.of(
				notes.grow(),           // taller than its 6 rows when the window is
				log,
				Row.of(clear, status).gap(8)
		).gap(10).padding(12));
	}
}
