package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.property.Property;
import org.atriasoft.ewol.widget.property.PropertyGrid;

/** The gallery entries that take something from the user: fields, choices, sliders. */
public final class GalleryInputs {
	private GalleryInputs() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.INPUTS;
		final Class<?> source = GalleryInputs.class;
		return List.of(
				new GalleryEntry("textfield", family, source, GalleryInputs::textField)
						.scenario(GalleryInputs::textFieldScenario),
				new GalleryEntry("textarea", family, source, GalleryInputs::textArea),
				new GalleryEntry("numberfield", family, source, GalleryInputs::numberField),
				new GalleryEntry("pininput", family, source, GalleryInputs::pinInput),
				new GalleryEntry("keyfield", family, source, GalleryInputs::keyField),
				new GalleryEntry("inputgroup", family, source, GalleryInputs::inputGroup),
				new GalleryEntry("slider", family, source, GalleryInputs::slider).scenario(GalleryInputs::sliderScenario),
				new GalleryEntry("angleslider", family, source, GalleryInputs::angleSlider),
				new GalleryEntry("rating", family, source, GalleryInputs::rating),
				new GalleryEntry("checkbox", family, source, GalleryInputs::checkBox),
				new GalleryEntry("switch", family, source, GalleryInputs::switchWidget),
				new GalleryEntry("radiobutton", family, source, GalleryInputs::radioButton),
				new GalleryEntry("radiogroup", family, source, GalleryInputs::radioGroup),
				new GalleryEntry("select", family, source, GalleryInputs::select).scenario(GalleryInputs::selectScenario),
				new GalleryEntry("multiselect", family, source, GalleryInputs::multiSelect),
				new GalleryEntry("tagsinput", family, source, GalleryInputs::tagsInput)
						.scenario(GalleryInputs::tagsInputScenario),
				new GalleryEntry("colorpicker", family, source, GalleryInputs::colorPicker),
				new GalleryEntry("fileupload", family, source, GalleryInputs::fileUpload),
				new GalleryEntry("form", family, source, GalleryInputs::form),
				new GalleryEntry("propertygrid", family, source, GalleryInputs::propertyGrid).scenario(GalleryInputs::propertyGridScenario));
	}

	static Widget textField() {
		// gallery:begin textfield
		final Label status = Label.muted("Type, then press Enter");
		final TextField name = TextField.create().placeholder("Your name").minWidth(220)
				.onChange(text -> status.setText("Typing: " + text))
				.onSubmit(text -> status.setText("Hello " + text));
		final TextField password = TextField.create().placeholder("Password").password(true).revealable(true);
		return Column.of(name, password, status).gap(8);
		// gallery:end
	}

	static Widget textArea() {
		// gallery:begin textarea
		final Label status = Label.muted("0 characters");
		final TextArea notes = TextArea.create().placeholder("Write your notes")
				.rows(4).maxLength(500).minWidth(320)
				.onChange(text -> status.setText(text.length() + " characters"));
		return Column.of(notes, status).gap(8);
		// gallery:end
	}

	static Widget numberField() {
		// gallery:begin numberfield
		final Label status = Label.muted("Age 30");
		final NumberField age = NumberField.create().range(0, 130).value(30)
				.onChange(value -> status.setText("Age " + value.intValue()));
		return Row.of(age, status).gap(12);
		// gallery:end
	}

	static Widget pinInput() {
		// gallery:begin pininput
		final Label status = Label.muted("Type 4 digits");
		final PinInput code = PinInput.create(4)
				.onComplete(value -> status.setText("Code " + value));
		return Column.of(code, status).gap(8);
		// gallery:end
	}

	static Widget keyField() {
		// gallery:begin keyfield
		final Label status = Label.muted("Click the field, then press a key");
		final KeyField jump = KeyField.create().value("ctrl+j").clearable(true)
				.onChange(chord -> status.setText("Chord " + chord));
		return Column.of(jump, status).gap(8);
		// gallery:end
	}

	static Widget inputGroup() {
		// gallery:begin inputgroup
		final InputGroup url = InputGroup.of(TextField.create().placeholder("example")).prefix("https://").suffix(".org");
		final InputGroup mass = InputGroup.of(NumberField.create().value(70)).suffix("kg");
		return Column.of(url, mass).gap(8);
		// gallery:end
	}

	static Widget slider() {
		// gallery:begin slider
		final Label status = Label.muted("Volume 50");
		final Slider volume = Slider.create().range(0, 100).value(50).step(5).minWidth(220)
				.onChange(value -> status.setText("Volume " + value.intValue()));
		return Column.of(volume, status).gap(8);
		// gallery:end
	}

	static Widget angleSlider() {
		// gallery:begin angleslider
		final Label heading = Label.muted("Heading 0");
		final AngleSlider dial = AngleSlider.create().step(15)
				.onChange(angle -> heading.setText("Heading " + Math.round(angle)));
		return Row.of(dial, heading).gap(12);
		// gallery:end
	}

	static Widget rating() {
		// gallery:begin rating
		final Label score = Label.muted("Score: 3");
		final Rating stars = Rating.create().max(5).half(true).clearable(true).value(3)
				.onChange(value -> score.setText("Score: " + value));
		return Row.of(stars, score).gap(12);
		// gallery:end
	}

	static Widget checkBox() {
		// gallery:begin checkbox
		final Label status = Label.muted("Unsubscribed");
		final CheckBox newsletter = CheckBox.create("Send me the newsletter")
				.onChange(checked -> status.setText(checked ? "Subscribed" : "Unsubscribed"));
		return Column.of(newsletter, status).gap(8);
		// gallery:end
	}

	static Widget switchWidget() {
		// gallery:begin switch
		final Label status = Label.muted("Notifications are off");
		final Switch notifications = Switch.create("Notifications")
				.onChange(on -> status.setText(on ? "Notifications are on" : "Notifications are off"));
		return Column.of(notifications, status).gap(8);
		// gallery:end
	}

	static Widget radioButton() {
		// gallery:begin radiobutton
		final RadioButton light = RadioButton.create("Light").checked(true);
		final RadioButton dark = RadioButton.create("Dark");
		return Row.of(light, dark).gap(12);
		// gallery:end
	}

	static Widget radioGroup() {
		// gallery:begin radiogroup
		enum Contact {
			EMAIL, PHONE, POST
		}
		final Label status = Label.muted("Contact by EMAIL");
		final RadioGroup<Contact> contact = RadioGroup.<Contact>horizontal()
				.add(Contact.EMAIL, "E-mail").add(Contact.PHONE, "Phone").add(Contact.POST, "Post")
				.value(Contact.EMAIL)
				.onChange(value -> status.setText("Contact by " + value));
		return Column.of(contact, status).gap(8);
		// gallery:end
	}

	static Widget select() {
		// gallery:begin select
		final Label status = Label.muted("Italy");
		final Select<String> country = Select.create("France", "Germany", "Italy").value("Italy")
				.onChange((index, text) -> status.setText(text));
		return Row.of(country, status).gap(12);
		// gallery:end
	}

	static Widget multiSelect() {
		// gallery:begin multiselect
		final Label status = Label.muted("Nothing chosen");
		final MultiSelect<String> skills = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("java", "Java").group("Languages"))
				.option(MultiSelect.Option.of("rust", "Rust").group("Languages"))
				.option(MultiSelect.Option.of("sql", "SQL").group("Data"))
				.placeholder("Pick up to two skills").maxChosen(2).minWidth(260)
				.onChange(chosen -> status.setText(chosen.isEmpty() ? "Nothing chosen" : String.join(", ", chosen)));
		return Column.of(skills, status).gap(8);
		// gallery:end
	}

	static Widget tagsInput() {
		// gallery:begin tagsinput
		final Label status = Label.muted(labelsStatus(List.of("java")));
		final TagsInput labels = TagsInput.create()
				.suggestions(List.of("java", "jvm", "javascript", "kotlin", "rust"))
				.maxTags(5).placeholder("Add a label").minWidth(300)
				.onChange(tags -> status.setText(labelsStatus(tags)))
				.onRefuse(refusal -> status.setText(refusal.message()));
		labels.setTags(List.of("java"));
		return Column.of(labels, status).gap(8);
		// gallery:end
	}

	private static String labelsStatus(final List<String> tags) {
		return tags.size() + " label(s): " + String.join(", ", tags);
	}

	static Widget colorPicker() {
		// gallery:begin colorpicker
		final Label status = Label.muted("Pick a color");
		final ColorPicker color = ColorPicker.create(Color.CORAL)
				.onChange(picked -> status.setText("Color " + picked));
		return Column.of(color, status).gap(8);
		// gallery:end
	}

	static Widget fileUpload() {
		// gallery:begin fileupload
		final Label status = Label.muted("Drop images or PDF files here");
		final FileUpload upload = FileUpload.create().accept("image/*", ".pdf").maxFiles(3)
				.onFilesAdded(files -> status.setText(files.size() + " file(s) added"))
				.onRejected(refused -> status.setText(refused.size() + " file(s) refused"));
		return Column.of(upload, status).gap(8);
		// gallery:end
	}

	static Widget form() {
		// gallery:begin form
		final Label result = Label.muted("");
		final TextField name = TextField.create();
		final TextField email = TextField.create().placeholder("name@example.com");
		final Form form = Form.create()
				.row("Name", name)
				.row("E-mail", email)
				.required(name)
				.validate(email, text -> text.contains("@") ? null : "An e-mail address has an @")
				.submitButton(Button.primary("Save"));
		form.onSubmit(values -> result.setText("Saved " + values.get(name)));
		return Column.of(form.summary(), form, result).gap(8);
		// gallery:end
	}

	static Widget propertyGrid() {
		// gallery:begin propertygrid
		final double[] intensity = { 0.8 };
		final boolean[] enabled = { true };
		final String[] name = { "Torch" };
		final Vector3f[] position = { new Vector3f(1.5f, 2.0f, -0.5f) };
		final Label status = Label.muted("Edit a value: the setter runs at once");
		final PropertyGrid grid = PropertyGrid.create().searchable(true)
				.add(Property.text("Name", () -> name[0], value -> name[0] = value))
				.section("Light",
						Property.bool("Enabled", () -> enabled[0], value -> enabled[0] = value),
						Property.vector3("Position", () -> position[0], value -> position[0] = value),
						Property.slider("Intensity", () -> intensity[0], value -> intensity[0] = value)
								.range(0, 2).step(0.05).decimals(2).defaultValue(0.8))
				.section("Shadows", Property.info("Cost", () -> enabled[0] ? "One more depth pass" : "None"))
				.onChange(change -> status.setText(change.property().name() + ": " + change.oldValue() + " > " + change.newValue()));
		grid.minSize(420, 260);
		return Column.of(grid, status).gap(8);
		// gallery:end
	}

	private static void propertyGridScenario(final GalleryDriver user) {
		user.click(user.find(TextField.class)).pause(Duration.ofMillis(300));
		user.type("int").pause(Duration.ofMillis(900));          // the search keeps the rows that match
		user.press("ctrl+a").press("backspace").pause(Duration.ofMillis(600));
		user.drag(user.find(Slider.class), 60, 0).pause(Duration.ofMillis(700));
		user.click(user.find(Widget.class, widget -> "PropertySectionHeader".equals(widget.getClass().getSimpleName())))
				.pause(Duration.ofMillis(900));                   // the section folds
	}

	private static void textFieldScenario(final GalleryDriver user) {
		user.click(user.find(TextField.class)).pause(Duration.ofMillis(300));
		user.type("Ada").pause(Duration.ofMillis(300));
		user.press("enter").pause(Duration.ofMillis(800));
	}

	private static void sliderScenario(final GalleryDriver user) {
		user.drag(user.find(Slider.class), 70, 0).pause(Duration.ofMillis(400));
		user.drag(user.find(Slider.class), -120, 0).pause(Duration.ofMillis(700));
	}

	private static void tagsInputScenario(final GalleryDriver user) {
		user.click(user.find(TagsInput.class)).pause(Duration.ofMillis(400));
		user.type("rust").pause(Duration.ofMillis(500));
		user.type(",").pause(Duration.ofMillis(600));
		user.type("Java").pause(Duration.ofMillis(400));
		user.press("escape").pause(Duration.ofMillis(300));
		user.press("enter").pause(Duration.ofMillis(900));
		user.press("escape").pause(Duration.ofMillis(300));
		user.press("backspace").pause(Duration.ofMillis(800));
	}

	private static void selectScenario(final GalleryDriver user) {
		user.click(user.find(Select.class)).pause(Duration.ofMillis(600));
		user.press("up").pause(Duration.ofMillis(400));
		user.press("enter").pause(Duration.ofMillis(800));
	}
}
