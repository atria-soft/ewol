package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Closing implements EwolApplication {
	private boolean saved = false;

	public static void main(final String[] args) {
		Ewol.run(args, new Closing());
	}

	@Override
	public void onCreate(final EwolContext context) {
		context.show(window());
	}

	Window window() {
		final Label status = Label.create("Nothing saved yet");
		return Window.create("Closing").size(400, 200).content(Column.of(
				status,
				Button.primary("Save", () -> {
					this.saved = true;
					status.setText("Saved");
				})
		).gap(8).padding(12));
	}

	/** The user closes the window (the cross, Alt+F4): without this method, ewol ends the application at once. */
	@Override
	public void onKillDemand(final EwolContext context) {
		if (this.saved) {
			context.exit(0);
			return;
		}
		Dialog.confirm("Quit?", "The changes are not saved.")
				.confirmButton("Quit", ButtonVariant.DANGER)           // Escape keeps the application open
				.onConfirm(() -> context.exit(0))
				.show();
	}
}
