package sample;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Widget;

/** A container author: reads its children, lays them out by hand. */
public class TwoPanes extends MultiContainer {
	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
		for (final Widget piece : this.subWidget) {
			piece.calculateMinMaxSize();
			this.minSize = Vector2f.max(this.minSize, piece.getCalculateMinSize());
		}
	}

	@Override
	public void onChangeSize() {
		final int count = this.subWidget.size();
		for (final Widget piece : this.subWidget) {
			piece.setOrigin(this.origin);
			piece.setSize(new Vector2f(this.size.x() / count, this.size.y()));
			piece.onChangeSize();
		}
	}

	public void dropAll() {
		this.subWidget.clear();
	}
}
