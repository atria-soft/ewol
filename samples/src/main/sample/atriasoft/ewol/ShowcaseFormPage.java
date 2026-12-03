package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/** A form: entry, number inputs, select, check box, radio group, slider, and a Submit that shows the values. */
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
		return helpKeys("form", 7);
	}

	@Override
	void fill(final List<Widget> sections) {
		final TextField name = TextField.create().placeholder(tr("showcase.form.name.placeholder"));
		// 12.50, from -10.00 to 99.99, 0.25 per step: a number of two decimals is a long scaled by 100.
		final NumberField price = NumberField.create().mantis(2).range(-1000, 9999).value(1250).increment(25);
		final NumberField count = NumberField.create().range(0, 20).value(3);
		final Select city = Select.create(CITIES).placeholder(tr("showcase.form.city.placeholder"));
		final CheckBox news = CheckBox.create(tr("showcase.form.news"));
		final String[] sizes = { tr("showcase.form.size.small"), tr("showcase.form.size.medium"),
				tr("showcase.form.size.large") };
		final RadioGroup size = RadioGroup.horizontal().addRadio(sizes[0]).addRadio(sizes[1]).addRadio(sizes[2])
				.selectedIndex(1);
		size.gap(12).gravity(Gravity.LEFT);
		final Slider volume = Slider.create().range(0, 100).step(1.0f).value(40.0f);
		final Button submit = Button.primary(tr("showcase.form.submit"), () -> {
			final String cityText = city.getSelectedValue() == null ? "-" : city.getSelectedValue();
			info(tr("showcase.form.submitted"), tr("showcase.form.values", name.getPropertyValue(),
					NumberField.format(price.getPropertyValue(), 2), count.getPropertyValue(), cityText,
					news.isChecked() ? tr("showcase.form.yes") : tr("showcase.form.no"),
					size.getPropertySelectedIndex() < 0 ? "-" : sizes[size.getPropertySelectedIndex()],
					Math.round(volume.getPropertyValue())));
		});
		submit.expand(false, false).fill(false, false);
		sections.add(section(tr("showcase.form.section"),
				field(tr("showcase.form.name"), name),
				field(tr("showcase.form.price"), price),
				field(tr("showcase.form.count"), count),
				field(tr("showcase.form.city"), city),
				field(tr("showcase.form.news.label"), news),
				field(tr("showcase.form.size"), size),
				field(tr("showcase.form.volume"), volume),
				row(submit)));
	}
}
