package t;

import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.ewol.widget.Dialog;

/** A handleClose whose body cannot move into the constructor: it names a parameter of it. */
public class Conflict extends Dialog {
	public final SignalEmpty signalCancel = new SignalEmpty();
	private final String name;

	public Conflict(final String name) {
		this.name = name;
		setTitle(name);
	}

	/** Says its name, then closes. */
	@Override
	public void cancel() {
		if (!isShowing()) {
			return;
		}
		this.signalCancel.emit();
		System.out.println(name);
		close();
	}
}
