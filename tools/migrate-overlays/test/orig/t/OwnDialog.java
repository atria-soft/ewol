package t;

import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;

/** A dialog subclass, as the map editors write them. */
public class OwnDialog extends Dialog {
	public final SignalEmpty signalValidate = new SignalEmpty();
	public final SignalEmpty signalCancel = new SignalEmpty();

	private static void onValidateClicked(final OwnDialog self) {
		self.signalValidate.emit();
		self.autoDestroy();
	}

	private static void onCancelClicked(final OwnDialog self) {
		self.signalCancel.emit();
		self.autoDestroy();
	}

	public OwnDialog() {
		setTitle("Own");
		setContentWidget(Column.of(Label.create("Name")));
		setDialogSizePercent(50, 60);
		final Button create = Button.create("Create");
		create.onClick(() -> OwnDialog.onValidateClicked(this));
		addFooterWidget(create);
		setDefaultButton(create);
		final Button cancel = Button.create("Cancel");
		cancel.onClick(() -> OwnDialog.onCancelClicked(this));
		addFooterWidget(cancel);
		final Button close = Button.create("Close", this::handleClose);
		addFooterWidget(close);
	}

	/** Sized by hand. */
	public void small() {
		setDialogSize(200, 100, 300, 200);
		handleClose();
	}

	@Override
	protected void handleClose() {
		this.signalCancel.emit();
		autoDestroy();
	}

	/** A subclass of the subclass. */
	public static class Twice extends OwnDialog {
		@Override
		protected void handleClose() {
			super.handleClose();
		}
	}
}
