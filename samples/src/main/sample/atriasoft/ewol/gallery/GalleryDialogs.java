package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.command.Command;
import org.atriasoft.ewol.widget.command.CommandPalette;
import org.atriasoft.ewol.widget.console.Console;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
import org.atriasoft.ewol.widget.notification.Toast;

/** The gallery entries that appear over the page: popups, dialogs, pickers, popovers, toasts. */
public final class GalleryDialogs {
	private GalleryDialogs() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.DIALOGS;
		final Class<?> source = GalleryDialogs.class;
		return List.of(
				new GalleryEntry("popup", family, source, GalleryDialogs::popup).scenario(GalleryDialogs::popupScenario),
				new GalleryEntry("dialog", family, source, GalleryDialogs::dialog).scenario(GalleryDialogs::dialogScenario),
				new GalleryEntry("promptdialog", family, source, GalleryDialogs::promptDialog),
				new GalleryEntry("colorpickerdialog", family, source, GalleryDialogs::colorPickerDialog),
				new GalleryEntry("filechooser", family, source, GalleryDialogs::fileChooser),
				new GalleryEntry("commandpalette", family, source, GalleryDialogs::commandPalette)
						.scenario(GalleryDialogs::commandPaletteScenario),
				new GalleryEntry("console", family, source, GalleryDialogs::console)
						.scenario(GalleryDialogs::consoleScenario),
				new GalleryEntry("consoledropdown", family, source, GalleryDialogs::consoleDropDown)
						.scenario(GalleryDialogs::consoleDropDownScenario),
				new GalleryEntry("popover", family, source, GalleryDialogs::popover),
				new GalleryEntry("popovertrigger", family, source, GalleryDialogs::popoverTrigger)
						.scenario(GalleryDialogs::popoverTriggerScenario),
				new GalleryEntry("toast", family, source, GalleryDialogs::toast).scenario(GalleryDialogs::toastScenario));
	}

	static Widget popup() {
		// gallery:begin popup
		final Popup popup = Popup.create();
		popup.size(300, 150);
		popup.content(Column.of(
				Label.heading("A popup"),
				Label.create("Click outside or press Escape to close it."),
				Button.primary("Close", popup::close)).gap(8).padding(12));
		return Button.create("Open the popup", popup::show);
		// gallery:end
	}

	static Widget commandPalette() {
		// gallery:begin commandpalette
		final Label status = Label.muted("Nothing run yet");
		final CommandPalette palette = CommandPalette.create().commands(
				Command.of("file.open", "Open").category("File").shortcut("ctrl+o"),
				Command.of("file.save", "Save").category("File").shortcut("ctrl+s"),
				Command.of("edit.format", "Reformat").category("Edit").keywords("indent", "pretty"),
				Command.of("view.theme", "Change theme").keywords("dark", "light"),
				Command.of("view.zoom", "Zoom in").category("View").shortcut("ctrl+plus"))
				.onRun(command -> status.setText("Ran " + command.getLabel()));
		// Ctrl+K opens it on a window: palette.install(window)
		return Column.of(Button.create("Open the palette", palette::open), status).gap(8);
		// gallery:end
	}

	private static void commandPaletteScenario(final GalleryDriver user) {
		user.click(user.button("Open the palette")).pause(Duration.ofMillis(700));
		user.type("fo").pause(Duration.ofMillis(700));
		user.press("down").pause(Duration.ofMillis(500));
		user.press("enter").pause(Duration.ofMillis(700));
	}

	static Widget console() {
		// gallery:begin console
		final Console console = Console.create()
				.command("echo", "Print the words", call -> call.print(String.join(" ", call.args())))
				.command("color", "Pick a color", call -> call.print("Color " + call.arg(0)),
						words -> List.of("red", "green", "blue"));
		console.debug("Console ready");
		console.info("Type help, or col + Tab");
		console.warn("The queue is slow");
		console.error("A job failed");
		// a long line wraps on the width, its continuation rows indented (console.wrap(false) clips it)
		console.warn("The nightly import of the whole catalogue ran for much longer than planned and was stopped before the end");
		console.stretch().minHeight(220);
		return console;
		// gallery:end
	}

	private static void consoleScenario(final GalleryDriver user) {
		final Console console = user.find(Console.class);
		// the lines are selected by a drag over the rows
		user.drag(console, 0.0f, 60.0f).pause(Duration.ofMillis(800));
		user.click(user.find(TextField.class)).pause(Duration.ofMillis(500));
		user.type("col").pause(Duration.ofMillis(500));
		user.press("tab").pause(Duration.ofMillis(500));
		user.type("gr").press("tab").pause(Duration.ofMillis(500));
		user.press("enter").pause(Duration.ofMillis(800));
	}

	private static void consoleDropDownScenario(final GalleryDriver user) {
		user.click(user.button("Toggle the console")).pause(Duration.ofMillis(120));
		user.pause(Duration.ofMillis(1200));
		user.type("echo hello").press("enter").pause(Duration.ofMillis(700));
		user.press("escape").pause(Duration.ofMillis(120));
		user.pause(Duration.ofMillis(900));
	}

	static Widget consoleDropDown() {
		// gallery:begin consoledropdown
		final Console console = Console.create()
				.command("echo", "Print the words", call -> call.print(String.join(" ", call.args())));
		console.info("A drop-down console: the key under Escape, or the button");
		final Button toggle = Button.create("Toggle the console");
		final boolean[] bound = { false };
		toggle.onClick(() -> {
			final Window window = toggle.getWindow();
			if (!bound[0]) {
				// bound once to the window: the key under Escape then toggles it too, Escape closes it
				console.dropDown(window);
				bound[0] = true;
			}
			console.toggleDropDown(window);
		});
		return toggle;
		// gallery:end
	}

	static Widget dialog() {
		// gallery:begin dialog
		final Label status = Label.muted("Open a dialog");
		final Button about = Button.create("Alert", () -> Dialog.alert("About", "A dialog with one button.").show());
		final Button delete = Button.danger("Confirm", () -> Dialog.confirm("Delete the map?", "This cannot be undone.")
				.confirmButton("Delete", ButtonVariant.DANGER)
				.onConfirm(() -> status.setText("Deleted"))
				.onCancel(() -> status.setText("Kept"))
				.show());
		final Button settings = Button.create("Custom", () -> {
			final TextField server = TextField.create().text("localhost");
			Dialog.create()
					.title("Settings")
					.content(Form.create().row("Server", server))
					.cancelButton()
					.primaryButton("Save", () -> status.setText("Saved " + server.getText()))
					.show();
		});
		return Column.of(Row.of(about, delete, settings).gap(8), status).gap(8);
		// gallery:end
	}

	static Widget promptDialog() {
		// gallery:begin promptdialog
		final Label name = Label.create("valley");
		final Button rename = Button.create("Rename", () -> Dialog.prompt("Rename", "New name")
				.text(name.getText())
				.validator(text -> text.isBlank() ? "Give a name" : null)
				.onConfirm(text -> name.setText(text))
				.show());
		return Row.of(name, rename).gap(12);
		// gallery:end
	}

	static Widget colorPickerDialog() {
		// gallery:begin colorpickerdialog
		final Label status = Label.muted("No color chosen");
		final Button choose = Button.create("Choose a color", () -> ColorPickerDialog.create(Color.CORAL)
				.onConfirm(color -> status.setText("Chosen " + color))
				.show());
		return Row.of(choose, status).gap(12);
		// gallery:end
	}

	static Widget fileChooser() {
		// gallery:begin filechooser
		final Label status = Label.muted("No file chosen");
		final Button open = Button.create("Open a picture", () -> FileChooser.open()
				.filter("Images", "*.png", "*.jpg")
				.folderTree(true)
				.onConfirm(path -> status.setText(path.getFileName().toString()))
				.show());
		return Row.of(open, status).gap(12);
		// gallery:end
	}

	static Widget popover() {
		// gallery:begin popover
		final Button more = Button.create("Details");
		more.onClick(() -> Popover.create()
				.content(Column.of(Label.heading("Details"), Label.create("Any widget fits in a popover.")).gap(4).padding(8))
				.position(PopoverPosition.BOTTOM)
				.anchor(more.getOrigin(), more.getSize())
				.closeOnOutsideClick(true)
				.show());
		return more;
		// gallery:end
	}

	static Widget popoverTrigger() {
		// gallery:begin popovertrigger
		final Label saved = Label.muted("Not saved");
		final Button save = Button.icon("save", () -> saved.setText("Saved"))
				.tooltip("Save the map (Ctrl+S)");
		final PopoverTrigger help = PopoverTrigger.create(Label.create("What is a seed?"))
				.position(PopoverPosition.RIGHT)
				.popoverContent(() -> Column.of(
						Label.heading("Seed"),
						Label.create("The number the map is generated from.")).gap(4).padding(8));
		return Row.of(save, saved, help).gap(16);
		// gallery:end
	}

	static Widget toast() {
		// gallery:begin toast
		return Row.of(
				Button.create("Info", () -> Toast.info("Saved", "The map is saved.").show()),
				Button.create("Warning", () -> Toast.warning("Careful", "The disk is almost full.").show()),
				Button.danger("Error", () -> Toast.error("Failed", "The map could not be saved.").show())).gap(8);
		// gallery:end
	}

	private static void popupScenario(final GalleryDriver user) {
		user.click(user.button("Open the popup")).pause(Duration.ofMillis(800));
		user.click(user.button("Close")).pause(Duration.ofMillis(600));
	}

	private static void dialogScenario(final GalleryDriver user) {
		user.click(user.button("Confirm")).pause(Duration.ofMillis(900));
		user.click(user.button("Delete")).pause(Duration.ofMillis(500));
	}

	private static void popoverTriggerScenario(final GalleryDriver user) {
		user.hover(user.find(Button.class)).pause(Duration.ofMillis(1400));
		user.hover(user.find(PopoverTrigger.class)).pause(Duration.ofMillis(1400));
	}

	private static void toastScenario(final GalleryDriver user) {
		user.click(user.button("Info")).pause(Duration.ofMillis(700));
		user.click(user.button("Warning")).pause(Duration.ofMillis(1000));
	}
}
