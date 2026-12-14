package guide;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.command.Command;
import org.atriasoft.ewol.widget.command.CommandPalette;

public final class CommandPalettes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Press Ctrl+K");
		final CommandPalette palette = CommandPalette.create()
				.commands(
						Command.of("file.open", "Open").category("File").shortcut("ctrl+o")
								.action(() -> status.setText("Open")),
						Command.of("file.save", "Save").category("File").shortcut("ctrl+s")
								.action(() -> status.setText("Saved")),
						Command.of("theme", "Change theme").keywords("dark", "light")
								.choices(() -> List.of(
										Command.of("theme.light", "Light").action(() -> status.setText("Light")),
										Command.of("theme.dark", "Dark").action(() -> status.setText("Dark")))))
				.onRun(command -> status.setText("Ran " + command.getId()));    // after the palette closed and the command ran
		final Window window = Window.create("Command palette").size(480, 320)
				.content(Column.of(status).padding(12));
		palette.install(window);                    // Ctrl+K on the window; install(window, "ctrl+shift+p") for other keys
		palette.bindShortcuts(window);              // the shortcuts shown in the list work with the palette closed too
		return window;
	}
}
