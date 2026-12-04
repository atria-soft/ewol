package sample.atriasoft.ewol;

import java.util.List;
import java.util.Locale;

import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/**
 * A form: entry, number inputs, select, check box, radio group, slider, and a Submit that shows the values; then a
 * Form with a Select and a RadioGroup of enums.
 */
final class ShowcaseFormPage extends ShowcasePage {
	/** 30 items: the list scrolls, and the letters typed jump to a name. */
	static final String[] CITIES = { "Amsterdam", "Athens", "Barcelona", "Berlin", "Bern", "Brussels", "Bucharest",
			"Budapest", "Copenhagen", "Dublin", "Helsinki", "Istanbul", "Kyiv", "Lisbon", "Ljubljana", "London",
			"Madrid", "Milan", "Oslo", "Paris", "Prague", "Reykjavik", "Riga", "Rome", "Sofia", "Stockholm",
			"Tallinn", "Vienna", "Warsaw", "Zagreb" };

	@Override
	String titleKey() {
		return "showcase.page.form";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("form", 8);
	}

	@Override
	void fill(final List<Widget> sections) {
		final TextField name = TextField.create().placeholder(tr("showcase.form.name.placeholder"));
		// 12.50, from -10.00 to 99.99, 0.25 per step.
		final NumberField price = NumberField.create().decimals(2).range(-10.0, 99.99).value(12.5).increment(0.25);
		final NumberField count = NumberField.create().range(0, 20).value(3);
		final Select<String> city = Select.create(CITIES).placeholder(tr("showcase.form.city.placeholder"));
		final CheckBox news = CheckBox.create(tr("showcase.form.news"));
		final String[] sizes = { tr("showcase.form.size.small"), tr("showcase.form.size.medium"),
				tr("showcase.form.size.large") };
		final RadioGroup<String> size = RadioGroup.<String>horizontal().add(sizes[0]).add(sizes[1]).add(sizes[2])
				.selectedIndex(1);
		size.gap(12).align(Alignment.LEFT);
		final Slider volume = Slider.create().range(0, 100).step(1.0f).value(40.0f);
		final Button submit = Button.primary(tr("showcase.form.submit"), () -> {
			final String cityText = city.getValue() == null ? "-" : city.getValue();
			info(tr("showcase.form.submitted"), tr("showcase.form.values", name.getText(),
					NumberField.format(Math.round(price.getValue() * 100), 2), Math.round(count.getValue()), cityText,
					news.isChecked() ? tr("showcase.form.yes") : tr("showcase.form.no"),
					size.getSelectedIndex() < 0 ? "-" : sizes[size.getSelectedIndex()],
					Math.round(volume.getValue())));
		});
		sections.add(section(tr("showcase.form.section"),
				field(tr("showcase.form.name"), name),
				field(tr("showcase.form.price"), price),
				field(tr("showcase.form.count"), count),
				field(tr("showcase.form.city"), city),
				field(tr("showcase.form.news.label"), news),
				field(tr("showcase.form.size"), size),
				field(tr("showcase.form.volume"), volume),
				row(submit)));

		// The same kind of form with Form: the labels make a column, the fields fill the other; a Select and a
		// RadioGroup of enums (their value is the constant, their text a translation).
		final TextField login = TextField.create().placeholder(tr("showcase.form2.login.placeholder"));
		final Select<Quality> quality = Select.create(Quality.values())
				.itemText(item -> tr("showcase.form2.quality." + item.key())).value(Quality.MEDIUM);
		final RadioGroup<Role> role = RadioGroup.<Role>horizontal().add(Role.VIEWER, tr("showcase.form2.role.viewer"))
				.add(Role.EDITOR, tr("showcase.form2.role.editor")).add(Role.ADMIN, tr("showcase.form2.role.admin"))
				.value(Role.EDITOR);
		role.gap(12);
		final CheckBox active = CheckBox.create(tr("showcase.form2.active")).checked(true);
		final Button save = Button.primary(tr("showcase.form2.save"),
				() -> info(tr("showcase.form.submitted"), tr("showcase.form2.values", login.getText(),
						quality.getValue(), role.getValue(), active.isChecked() ? tr("showcase.form.yes")
								: tr("showcase.form.no"))));
		final Form form = Form.create().row(tr("showcase.form2.login"), login).row(tr("showcase.form2.quality"), quality)
				.row(tr("showcase.form2.role"), role).row(active).row(save);
		form.maxWidth(560);
		sections.add(section(tr("showcase.form2.section"), form));
	}

	/** The quality of a Select of enum constants. */
	private enum Quality {
		LOW, MEDIUM, HIGH;

		String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** The role of a RadioGroup of enum constants. */
	private enum Role {
		VIEWER, EDITOR, ADMIN
	}
}
