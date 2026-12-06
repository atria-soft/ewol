package bench;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;

/** Reference solution of task 05: a HUD over a 3D view. */
public final class Task05 {
	private static final int MAGAZINE = 12;

	private Task05() {
	}

	public static Window window() {
		final Box scene = new Box().background(Color.DARK_GRAY).id("scene").stretch().grow();
		final ProgressBar health = ProgressBar.create().progress(1f).widthPercent(25).height(16).id("health");
		final Label healthText = Label.create("HP 100").id("health-text");
		final Column healthBlock = Column.of(healthText, health).gap(4).padding(12).align(Alignment.TOP_LEFT);
		final Label ammo = Label.title("Ammo 12/12").id("ammo");
		final Box ammoBox = new Box(ammo).padding(12).align(Alignment.BOTTOM_RIGHT);
		final Box minimap = Box.panel(Label.muted("Map")).widthPercent(20).heightPercent(25).id("minimap")
				.align(Alignment.TOP_RIGHT).margin(12);
		final int[] state = { 100, MAGAZINE };
		final Runnable refresh = () -> {
			healthText.setText("HP " + state[0]);
			health.progress(state[0] / 100f);
			health.fillColor(state[0] <= 30 ? Color.RED : Color.GREEN);
			ammo.setText("Ammo " + state[1] + "/" + MAGAZINE);
		};
		refresh.run();
		final Window window = Window.create("HUD").size(800, 600).content(Stack.create().add(scene, healthBlock, minimap, ammoBox));
		window.shortcut("f", () -> {
			state[1] = Math.max(0, state[1] - 1);
			refresh.run();
		});
		window.shortcut("r", () -> {
			state[1] = MAGAZINE;
			refresh.run();
		});
		window.shortcut("x", () -> {
			state[0] = Math.max(0, state[0] - 20);
			refresh.run();
		});
		return window;
	}
}
