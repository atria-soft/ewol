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
	private final Select<String> quality = Select.<String>create();
	private final RadioGroup<String> mode = RadioGroup.<String>vertical();
	private org.atriasoft.ewol.widget.Select<String> full = null;
	private final List<Select<String>> all = new ArrayList<>();
	private final Consumer<String> setter = this.quality::setValue;

	public Select<String> build() {
		final Select<String> select = new Select<String>();
		select.add("Low");
		select.add("High").value("High");
		select.removeAt(0);
		select.clear();
		final String value = select.getValue();
		select.setValue(value);
		final List<String> items = select.getItems();
		final Select<String> named = Select.create("a", "b");
		final Select<String> chained = Select.<String>create().add("x").add("y");
		this.all.add(named);
		this.all.add(chained);
		this.full = select;
		return items.isEmpty() ? select : this.full;
	}

	public RadioButton radios(final Widget content) {
		this.mode.add("Fast");
		this.mode.addRadio(new RadioButton("Slow"));
		this.mode.addRadioWidget(content);
		final RadioGroup<String> row = RadioGroup.<String>horizontal().add("A").add("B");
		if (content instanceof RadioGroup<?>) {
			final RadioGroup<String> cast = (RadioGroup<String>) content;
			cast.setSelectedIndex(0);
		}
		row.setSelectedIndex(1);
		return this.mode.getSelectedRadio();
	}

	public void events() {
		this.quality.subscribe(Select.CHANGE, (final String text) -> System.out.println(text));
		this.mode.subscribe(RadioGroup.CHANGE, (final String text) -> System.out.println(text));
		this.quality.onChange(text -> System.out.println(text));
		this.setter.accept("High");
	}

	public void show(final Window window) {
		Ewol.getContext().show(window);
		Ewol.getContext().setWindows(null);
	}

	/** A null item or list was ignored, it throws now: a NOTE for each argument that is not a literal. */
	public void items(final String maybeNull, final List<String> list) {
		this.quality.add(maybeNull);
		this.quality.setItems(list);
		this.quality.items("a", maybeNull);
		this.quality.items("a", "b");
		this.quality.add("literal");
	}

	/** An application's own methods of the same names are not touched. */
	public void addItem(final String text) {
		getSelected().add(text);
	}

	public List<String> getSelected() {
		return new ArrayList<>();
	}
}
