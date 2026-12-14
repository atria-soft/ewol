package guide;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.console.Console;

public final class Consoles {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Press the key under Escape");
		final Console console = Console.create()
				.command("echo", "Print the words", call -> call.print(String.join(" ", call.args())))
				.command("color", "Change the color of the label", call -> status.setText("Color " + call.arg(0)),
						words -> List.of("red", "green", "blue"))     // Tab completes the words after the name
				.onInput(line -> status.setText("Last line: " + line))   // observes every line; an unknown command still prints an error
				.fallback(call -> call.error("No such thing: " + call.name()));   // or takes the lines that are no command
		console.info("Type help");                      // log, debug, info, warn, error: from any thread
		final Window window = Window.create("Console").size(640, 360)
				.content(Column.of(status).padding(12));
		console.dropDown(window);                        // slides from the top on ` or ²; dropDown(window, "f1") for another key
		return window;
	}
}
