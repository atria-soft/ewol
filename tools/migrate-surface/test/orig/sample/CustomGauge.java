package sample;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Widget;

/** A widget author: hooks overridden, requests on itself. */
public class CustomGauge extends Widget {
	private float value = 0;

	public void setValue(final float value) {
		this.value = value;
		markToRedraw();
		requestUpdateSize();
	}

	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
		this.minSize = new Vector2f(40, 12);
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
	}

	@Override
	protected void autoDestroy() {
		super.autoDestroy();
	}

	public void grab() {
		keepFocus();
		keepFocusFromKeyboard();
		calculateSize();
	}
}
