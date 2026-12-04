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
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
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
		dialog.show(this);
		Dialog.create().title("Loading").sizePercent(45, 25).cancelAction(() -> {}).show(this);
		showPopup(this.pause);
		if (getPopupCount() > 0 && isPopup(dialog)) {
			closeTopPopup();
		}
		notifications().info("Opened", "a file");
		final NotificationManager manager = notifications();
		final Toast toast = manager.show(ToastType.INFO, "Saved", "a file");
		toast.close();
		showPopup(this.pause);
	}

	public Window chained() {
		return pushPopup(this.pause);
	}

	/** Method references to the renamed methods. */
	public void references(final Dialog dialog) {
		final Button cancel = Button.create("Cancel", this::closeTopPopup);
		final Button close = Button.create("Close", dialog::close);
		final Button notify = Button.create("Notify", notifications()::dismissAll);
		this.log.add(cancel.toString() + close + notify);
	}

	public void files() {
		final FileChooser chooser = FileChooser.open();
		chooser.onConfirm(path -> opened(path.toString()));
		chooser.onConfirmAll((final List<Path> all) -> this.log.add("all " + all.size()));
		chooser.subscribe(FileChooser.CONFIRM, (final List<Path> all) -> this.log.add("validate"));
		chooser.subscribe(FileChooser.CANCEL, (final Void none) -> this.log.add("cancel"));
		chooser.onClose(result -> this.closed());
		chooser.show(this);
		final ColorPickerDialog picker = ColorPickerDialog.create(Color.RED).onConfirm((final Color c) -> this.log.add("color"));
		picker.show(this);
	}

	public void plainDialogs() {
		final String result = "taken";
		final Runnable done = this::closed;
		final Dialog plain = Dialog.create().title("Plain").content(Label.create(result));
		plain.addFooter(Button.create("OK", () -> plain.close()));
		plain.defaultButton(Button.create("Go"));
		plain.onClose(result2 -> this.log.add(result));
		plain.onClose(result2 -> done.run());
		plain.minSize(100, 80).maxSize(400, 300).onClose(result2 -> this.closed());
		plain.show(this);
		if (plain.getPrimaryButton() != null) {
			plain.pressPrimaryButton();
		}
		plain.close();
	}

	public void menus() {
		final Menu menu = Menu.create().item("Open", () -> this.log.add("open"));
		menu.onClose(result -> this.log.add("menu closed"));
		menu.subscribe(Menu.CLOSE, (final Void none) -> this.log.add("close"));
		menu.setStyleName("Menu.frame");
		menu.show(this);
		final Popover popover = Popover.create().content(Label.create("tip")).onClose(result -> this.closed());
		popover.show();
		popover.close();
		final SelectPopup select = SelectPopup.create(List.of("a", "b"), 0).onClose(result -> this.closed());
		select.show(this);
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
			chooser.show(windows);
			windows.showPopup(Label.create("busy"));
			windows.notifications().error("Error", "text");
		}
	}
}
