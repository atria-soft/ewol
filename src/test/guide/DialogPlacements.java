package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class DialogPlacements {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// centered, its natural size: the default
		final Button centered = Button.create("Centered", () -> Dialog.alert("Centered", "The default").show());
		// a corner, 20 px from the edges of the window, 97 % of its width and 80 % of its height at most
		final Button corner = Button.create("Bottom right", () -> Dialog.create()
				.title("Bottom right")
				.content(Label.create("20 px from the edges, up to 97 % x 80 % of the window"))
				.placement(Alignment.BOTTOM_RIGHT)
				.windowMargin(20)
				.sizePercent(97, 80)
				.cancelButton()
				.show());
		// a bar along the top: the full width less the margin, as high as its content, never narrower than 300 px
		final Button bar = Button.create("Top bar", () -> Dialog.create()
				.content(Label.create("A bar along the top"))
				.placement(Alignment.TOP)
				.windowMargin(8)
				.sizePercent(100, 0)
				.minWidth(300)
				.cancelButton()
				.show());
		return Window.create("Placements").size(640, 400).content(Row.of(centered, corner, bar).gap(8).padding(12));
	}
}
