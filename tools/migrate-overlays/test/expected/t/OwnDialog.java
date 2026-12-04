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
		self.close();
	}

	private static void onCancelClicked(final OwnDialog self) {
		self.signalCancel.emit();
		self.close();
	}

	public OwnDialog() {
		setTitle("Own");
		setContent(Column.of(Label.create("Name")));
		sizePercent(50, 60);
		final Button create = Button.create("Create");
		create.onClick(() -> OwnDialog.onValidateClicked(this));
		addFooter(create);
		setPrimaryButton(create);
		final Button cancel = Button.create("Cancel");
		cancel.onClick(() -> OwnDialog.onCancelClicked(this));
		addFooter(cancel);
		final Button close = Button.create("Close", this::cancel);
		addFooter(close);
	}

	/** Sized by hand. */
	public void small() {
		minSize(200, 100).maxSize(300, 200);
		cancel();
	}

	@Override
	public void cancel() {
		this.signalCancel.emit();
		close();
	}

	/** A subclass of the subclass. */
	public static class Twice extends OwnDialog {
		@Override
		public void cancel() {
			close();
		}
	}
}
