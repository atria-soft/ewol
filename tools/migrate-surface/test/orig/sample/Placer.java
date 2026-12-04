package sample;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Widget;

/** A container author: the three statements of a placement, and what is left alone. */
public class Placer extends MultiContainer {
	private Widget head;

	private Vector2f next() {
		return this.size;
	}

	@Override
	public void onChangeSize() {
		final List<Widget> pieces = this.getSubWidgets();
		final Widget first = pieces.get(0);
		final Widget second = pieces.get(1);
		// the order of the first two does not matter
		first.setOrigin(this.origin);
		first.setSize(this.size);
		first.onChangeSize();
		second.setSize(new Vector2f(this.size.x() / 2, this.size.y()));
		second.setOrigin(this.origin);
		second.onChangeSize();
		// a field as receiver, a read of the field subWidget in an argument
		this.head.setOrigin(this.origin);
		this.head.setSize(new Vector2f(this.size.x() / this.subWidget.size(), this.size.y()));
		this.head.onChangeSize();
		// not rewritten: a call as receiver, a side effect or a call of the user in an argument, the receiver read, a comment in between
		pieces.get(2).setOrigin(this.origin);
		pieces.get(2).setSize(this.size);
		pieces.get(2).onChangeSize();
		first.setOrigin(next());
		first.setSize(this.size);
		first.onChangeSize();
		second.setSize(second.getSize());
		second.setOrigin(this.origin);
		second.onChangeSize();
		this.head.setOrigin(this.origin);
		// then its size
		this.head.setSize(this.size);
		this.head.onChangeSize();
		// not consecutive
		first.setOrigin(this.origin);
		first.setSize(this.size);
		requestUpdateSize();
		first.onChangeSize();
		// alone
		second.setSize(this.size);
		second.calculateMinMaxSize();
	}
}

/** Outside a widget, the three calls stay one by one. */
class Outside {
	public void place(final Widget child, final Vector2f origin, final Vector2f size) {
		child.setOrigin(origin);
		child.setSize(size);
		child.onChangeSize();
	}
}
