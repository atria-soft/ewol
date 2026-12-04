package sample;

import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;

/** A dialog: its getContent() / setContent(w) are its content, not the frame that getSubWidget() / setSubWidget(w) gave. */
public class Notice extends Dialog {
	public Widget frame() {
		return getSubWidget();
	}

	public Widget frameOf(final Notice other) {
		return other.getSubWidget();
	}

	/** The same calls in anonymous and local classes of the dialog: they reach the dialog's methods. */
	public Runnable later() {
		class Local {
			Widget frame() {
				return getSubWidget();
			}
		}
		return new Runnable() {
			@Override
			public void run() {
				final Widget inside = getSubWidget();
				final Widget again = Notice.this.getSubWidget();
				setSubWidget(new Label("x"));
				new Local().frame();
			}
		};
	}
}
