package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Hello {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label greeting = Label.create("Hello, world!");
		return Window.create("Hello").size(400, 200).content(
				Column.of(
						greeting,
						Button.primary("Click me", () -> greeting.setText("Clicked!"))
				).gap(8).padding(12));
	}
}
