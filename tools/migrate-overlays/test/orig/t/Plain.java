package t;

import org.atriasoft.ewol.widget.Dialog;

/** A handleClose that moves into the constructor, after super(...), with its comment and a neighbour method. */
public class Plain extends Dialog {
	private int cancelled;

	public Plain(final int start) {
		super();
		this.cancelled = start;
	}

	public int cancelled() {
		return this.cancelled;
	}

	/** Counts the cancel, closes. */
	@Override
	protected void handleClose() {
		this.cancelled++;
		autoDestroy();
	}
}
