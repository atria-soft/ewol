package sample;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Select;

/** A widget author of a select and of a box: their hooks overridden. */
public class ShortSelect extends Select<String> {
	@Override
	protected void updateDisplay() {
		super.updateDisplay();
	}

	/** A box at least 20 wide inside. */
	public static class WideBox extends Box {
		@Override
		protected void measure(final Vector2f childMinSize) {
			super.measure(childMinSize.max(new Vector2f(20, 0)));
		}
	}
}
