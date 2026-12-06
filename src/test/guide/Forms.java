package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class Forms {
	enum Contact { EMAIL, PHONE }

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final TextField name = TextField.create().id("name");
		final TextField email = TextField.create().placeholder("name@example.com");
		final TextField password = TextField.create().password(true).revealable(true);   // dots, and an eye
		final Select<String> country = Select.create("France", "Germany", "Italy").value("France");
		final RadioGroup<Contact> contact = RadioGroup.<Contact>horizontal()
				.add(Contact.EMAIL, "E-mail").add(Contact.PHONE, "Phone").value(Contact.EMAIL);
		final CheckBox newsletter = CheckBox.create("Send me the newsletter");
		final Button save = Button.primary("Save");
		final Button cancel = Button.create("Cancel");
		final Label result = Label.muted("");
		final Form form = Form.create()
				.row("Name", name)
				.row("E-mail", email)
				.row("Password", password)
				.row("Country", country)
				.row("Contact by", contact)
				.row(newsletter)                               // a widget alone: in the column of the fields
				.required(name)                                // " *" after the label; "Required" when empty
				.validate(email, text -> text.contains("@") ? null : "An e-mail address has an @")
				.validate(password, text -> text.length() >= 8 ? null : "At least 8 characters")
				.submitButton(save)                            // enabled while modified; checks, then submits
				.resetButton(cancel);                          // enabled while modified; back to the start values
		form.onSubmit(values -> {                             // a valid form; saved after the listeners
			if (name.getText().equals("root")) {
				form.error(name, "This name is taken");         // the application's own check: stays modified
				return;
			}
			result.setText(values.get(name) + ", " + values.get(country) + ", by " + values.get(contact)
					+ (newsletter.isChecked() ? ", newsletter" : ""));
		});
		name.onSubmit(text -> form.submit());                 // Enter in the field submits too
		return Window.create("Form").size(520, 480).content(Column.of(
				form.summary(),                                // the errors; a click on one focuses its field
				form,
				Row.of(Spacer.flex(), cancel, save).gap(8),
				result
		).gap(12).padding(12));
	}
}
