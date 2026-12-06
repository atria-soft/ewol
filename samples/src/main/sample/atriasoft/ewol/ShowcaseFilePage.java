package sample.atriasoft.ewol;

import java.nio.file.Path;
import java.util.List;

import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.FileChooser;

/** The file chooser: open (filters, several files), open a folder, save (with "Replace?"). */
final class ShowcaseFilePage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.files";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("files", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Label result = Label.muted(tr("showcase.files.nothing"));
		final Button open = Button.create(tr("showcase.files.open"), () -> show(result, FileChooser.open()
				.title(tr("showcase.files.open.title"))
				.filter(tr("showcase.files.filter.text"), "*.txt", "*.md")
				.filter(tr("showcase.files.filter.images"), "*.png", "*.jpg", "*.jpeg", "*.gif")
				.multiSelect(true).showPreview(true)));
		final Button folder = Button.create(tr("showcase.files.folder"), () -> show(result, FileChooser.openFolder()));
		final Button save = Button.primary(tr("showcase.files.save"), () -> show(result, FileChooser.save()
				.title(tr("showcase.files.save.title"))
				.filter(tr("showcase.files.filter.text"), "*.txt", "*.md")
				.file("notes.txt")));
		final Button tree = Button.create(tr("showcase.files.tree"), () -> show(result, FileChooser.open()
				.title(tr("showcase.files.open.title"))
				.folderTree(true)));
		sections.add(section(tr("showcase.files.section"), buttons(open, folder, save, tree),
				new Label(tr("showcase.files.result")), result));
	}

	/** Shows the chooser, in the folder given to the Showcase (else the home), and writes what is chosen. */
	private static void show(final Label result, final FileChooser chooser) {
		final String start = Showcase.startDir();
		if (start != null) {
			chooser.path(start);
		}
		chooser.onConfirmAll(paths -> result.setMarkup(describe(paths)))
				.onCancel(() -> result.setText(tr("showcase.files.canceled")));
		chooser.show(windows());
	}

	private static String describe(final List<Path> paths) {
		final StringBuilder text = new StringBuilder();
		for (final Path path : paths) {
			if (text.length() > 0) {
				text.append("<br/>");
			}
			text.append(TextBase.escapeMarkup(path.toString()));
		}
		return text.toString();
	}
}
