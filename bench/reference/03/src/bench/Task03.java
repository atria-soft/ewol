package bench;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.notification.Toast;

/** Reference solution of task 03: confirm before deleting, a prompt for a name, a toast after the action. */
public final class Task03 {
	private Task03() {
	}

	public static Window window() {
		final Label item = Label.create("valley").id("item");
		final Button rename = Button.create("Rename");
		final Button delete = Button.create("Delete").variant(ButtonVariant.DANGER);
		rename.onClick(() -> {
			final String old = item.getText();
			Dialog.prompt("Rename", "New name")
					.text(old)
					.validator(text -> text.isBlank() ? "Give a name" : null)
					.onConfirm(text -> {
						item.setText(text);
						Toast.info("Renamed", old + " is now " + text).show();
					})
					.show();
		});
		delete.onClick(() -> {
			final String old = item.getText();
			Dialog.confirm("Delete " + old + "?", "This cannot be undone.")
					.confirmButton("Delete", ButtonVariant.DANGER)
					.onConfirm(() -> {
						item.setText("(deleted)");
						rename.setDisabled(true);
						delete.setDisabled(true);
						Toast.info("Deleted", old + " is deleted").show();
					})
					.show();
		});
		return Window.create("Library").size(420, 200).content(Column.of(item, Row.of(rename, delete).gap(8)).gap(12).padding(12));
	}
}
