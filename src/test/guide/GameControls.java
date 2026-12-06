package guide;

import java.util.LinkedHashMap;
import java.util.Map;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

/** The window of a game: it sees every key, and an action lasts while its key is held. */
public final class GameControls extends Window {
	private final Map<String, KeyChord> bindings = new LinkedHashMap<>();
	private final Map<String, Boolean> held = new LinkedHashMap<>();
	private final Label state = Label.muted("").id("state");

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static GameControls window() {
		final GameControls game = new GameControls();
		game.bind("forward", "w");          // the values of the KeyFields, read back from the settings
		game.bind("run", "shift");
		game.bind("map", "ctrl+m");
		game.setTitle("Game");
		game.size(400, 200);
		game.setContent(game.state);
		game.update();
		return game;
	}

	private void bind(final String action, final String chord) {
		this.bindings.put(action, KeyChord.parse(chord));
		this.held.put(action, false);
	}

	@Override
	protected boolean onEventShortCut(final KeySpecial special, final Character character, final KeyKeyboard key,
			final boolean isDown) {
		boolean used = false;
		for (final Map.Entry<String, KeyChord> binding : this.bindings.entrySet()) {
			// the press: the key, with the modifiers it names held (W walks while Shift runs);
			// the release: the key, whatever is held now (Shift let go first or not)
			final boolean match = isDown ? binding.getValue().matchesKey(special, character, key)
					: binding.getValue().matchesRelease(character, key);
			if (match) {
				this.held.put(binding.getKey(), isDown);
				used = true;
			}
		}
		if (!used) {
			return super.onEventShortCut(special, character, key, isDown);
		}
		update();
		return true;
	}

	private void update() {
		final StringBuilder text = new StringBuilder();
		for (final Map.Entry<String, Boolean> action : this.held.entrySet()) {
			if (action.getValue()) {
				text.append(text.isEmpty() ? "" : " + ").append(action.getKey());
			}
		}
		this.state.setText(text.isEmpty() ? "standing" : text.toString());
	}
}
