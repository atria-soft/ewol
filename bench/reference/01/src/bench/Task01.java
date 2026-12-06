package bench;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

/** Reference solution of task 01: a settings form with validation. */
public final class Task01 {
	private Task01() {
	}

	public static Window window() {
		final TextField username = TextField.create().placeholder("Username").id("username");
		final TextField email = TextField.create().placeholder("name@example.com").id("email");
		final Select<String> language = Select.create("English", "French", "German").value("English").id("language");
		final CheckBox notifications = CheckBox.create("Notifications");
		final Label status = Label.muted("").id("status");
		final Button save = Button.primary("Save", () -> status.setText("Saved: " + username.getText() + ", " + email.getText()
				+ ", " + language.getValue() + ", notifications " + (notifications.isChecked() ? "on" : "off")));
		save.setDisabled(true);
		final Form form = Form.create()
				.row("Username", username)
				.row("E-mail", email)
				.row("Language", language)
				.row(notifications);
		final Runnable validate = () -> {
			final String user = username.getText();
			final String mail = email.getText();
			final boolean userOk = user.length() >= 3;
			final boolean mailOk = mail.matches("[^@\\s]+@[^@\\s]+");
			form.error(username, !user.isEmpty() && !userOk ? "At least 3 characters" : null);
			form.error(email, !mail.isEmpty() && !mailOk ? "Enter a valid e-mail address" : null);
			save.setDisabled(!(userOk && mailOk));
		};
		username.onChange(text -> validate.run());
		email.onChange(text -> validate.run());
		return Window.create("Settings").size(520, 420).content(Column.of(
				form,
				Row.of(Spacer.flex(), save).gap(8),
				status
		).gap(12).padding(12));
	}
}
