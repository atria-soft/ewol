package t;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Window;

/** The action of the default button validates, the other buttons cancel; a dialog that has a listener. */
public class Defaults extends Window {
	private int count;

	private void save() {
		this.count++;
	}

	/** Reached from the action of the default button. */
	private void validated(final Dialog dialog) {
		save();
		dialog.close(CloseResult.CONFIRMED);
	}

	public void direct() {
		final Dialog dialog = Dialog.create().title("Direct");
		dialog.setDefaultButton(Button.create("OK", () -> dialog.close(CloseResult.CONFIRMED)));
		dialog.addFooter(Button.create("Cancel", () -> dialog.close()));
		dialog.show(this);
	}

	public void viaVariable() {
		final Dialog dialog = Dialog.create().title("Variable");
		final Button ok = Button.create("OK");
		ok.onClick(() -> validated(dialog));
		dialog.setDefaultButton(ok);
		final Button other = Button.create("Other", () -> dialog.close());
		dialog.addFooter(other);
		dialog.show(this);
	}

	public void reference() {
		final Dialog dialog = Dialog.create().title("Reference");
		dialog.defaultButton(Button.create("OK", () -> dialog.close(CloseResult.CONFIRMED)));
		dialog.show(this);
	}

	public void popping() {
		final Dialog dialog = Dialog.create().title("Pop");
		dialog.setDefaultButton(Button.create("OK", this::closeTopPopup));
		dialog.show(this);
	}

	public void watched() {
		final Dialog dialog = Dialog.create().title("Watched");
		dialog.onClose(result -> this.count++);
		dialog.addFooter(Button.create("Done", () -> dialog.close()));
		dialog.show(this);
	}
}
