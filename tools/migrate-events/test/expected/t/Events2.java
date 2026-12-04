package t;

import java.util.List;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.etk.Color;

/** Renamed methods, the double API, texts, and the setters that do not emit any more. */
public class Events2 {
	private float amount = 0.0f;
	private String name = "";
	private long count = 0;
	private final Slider slider = Slider.create();
	private final Select select = Select.create("a", "b");
	private final CheckBox check = CheckBox.create("c");
	private final NumberField field = NumberField.create();
	private TreeView tree = null;
	private final boolean open = true;

	private static void onValue(final Events2 self, final float value) {
		self.amount = value;
	}

	private void changed(final float value) {
		this.amount = value;
	}

	private Select pick() {
		return this.select;
	}

	private void pickedBoth(final Integer index, final String value) {
		this.amount = index + value.length();
	}

	private void picked(final int index) {
		this.amount = index;
	}

	void renames() {
		final Button button = Button.create("b");
		button.onPress(() -> this.amount = 1.0f);
		button.onRelease(() -> this.amount = 2.0f).onClick(() -> this.amount = 3.0f);
		final Label label = Label.create("l");
		label.onClick(() -> this.amount = 4.0f);
		final TextField text = new TextField();
		text.onChange(s -> this.amount = s.length());
		text.onSubmit(s -> this.amount = s.length());
		final CheckBox box = CheckBox.create("x");
		box.onChange(on -> this.amount = on ? 1.0f : 0.0f);
		final RadioButton radio = new RadioButton("r");
		radio.onChange(on -> this.amount = on ? 1.0f : 0.0f);
		final Slider s = Slider.create();
		s.onChange(v -> this.amount = v.floatValue());
		s.onChange((final Double v) -> this.changed(v.floatValue()));
		s.onChange((final Double v) -> {
			final float local = v.floatValue();
			this.amount = v + local;
			this.name = String.format("%.2f", v);
		});
		s.onChange(value -> this.changed(value.floatValue()));
		final NumberField n = NumberField.create();
		n.onChange(v -> this.amount = v.floatValue());
		n.onChange(v -> this.amount = v.floatValue());
		n.onChange((final Double v) -> this.count = Math.round(v));
		final ColorPicker picker = ColorPicker.create();
		picker.onChange(c -> this.amount = c.r());
		final ColorPickerDialog colorDialog = ColorPickerDialog.create();
		colorDialog.onChange(c -> this.amount = c.r()).onCancel(() -> this.amount = 0.0f);
		final Select sel = Select.create("a");
		sel.onIndexChange((final int index) -> this.amount = index);
		sel.onIndexChange(this::picked);
		sel.onIndexChange((final int index) -> { final String value = sel.getSelectedValue(); this.amount = index + value.length(); });
		sel.onIndexChange(index -> this.amount = index);
		sel.onChange((final String value) -> this.name = value);
		sel.onIndexChange((final int index) -> {
			final String value = sel.getSelectedValue();
			if (index >= 0) {
				this.name = value;
			}
		});
		sel.onIndexChange((final int index) -> {
			final String value = sel.getSelectedValue();
			if (value.isEmpty() && false) {
				this.amount = 0.0f;
			}
		});
		this.select.onIndexChange((final int index) -> { final String value = this.select.getSelectedValue(); this.amount = index + value.length(); });
		pick().onSelectionChanged((final Integer index, final String value) -> this.amount = index + value.length());
		sel.onSelectionChanged(this::pickedBoth);
		final RadioGroup group = new RadioGroup();
		group.onIndexChange(index -> this.amount = index);
		final SplitPane split = SplitPane.create();
		split.onChange(p -> this.amount = p);
		final Dialog dialog = Dialog.create();
		dialog.cancelAction(() -> this.amount = 0.0f);
		final FileChooser chooser = FileChooser.create();
		chooser.onCancel(() -> this.amount = 0.0f);
		final Section section = Section.create("s");
		section.onCheckedChange(checked -> { if (checked) { this.amount = 1.0f; } });
		section.onCheckedChange(checked -> {
			if (checked) {
				return;
			}
			this.amount = 0.0f;
		});
		section.onCheckedChange(checked -> { if (checked) { this.open(); } });
		final MenuItem item = MenuItem.create("i");
		item.onClick(() -> this.amount = 1.0f);
		item.disabled(false);
		item.disabled(true);
		item.disabled(!this.open);
		item.disabled(this.open);
		item.disabled(!(this.amount > 1.0f));
		final boolean enabled = !item.isDisabled();
		final boolean disabled = item.isDisabled();
		final boolean both = !item.isDisabled() && this.open;
		final double shown = n.getValue();
		final String escaped = TextBase.escapeMarkup("a<b");
	}

	private void open() {
		this.amount = 1.0f;
	}

