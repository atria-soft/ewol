package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class FloatingPanels {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label state = Label.create("The panel is closed").id("state");
		final Window window = Window.create("Floating panels").size(760, 480);
		// a small tool window above the content: the title bar drags it, the edges resize it, a click raises it
		final FloatingPanel tools = FloatingPanel.create("Tools")
				.content(Column.of(Label.create("Brush"), Button.create("Clear")).gap(8).padding(8))
				.bounds(40, 80, 260, 180)
				// the user's actions only, never a setter: the new bounds, the close, the new state
				.onMove(bounds -> state.setText("Moved to " + Math.round(bounds.x()) + ", " + Math.round(bounds.y())))
				.onResize(bounds -> state.setText("Resized to " + Math.round(bounds.width()) + " x " + Math.round(bounds.height())))
				.onMinimise(minimised -> state.setText(minimised ? "Minimised" : "Restored"))
				.onClose(() -> state.setText("The panel is closed"));
		return window.content(Column.of(Button.create("Show the panel", () -> tools.show(window)), state).gap(12).padding(16));
	}
}
