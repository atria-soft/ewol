package bench;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

/** The sign-up screen of task 10 (given: the test is what you write). */
public final class Signup {
	private Signup() {
	}

	public static Window window() {
		final TextField username = TextField.create().placeholder("Username").id("username");
		final TextField password = TextField.create().password(true).placeholder("Password").id("password");
		final TextField confirm = TextField.create().password(true).placeholder("Repeat the password").id("confirm");
		final CheckBox terms = CheckBox.create("I accept the terms").id("terms");
		final Label status = Label.muted("").id("status");
		final Button create = Button.primary("Create account", () -> status.setText("Account created for " + username.getText()));
		create.setDisabled(true);
		final Form form = Form.create()
				.row("Username", username)
				.row("Password", password)
				.row("Confirm", confirm)
				.row(terms);
		final Runnable validate = () -> {
			final String pass = password.getText();
			final String again = confirm.getText();
			final boolean userOk = username.getText().length() >= 3;
			final boolean passOk = pass.length() >= 8;
			final boolean sameOk = pass.length() == again.length();
			form.error(password, !pass.isEmpty() && !passOk ? "At least 8 characters" : null);
			form.error(confirm, !again.isEmpty() && !sameOk ? "Passwords do not match" : null);
			create.setDisabled(!(userOk && passOk && sameOk && terms.isChecked()));
			status.setText("");
		};
		username.onChange(text -> validate.run());
		password.onChange(text -> validate.run());
		confirm.onChange(text -> validate.run());
		terms.onChange(checked -> validate.run());
		return Window.create("Sign up").size(520, 420).content(Column.of(
				form,
				Row.of(Spacer.flex(), create).gap(8),
				status
		).gap(12).padding(12));
	}
}