	void numbers(final long count, final int decimals) {
		final NumberField a = NumberField.create().range(0.0, 100.0).value(1.5).increment(0.05).decimals(2);
		final NumberField b = NumberField.create().decimals(1).min(-5.0).max(50.0);
		b.setValue(2.5);
		b.range(0.0, 10.0);
		final NumberField c = NumberField.create().decimals(0).range(0, 100).value(3);
		final NumberField d = NumberField.create().range(0, 100).value(3).increment(1);
		final NumberField e = NumberField.create().decimals(2).value(count);
		final NumberField f = NumberField.create().range(0, 100).value(30).decimals(decimals);
		this.field.decimals(3);
		this.field.setValue(1.5);
		final NumberField g = NumberField.create().decimals(1);
		g.value(10);
		g.setDecimals(2);
		final long l = Math.round(d.getValue());
		final int i = c.getValue() > 0 ? 1 : 0;
		final long m = Math.round(c.getValue());
		final int n = (int) c.getMax();
		final long scaled = a.getValue();
		final double dd = a.getValue();
		final float ff = (float) a.getValue();
		final long unknown = unknownField().getValue();
		this.amount = a.getValue();
		takesLong(Math.round(c.getMax()));
	}

	private NumberField unknownField() {
		return this.field;
	}

	private void takesLong(final long value) {
		this.amount = value;
	}

	void sliders(final Slider s) {
		final float f = (float) s.getValue();
		final Float boxed = (float) s.getMax();
		final double d = s.getMin();
		final int i = (int) s.getValue();
		final float ff = (float) s.getStep();
		final float g = (float) this.slider.getValue();
		final double dd = s.getValue();
		s.markers(List.of(0.1f, 0.5f));
		s.markers(0.1f, 0.5f);
		s.setMarkers(new java.util.ArrayList<Float>());
		final List<Float> markers = s.getMarkers();
		this.amount = (float) s.getValue();
		takesFloat((float) s.getValue());
	}

	private void takesFloat(final float value) {
		this.amount = value;
	}

	void labels(final String name) {
		final Label a = new Label("").markup("<b>bold</b>");
		final Label b = new Label("plain");
		final Label c = Label.create("").markup("one<br/>two");
		final Label d = Label.create(name);
		a.setMarkup("<i>x</i>");
		a.setText("x");
		a.setText(name);
		a.markup("<font color=\"#ff0000\">red</font>").grow();
		final Label e = new Label("").markup("<b>" + name + "</b>");
		final Label f = new Label(name + " and more");
		final Label g = new Label("").markup("Tom &amp; Jerry");
		final Label h = new Label("1 < 2");
		final Label k = new Label("<center>x</center>") {
			@Override
			public void onRegenerateDisplay() {
				super.onRegenerateDisplay();
			}
		};
		final Button button = Button.create("<b>no</b>");
		button.label("<u>no</u>");
		final CheckBox box = CheckBox.create("<i>no</i>");
		final CheckBox box2 = new CheckBox("<b>no</b>");
		box2.setText("<b>no</b>");
		final RadioButton radio = new RadioButton("<b>no</b>");
		final Icon icon = Icon.create("x");
		icon.setSecondaryTint(null);
		a.setText(null);
	}

	void setters(final Select sel, final TreeNode<String> node) {
		final Slider local = Slider.create();
		local.setValue(1.0f);
		local.onChange(v -> this.amount = v.floatValue());
		local.setValue(2.0f);
		this.slider.setValue(3.0f);
		this.slider.onChange(v -> this.amount = v.floatValue());
		this.slider.setValue(4.0f);
		this.slider.value(5.0f);
		this.select.setSelectedIndex(1);
		this.select.setItems(List.of("x"));
		this.select.onIndexChange(i -> this.amount = i);
		this.select.setSelectedIndex(2);
		this.select.setSelectedValue("x");
		this.select.addItem("y");
		sel.setSelectedIndex(0);
		this.check.setChecked(true);
		this.check.toggle();
		this.check.onChange(on -> this.amount = 1.0f);
		this.check.setChecked(false);
		this.check.checked(true);
		this.field.setValue(0.001);
		this.field.onChange(v -> this.amount = v.floatValue());
		this.field.setValue(0.002);
		final SplitPane split = SplitPane.create();
		split.onChange(p -> this.amount = p);
		split.setSplitPosition(0.5f);
		final ColorPicker picker = ColorPicker.create();
		picker.onChange(c -> this.amount = c.r());
		picker.setValue(Color.RED);
		final Section section = Section.create("s");
		section.onCheckedChange(checked -> { if (checked) { this.amount = 1.0f; } });
		section.setChecked(true);
		if (this.tree != null) {
			this.tree.onSelect(n -> this.amount = 1.0f);
			this.tree.setSelectedNode(node);
		}
	}

	void trees() {
		final TreeView view = new TreeView();
		view.onSelect(n -> this.amount = 1.0f);
		final TreeView made = TreeView.create();
		final List<TreeView> views = List.of(view, made);
		final Object o = view;
		if (o instanceof TreeView) {
			this.amount = 1.0f;
		}
	}
}
