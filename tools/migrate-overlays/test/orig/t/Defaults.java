package t;

import org.atriasoft.ewol.widget.Button;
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
		dialog.destroy();
	}

	public void direct() {
		final Dialog dialog = Dialog.create().title("Direct");
		dialog.setDefaultButton(Button.create("OK", () -> dialog.destroy()));
		dialog.addFooterWidget(Button.create("Cancel", () -> dialog.destroy()));
		popUpWidgetPush(dialog);
	}

	public void viaVariable() {
		final Dialog dialog = Dialog.create().title("Variable");
		final Button ok = Button.create("OK");
		ok.onClick(() -> validated(dialog));
		dialog.setDefaultButton(ok);
		final Button other = Button.create("Other", () -> dialog.destroy());
		dialog.addFooterWidget(other);
		popUpWidgetPush(dialog);
	}

	public void reference() {
		final Dialog dialog = Dialog.create().title("Reference");
		dialog.defaultButton(Button.create("OK", dialog::destroy));
		popUpWidgetPush(dialog);
	}

	public void popping() {
		final Dialog dialog = Dialog.create().title("Pop");
		dialog.setDefaultButton(Button.create("OK", this::popUpWidgetPop));
		popUpWidgetPush(dialog);
	}

	public void watched() {
		final Dialog dialog = Dialog.create().title("Watched");
		dialog.onClose(() -> this.count++);
		dialog.addFooterWidget(Button.create("Done", () -> dialog.destroy()));
		popUpWidgetPush(dialog);
	}
}
