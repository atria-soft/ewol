package t;

import java.util.function.Function;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Widget;

public class Toolbar {
	private final Button pause = Button.create("Pause");
	private boolean paused = false;

	/** An application's own label(...): never touched. */
	static String label(final String text) {
		return "[" + text + "]";
	}

	public Widget build() {
		this.pause.onClick(() -> {
			this.paused = !this.paused;
			this.pause.text(this.paused ? "Resume" : "Pause");
		});
		final Button save = Button.create().text(label("Save"));
		final Function<String, Button> labelOf = this.pause::text;
		labelOf.apply("Pause");
		return save;
	}
}
