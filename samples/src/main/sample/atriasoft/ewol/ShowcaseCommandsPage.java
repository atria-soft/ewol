package sample.atriasoft.ewol;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.console.Console;
import org.atriasoft.ewol.widget.console.ConsoleLevel;

/** Commands: the command palette of the Showcase (Ctrl+K on any page), then a console that drives the Showcase. */
final class ShowcaseCommandsPage extends ShowcasePage {
	private static final List<String> THEMES = List.of("light", "dark", "medieval");
	private static final ConsoleLevel[] LEVELS = { ConsoleLevel.DEBUG, ConsoleLevel.INFO, ConsoleLevel.INFO, ConsoleLevel.WARN,
			ConsoleLevel.ERROR };

	@Override
	void fill(final List<Widget> sections) {
		sections.add(paletteSection());
		sections.add(consoleSection());
	}

	private static Widget paletteSection() {
		final Button open = Button.create(tr("showcase.commands.open"), () -> {
			if (windows() instanceof Showcase showcase) {
				showcase.openCommands();
			}
		}).id("open-palette");
		return section(tr("showcase.commands.title"), Label.muted(tr("showcase.commands.about")), buttons(open));
	}

	private static Widget consoleSection() {
		final Console console = Console.create().id("console");
		console.command("echo", "showcase.commands.console.echo", call -> call.print(String.join(" ", call.args())));
		console.command("theme", "showcase.commands.console.theme", call -> {
			if (call.args().isEmpty() || !Showcase.switchTheme(call.arg(0))) {
				call.error(tr("showcase.commands.console.badtheme", String.join(", ", THEMES)));
			}
		}, words -> THEMES);
		console.command("page", "showcase.commands.console.page", call -> {
			final boolean done = !call.args().isEmpty() && windows() instanceof Showcase showcase && showcase.openPage(call.arg(0));
			if (!done) {
				call.error(tr("showcase.commands.console.badpage", String.join(", ", Showcase.pageNames())));
			}
		}, words -> Showcase.pageNames());
		console.info(tr("showcase.commands.console.hello"));
		console.stretch().minHeight(280);
		// the console holds its timer, like the chart of the charts page: it runs while the page is on screen and stops
		// with it (Console.log is thread safe: a worker thread may log the same way)
		final int[] count = { 0 };
		console.every(Duration.ofMillis(2500), () -> {
			final int number = count[0]++;
			final ConsoleLevel level = LEVELS[number % LEVELS.length];
			console.log(level, tr("showcase.commands.console.tick." + level.name().toLowerCase(Locale.ROOT), number));
		});
		return section(tr("showcase.commands.console.title"), Label.muted(tr("showcase.commands.console.about")), console);
	}
}
