package t;

import org.atriasoft.esignal.Connection;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.widget.Widget;

/** The frame tick of the ObjectManager: gone, the site is UNDECIDED (Ewol.every). */
public class Ticker extends Widget {
	private final Connection handle;

	public Ticker() {
		this.handle = EwolObject.getObjectManager().periodicCall.connect(this, Ticker::tick);
	}

	private static void tick(final Ticker self, final EventTime event) {
		self.markToRedraw();
	}

	@Override
	public void destroy() {
		this.handle.close();
		super.destroy();
	}
}
