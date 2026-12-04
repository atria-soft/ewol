package sample;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.FocusCause;

/** A widget author: hooks overridden, requests on itself. */
public class CustomGauge extends Widget {
	private float value = 0;

	public void setValue(final float value) {
		this.value = value;
		requestRedraw();
		requestLayout();
	}

	@Override
	protected void measure() {
		super.measure();
		this.minSize = new Vector2f(40, 12);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
	}

	@Override
	protected void onDispose() {
		super.onDispose();
	}

	public void grab() {
		requestFocus();
		requestFocus(FocusCause.KEYBOARD);
		calculateSize();
	}
}
