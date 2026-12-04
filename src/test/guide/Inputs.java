package guide;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class Inputs {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Change something");
		final TextField name = TextField.create().placeholder("Your name").minWidth(200)
				.onChange(text -> status.setText("Typing: " + text))       // each change made by the user
				.onSubmit(text -> status.setText("Hello " + text));        // Enter
		final NumberField age = NumberField.create().range(0, 130).value(30)
				.onChange(value -> status.setText("Age " + value.intValue()));
		final CheckBox newsletter = CheckBox.create("Send me the newsletter")
				.onChange(checked -> status.setText(checked ? "Subscribed" : "Unsubscribed"));
		final ProgressBar level = ProgressBar.create().progress(0.5f).minWidth(200);
		final Slider volume = Slider.create().range(0, 100).value(50).minWidth(200);
		// subscribe(...) instead of onChange(...): the Subscription removes the listener
		final Subscription following = volume.subscribe(Slider.CHANGE,
				value -> level.setProgress(value.floatValue() / 100));
		final ColorPicker color = ColorPicker.create(Color.CORAL).onChange(picked -> status.setText("Color " + picked));
		final Button reset = Button.create("Reset", () -> {
			name.setText("");          // setters never emit: no onChange runs here
			volume.setValue(50);
			level.setProgress(0.5f);
		}).variant(ButtonVariant.FLAT);
		return Window.create("Inputs").size(520, 420).content(Column.of(
				name, age, newsletter,
				Row.of(volume, level).gap(8),
				color,
				Row.of(reset, Button.danger("Stop following", following::unsubscribe)).gap(8),
				status
		).gap(10).padding(12));
	}
}
