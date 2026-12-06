package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadialItem;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.Window;

public final class RadialChoices {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing chosen").id("status");
		// from 2 to 12 items, the first at the top then clockwise; one has a sub-ring, one is disabled
		final RadialMenu ring = RadialMenu.create(
				RadialItem.of("Attack", "edit").shortcut('a'),
				RadialItem.of("Heal", "plus"),
				RadialItem.of("Spells", "settings").sub(RadialItem.of("Fire"), RadialItem.of("Ice"), RadialItem.of("Light")),
				RadialItem.of("Drop", "delete").disabled(true))
				.onSelect(item -> status.setText("Chose " + item.getLabel()))
				.onCancel(() -> status.setText("Cancelled"));
		final Window window = Window.create("Radial menu").size(520, 360);
		// the ring opens around a point of the window: the pointer of a right click, or here the middle
		final Button open = Button.create("Open the ring").id("open")
				.onClick(() -> ring.open(window, 260, 180));
		return window.content(Column.of(open, status).gap(12).padding(14));
	}
}
