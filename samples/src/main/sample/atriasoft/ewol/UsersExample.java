package sample.atriasoft.ewol;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * The example "With the target API" of {@code doc/API_CONVENTIONS.md}, as it is written there: a form, a list that
 * grows, two buttons and a confirmation. Kept here so that it compiles with every change of ewol.
 */
public final class UsersExample {
	private UsersExample() {}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(Window.create("Users").size(800, 600).content(usersScreen())));
	}

	static Widget usersScreen() {
		final TextField name = TextField.create().placeholder("Name");
		final CheckBox admin = CheckBox.create("Administrator");
		final ListView<String> users = ListView.<String>create().grow();
		return Column.of(
				Form.create().row("Name", name).row(admin),
				users,
				Row.of(Spacer.flex(),
						Button.primary("Add", () -> users.add(name.getText() + (admin.isChecked() ? " (admin)" : ""))),
						Button.danger("Delete", () -> Dialog.confirm("Delete the user?", "This cannot be undone.")
								.confirmButton("Delete", ButtonVariant.DANGER)
								.onConfirm(() -> users.remove(users.getSelectedItem()))
								.show())).gap(8)
		).gap(8).padding(12);
	}
}
