package guide;

import java.util.LinkedHashMap;
import java.util.Map;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.Window;

public final class KeyBindings {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Map<String, String> defaults = new LinkedHashMap<>();
		defaults.put("Forward", "w");
		defaults.put("Back", "s");
		defaults.put("Jump", "space");
		defaults.put("Attack", "mouse-left");
		final Map<String, KeyField> keys = new LinkedHashMap<>();
		final Label summary = Label.muted("").id("summary");
		final Switch music = Switch.create("Music").checked(true);
		final Runnable update = () -> {
			final StringBuilder text = new StringBuilder(music.isChecked() ? "Music on |" : "Music off |");
			for (final KeyField field : keys.values()) {
				text.append(' ').append(field.getValue() == null ? "-" : field.getValue().toString());
			}
			summary.setText(text.toString());
		};
		music.onChange(on -> update.run());                   // the user's toggle only
		final Form form = Form.create().row(music);
		for (final Map.Entry<String, String> action : defaults.entrySet()) {
			final KeyField field = KeyField.create().value(action.getValue())   // the text of a shortcut: "ctrl+s", "F5"
					.allowMouse(true)                                           // a click while it waits is bound too
					.id("key-" + action.getKey().toLowerCase())
					// a key bound twice: refused with a message, the field waits for another key
					.validator(chord -> usedBy(keys, action.getKey(), chord))
					.onChange(chord -> update.run());
			keys.put(action.getKey(), field);
			form.row(action.getKey(), field);
		}
		final Button reset = Button.create("Reset keys", () -> {
			for (final Map.Entry<String, String> action : defaults.entrySet()) {
				keys.get(action.getKey()).setValue(action.getValue());   // setters never emit
			}
			update.run();
		});
		update.run();
		return Window.create("Options").size(420, 360).content(Column.of(form, reset, summary).gap(12).padding(12));
	}

	/** @return why the chord cannot be bound to the action (another action has it), or null when it can */
	private static String usedBy(final Map<String, KeyField> keys, final String action, final KeyChord chord) {
		for (final Map.Entry<String, KeyField> other : keys.entrySet()) {
			if (!other.getKey().equals(action) && chord.equals(other.getValue().getValue())) {
				return "Already used by " + other.getKey();
			}
		}
		return null;
	}
}
