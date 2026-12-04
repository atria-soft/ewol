package t;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/** Every rewrite of the tool on Select, RadioGroup and EwolContext, with the sites it leaves to the hand. */
public class Screens {
	private final Select quality = Select.create();
	private final RadioGroup mode = RadioGroup.vertical();
	private org.atriasoft.ewol.widget.Select full = null;
	private final List<Select> all = new ArrayList<>();
	private final Consumer<String> setter = this.quality::setSelectedValue;

	public Select build() {
		final Select select = new Select();
		select.addItem("Low");
		select.item("High").selectedValue("High");
		select.removeItem(0);
		select.clearItems();
		final String value = select.getSelectedValue();
		select.setSelectedValue(value);
		final List<String> items = select.getItems();
		final Select named = Select.create("a", "b");
		final Select chained = Select.create().item("x").item("y");
		this.all.add(named);
		this.all.add(chained);
		this.full = select;
		return items.isEmpty() ? select : this.full;
	}

	public RadioButton radios(final Widget content) {
		this.mode.addRadio("Fast");
		this.mode.addRadio(new RadioButton("Slow"));
		this.mode.addRadioWidget(content);
		final RadioGroup row = RadioGroup.horizontal().addRadio("A").addRadio("B");
		if (content instanceof RadioGroup) {
			final RadioGroup cast = (RadioGroup) content;
			cast.setSelectedIndex(0);
		}
		row.setSelectedIndex(1);
		return this.mode.getSelected();
	}

	public void events() {
		this.quality.subscribe(Select.CHANGE, (final String text) -> System.out.println(text));
		this.mode.subscribe(RadioGroup.CHANGE, (final String text) -> System.out.println(text));
		this.quality.onChange(text -> System.out.println(text));
		this.setter.accept("High");
	}

	public void show(final Window window) {
		Ewol.getContext().setWindows(window);
		Ewol.getContext().setWindows(null);
	}

	/** A null item or list was ignored, it throws now: a NOTE for each argument that is not a literal. */
	public void items(final String maybeNull, final List<String> list) {
		this.quality.addItem(maybeNull);
		this.quality.setItems(list);
		this.quality.items("a", maybeNull);
		this.quality.items("a", "b");
		this.quality.addItem("literal");
	}

	/** An application's own methods of the same names are not touched. */
	public void addItem(final String text) {
		getSelected().add(text);
	}

	public List<String> getSelected() {
		return new ArrayList<>();
	}
}
