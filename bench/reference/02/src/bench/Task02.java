package bench;

import java.util.List;

import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

/** Reference solution of task 02: a filtered list with a detail pane. */
public final class Task02 {
	record Contact(String name, String email, String city) {
	}

	private static final List<Contact> CONTACTS = List.of(
			new Contact("Alice Martin", "alice@example.com", "Paris"),
			new Contact("Bob Durand", "bob@example.com", "Lyon"),
			new Contact("Carla Rossi", "carla@example.com", "Rome"),
			new Contact("David Weber", "david@example.com", "Berlin"),
			new Contact("Emma Bernard", "emma@example.com", "Lyon"),
			new Contact("Franz Keller", "franz@example.com", "Hamburg"),
			new Contact("Alicia Keys", "alicia@example.com", "New York"),
			new Contact("Gina Lopez", "gina@example.com", "Madrid"));

	private Task02() {
	}

	public static Window window() {
		final Label name = Label.create("Select a contact").id("detail-name");
		final Label email = Label.create("").id("detail-email");
		final Label city = Label.create("").id("detail-city");
		final Runnable clear = () -> {
			name.setText("Select a contact");
			email.setText("");
			city.setText("");
		};
		final ListView<Contact> list = ListView.<Contact>create().items(CONTACTS).itemText(Contact::name)
				.placeholder("No contact matches").id("contacts")
				.onSelect(contact -> {
					name.setText(contact.name());
					email.setText(contact.email());
					city.setText(contact.city());
				});
		final TextField search = TextField.create().placeholder("Search").stretch().id("search")
				.onChange(text -> {
					list.setItems(CONTACTS.stream().filter(contact -> contact.name().toLowerCase().contains(text.toLowerCase())).toList());
					if (list.getSelectedItem() == null) {
						clear.run();
					}
				});
		return Window.create("Contacts").size(640, 420).content(Row.of(
				Column.of(search, list.grow()).gap(8).grow(),
				Column.of(name, email, city).gap(6).grow()
		).gap(12).padding(12));
	}
}
