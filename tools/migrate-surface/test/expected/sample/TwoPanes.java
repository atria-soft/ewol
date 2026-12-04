package sample;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Widget;

/** A container author: reads its children, lays them out by hand. */
public class TwoPanes extends MultiContainer {
	@Override
	protected void measure() {
		super.measure();
		for (final Widget piece : this.getChildren()) {
			piece.calculateMinMaxSize();
			this.minSize = Vector2f.max(this.minSize, piece.getMeasuredMinSize());
		}
	}

	@Override
	protected void onLayout() {
		final int count = this.getChildren().size();
		for (final Widget piece : this.getChildren()) {
			placeChild(piece, this.origin, new Vector2f(this.size.x() / count, this.size.y()));
		}
	}

	public void dropAll() {
		this.subWidget.clear();
	}
}
