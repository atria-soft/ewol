package t;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.menu.MenuPopup;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.notification.NotificationManager;
import org.atriasoft.ewol.widget.notification.Toast;
import org.atriasoft.ewol.widget.notification.ToastType;

/** A window that shows overlays, in every shape seen downstream. */
public class Overlays1 extends Window {
	private final List<String> log = new ArrayList<>();
	private Widget pause = Label.create("pause");

	private void opened(final String path) {
		this.log.add(path);
	}

	private void closed() {
		this.log.add("closed");
	}

	public void showDialogs() {
		final OwnDialog dialog = new OwnDialog();
		popUpWidgetPush(dialog);
		this.popUpWidgetPush(Dialog.create().title("Loading").dialogSizePercent(45, 25).cancelAction(() -> {}));
		popUpWidgetPush(this.pause);
		if (popUpCount() > 0 && isPopUp(dialog)) {
			popUpWidgetPop();
		}
		getNotification().info("Opened", "a file");
		final NotificationManager manager = getNotificationManager();
		final Toast toast = manager.showToast(ToastType.INFO, "Saved", "a file");
		manager.dismiss(toast);
		pushPopup(this.pause);
	}

	public Window chained() {
		return pushPopup(this.pause);
	}

	/** Method references to the renamed methods. */
	public void references(final Dialog dialog) {
		final Button cancel = Button.create("Cancel", this::popUpWidgetPop);
		final Button close = Button.create("Close", dialog::destroy);
		final Button notify = Button.create("Notify", getNotification()::dismissAll);
		this.log.add(cancel.toString() + close + notify);
	}

	public void files() {
		final FileChooser chooser = FileChooser.open();
		chooser.onValidate(path -> opened(path.toString()));
		chooser.onValidateAll((final List<Path> all) -> this.log.add("all " + all.size()));
		chooser.subscribe(FileChooser.VALIDATE, (final List<Path> all) -> this.log.add("validate"));
		chooser.subscribe(FileChooser.CANCEL, (final Void none) -> this.log.add("cancel"));
		chooser.onClose(this::closed);
		popUpWidgetPush(chooser);
		final ColorPickerDialog picker = ColorPickerDialog.create(Color.RED).onValidate((final Color c) -> this.log.add("color"));
		popUpWidgetPush(picker);
	}

	public void plainDialogs() {
		final String result = "taken";
		final Runnable done = this::closed;
		final Dialog plain = Dialog.create().title("Plain").content(Label.create(result));
		plain.footer(Button.create("OK", () -> plain.destroy()));
		plain.defaultButton(Button.create("Go"));
		plain.onClose(() -> this.log.add(result));
		plain.onClose(done);
		plain.dialogSize(100, 80, 400, 300).onClose(this::closed);
		popUpWidgetPush(plain);
		if (plain.getDefaultButton() != null) {
			plain.activateDefaultButton();
		}
		plain.destroy();
	}

	public void menus() {
		final MenuPopup menu = MenuPopup.create().item("Open", () -> this.log.add("open"));
		menu.onClose(() -> this.log.add("menu closed"));
		menu.subscribe(MenuPopup.CLOSE, (final Void none) -> this.log.add("close"));
		menu.setStyleName("MenuPopup.frame");
		menu.show(this);
		final Popover popover = Popover.create().content(Label.create("tip")).onClose(this::closed);
		popover.show();
		popover.closePopup();
		final SelectPopup select = SelectPopup.create(List.of("a", "b"), 0).onClose(this::closed);
		popUpWidgetPush(select);
		select.close();
	}

	/** Not an overlay: destroy() stays. */
	public void resources(final Own own) {
		own.destroy();
		own.handleClose();
		own.onValidate();
	}

	/** An application class with the same names: never touched. */
	public static final class Own {
		public void destroy() {}

		public void handleClose() {}

		public void onValidate() {}
	}

	/** A helper outside the window: the window is a parameter. */
	public static final class Opener {
		public void open(final Window windows) {
			final FileChooser chooser = FileChooser.openFolder();
			windows.popUpWidgetPush(chooser);
			windows.popUpWidgetPush(Label.create("busy"));
			windows.getNotification().error("Error", "text");
		}
	}
}
