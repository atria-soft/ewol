package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.notification.Toast;

public final class Dialogs {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label name = Label.create("valley");
		final Button rename = Button.create("Rename", () -> Dialog.prompt("Rename", "New name")
				.text(name.getText())
				.validator(text -> text.isBlank() ? "Give a name" : null)    // a message keeps it open
				.onConfirm(text -> name.setText(text))
				.show());
		final Button delete = Button.danger("Delete", () -> Dialog.confirm("Delete the map?", "This cannot be undone.")
				.confirmButton("Delete", ButtonVariant.DANGER)
				.onConfirm(() -> Toast.info("Deleted", name.getText() + " is deleted").show())
				.show());
		final Button about = Button.create("About", () -> Dialog.alert("About", "A guide example").show());
		final Button settings = Button.create("Settings", Dialogs::showSettings);
		final Button open = Button.create("Open", () -> FileChooser.open()
				.filter("Images", "*.png", "*.jpg")
				.folderTree(true)                                   // the folders in a tree at the left, read when expanded
				.onConfirm(path -> name.setText(path.getFileName().toString()))    // a java.nio.file.Path
				.show());
		return Window.create("Dialogs").size(640, 400).content(Column.of(
				name,
				Row.of(rename, delete, about, settings, open).gap(8)
		).gap(12).padding(12));
	}

	/** A dialog of its own: a title, a content, buttons; each button closes it after its action. */
	static void showSettings() {
		final TextField server = TextField.create().text("localhost").id("server");
		Dialog.create()
				.title("Settings")
				.content(Form.create().row("Server", server))
				.cancelButton()                                  // Escape does the same
				.primaryButton("Save", () -> Toast.info("Saved", server.getText()).show())   // Enter presses it
				.onClose(result -> System.out.println("closed: " + result))   // CONFIRMED or CANCELLED
				.show();
	}
}
