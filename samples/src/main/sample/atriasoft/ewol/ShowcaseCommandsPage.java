package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;

/** Commands: the command palette of the Showcase (Ctrl+K on any page). The console section comes under it. */
final class ShowcaseCommandsPage extends ShowcasePage {
	@Override
	void fill(final List<Widget> sections) {
		sections.add(paletteSection());
	}

	private static Widget paletteSection() {
		final Button open = Button.create(tr("showcase.commands.open"), () -> {
			if (windows() instanceof Showcase showcase) {
				showcase.openCommands();
			}
		}).id("open-palette");
		return section(tr("showcase.commands.title"), Label.muted(tr("showcase.commands.about")), buttons(open));
	}
}
