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
		final TextField name = TextField.create().placeholder("Required").id("name");
		final TextField email = TextField.create().placeholder("name@example.com");
		final Select<String> country = Select.create("France", "Germany", "Italy").value("France");
		final RadioGroup<Contact> contact = RadioGroup.<Contact>horizontal()
				.add(Contact.EMAIL, "E-mail").add(Contact.PHONE, "Phone").value(Contact.EMAIL);
		final CheckBox newsletter = CheckBox.create("Send me the newsletter");
		final Label result = Label.muted("");
		final Form form = Form.create()
				.row("Name", name)
				.row("E-mail", email)
				.row("Country", country)
				.row("Contact by", contact)
				.row(newsletter);                              // a widget alone: in the column of the fields
		final Runnable save = () -> {
			final boolean missing = name.getText().isBlank();
			// the field turns red and the message shows under it; null clears both and the room of the message
			form.error(name, missing ? "The name is required" : null);
			if (!missing) {
				result.setText(name.getText() + ", " + country.getValue() + ", by " + contact.getValue()
						+ (newsletter.isChecked() ? ", newsletter" : ""));
			}
		};
		name.onSubmit(text -> save.run());                    // Enter in the field saves too
		return Window.create("Form").size(480, 360).content(Column.of(
				form,
				Row.of(Spacer.flex(), Button.primary("Save", save)).gap(8),
				result
		).gap(12).padding(12));
	}
}
