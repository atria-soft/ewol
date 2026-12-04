package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;

public final class Popovers {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a tooltip: a text shown after a short hover
		final Button save = Button.icon("save", () -> {}).tooltip("Save the map (Ctrl+S)");
		// a popover: any content next to the widget, while the mouse is over it (or the keyboard focus)
		final PopoverTrigger help = PopoverTrigger.create(Label.create("What is a seed?"))
				.position(PopoverPosition.RIGHT)
				.popoverContent(() -> Column.of(
						Label.heading("Seed"),
						Label.create("The number the map is generated from.")).gap(4).padding(8));
		return Window.create("Popovers").size(480, 240).content(Column.of(save, help).gap(12).padding(12));
	}
}
