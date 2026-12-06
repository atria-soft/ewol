package sample.atriasoft.ewol;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.Widget;

/** Settings of a game: switches, and key bindings that refuse a key bound twice. */
final class ShowcaseKeysPage extends ShowcasePage {
	/** The actions and their default keys, in the order of the form. */
	private static final String[][] ACTIONS = { { "forward", "w" }, { "back", "s" }, { "left", "a" }, { "right", "d" },
			{ "jump", "space" }, { "attack", "mouse-left" }, { "map", "ctrl+m" } };

	@Override
	String titleKey() {
		return "showcase.page.keys";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("keys", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Label switched = Label.muted(tr("showcase.keys.events.none"));
		final Switch music = Switch.create(tr("showcase.keys.music")).checked(true)
				.onChange(on -> switched.setText(tr(on ? "showcase.keys.events.on" : "showcase.keys.events.off",
						tr("showcase.keys.music"))));
		final Switch effects = Switch.create(tr("showcase.keys.effects"))
				.onChange(on -> switched.setText(tr(on ? "showcase.keys.events.on" : "showcase.keys.events.off",
						tr("showcase.keys.effects"))));
		final Switch subtitles = Switch.create(tr("showcase.keys.subtitles")).checked(true).disabled(true);
		final Switch bare = Switch.create();
		sections.add(section(tr("showcase.keys.switches"), music, effects, subtitles, row(bare,
				Label.muted(tr("showcase.keys.bare"))), switched));

		final Label bound = Label.muted(tr("showcase.keys.events.none"));
		final Map<String, KeyField> fields = new LinkedHashMap<>();
		final Form form = Form.create();
		for (final String[] action : ACTIONS) {
			final String name = action[0];
			final KeyField field = KeyField.create().value(action[1]).allowMouse(true)
					.validator(chord -> usedBy(fields, name, chord))
					.onChange(chord -> bound.setText(chord == null
							? tr("showcase.keys.events.cleared", tr("showcase.keys.action." + name))
							: tr("showcase.keys.events.bound", tr("showcase.keys.action." + name), chord)));
			field.maxWidth(320);
			fields.put(name, field);
			form.row(tr("showcase.keys.action." + name), field);
		}
		final KeyField single = KeyField.create().value("q").allowModifiers(false).clearable(false).maxWidth(320);
		form.row(tr("showcase.keys.single"), single);
		final Button reset = Button.create(tr("showcase.keys.reset"), () -> {
			for (final String[] action : ACTIONS) {
				fields.get(action[0]).setValue(action[1]);
			}
			bound.setText(tr("showcase.keys.events.reset"));
		});
		sections.add(section(tr("showcase.keys.bindings"), form, buttons(reset), bound));
	}

	/** @return the message refusing the chord when another action has it, null when it is free */
	private static String usedBy(final Map<String, KeyField> fields, final String action, final KeyChord chord) {
		for (final Map.Entry<String, KeyField> other : fields.entrySet()) {
			if (!other.getKey().equals(action) && chord.equals(other.getValue().getValue())) {
				return tr("showcase.keys.used", tr("showcase.keys.action." + other.getKey()));
			}
		}
		return null;
	}
}
