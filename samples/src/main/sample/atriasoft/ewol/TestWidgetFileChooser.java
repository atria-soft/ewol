package sample.atriasoft.ewol;

import java.nio.file.Path;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The file chooser in its modes: open a file, open images with the preview, open several files,
 * choose a folder, save a file. The path chosen shows under the buttons.
 *
 * <p>The callbacks given to the fluent API ({@code onValidate}, {@code onClick}) are held by
 * the widget they are given to: a lambda is fine there.</p>
 */
public class TestWidgetFileChooser implements TestWidgetInterface {
	private static final Logger LOGGER = LoggerFactory.getLogger(TestWidgetFileChooser.class);

	private Label result;
	private LinearLayout root;

	private void show(final FileChooser chooser) {
		chooser.onValidateAll(this::chosen).onCancel(() -> this.result.setPropertyValue("Canceled"));
		chooser.show(this.root.getWindows());
	}

	private void chosen(final List<Path> paths) {
		LOGGER.info("Chosen: {}", paths);
		this.result.setPropertyValue(paths.size() == 1 ? paths.get(0).toString() : paths.size() + " files: " + paths);
	}

	@Override
	public Widget getWidget() {
		this.result = Label.muted("Nothing chosen yet");
		final Row buttons = Row.of(
				Button.create("Open a file", () -> show(FileChooser.open())),
				Button.create("Open an image", () -> show(FileChooser.open().title("Choose a Texture")
						.filter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif").showPreview(true))),
				Button.create("Open several files", () -> show(FileChooser.open().title("Open Files").multiSelect(true))),
				Button.create("Choose a folder", () -> show(FileChooser.openFolder())),
				Button.primary("Save as…", () -> show(FileChooser.save().title("Save the Map")
						.filter("Maps", "*.emap").file("untitled.emap")))).gap(8);
		buttons.expand(false, false).fill(false, false);
		this.root = Column.of(buttons, this.result).gap(12);
		this.root.expand(false, false).fill(false, false);
		return this.root;
	}

	@Override
	public String getTitle() {
		return "FileChooser";
	}

	@Override
	public String getDescription() {
		return "File open/save dialog";
	}

	@Override
	public String getCategory() {
		return "Dialog";
	}
}
