package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Window;

public final class MotionSound {
	public static void main(final String[] args) {
		// ewol plays nothing itself: give it what plays a file of the theme (the audio stack of the application,
		// a mixer of a game...). Called on the UI thread: hand the file over, do not block.
		ThemeManager.setSoundPlayer(sound -> System.out.println("play " + sound));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		ThemeManager.defineStyle("Button.chime", StyleDefinition.create()
				.extend("Button.primary")
				.set("transition", "background 400ms ease-in-out, glow-color 400ms")
				.set("sound-hover", "url(DATA:/sounds/hover.wav)")       // once per entry of the pointer
				.set("sound-click", "url(DATA:/sounds/click.wav)")       // on the release that clicks
				.set(StyleState.HOVER, "glow-color", "alpha(@primary, 0.6)")
				.set(StyleState.HOVER, "glow-blur", 12));
		return Window.create("Motion").size(480, 240).content(Column.of(
				Button.create("Chime", () -> Dialog.alert("Done", "It opened with a fade").show()).style("Button.chime"),
				Button.create("Slow", () -> {}).transition("background 800ms ease")   // its own, over the theme's
		).gap(12).padding(16));
	}
}
