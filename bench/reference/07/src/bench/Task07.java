package bench;

import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

/** Reference solution of task 07: the screen holding the lamp. */
public final class Task07 {
	private Task07() {
	}

	public static Window window() {
		final Label state = Label.create("Lamp: off").id("state");
		final Lamp lamp = new Lamp();
		lamp.id("lamp");
		lamp.onChange(on -> state.setText(on ? "Lamp: on" : "Lamp: off"));
		return Window.create("Lamp").size(320, 240).content(Column.of(lamp, state).gap(12).padding(12));
	}
}
