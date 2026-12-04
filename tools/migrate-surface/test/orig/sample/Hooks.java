package sample;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Widget;

/** A widget author: the hooks that are protected in the new ewol, overridden as public. */
public class Hooks extends Widget {
	@Override
	public void calculateMinMaxSize() {
		super.calculateMinMaxSize();
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
	}

	@Override
	public void setSize(final Vector2f size) {
		super.setSize(size);
	}

	@Override
	public void setOrigin(final Vector2f origin) {
		super.setOrigin(origin);
	}

	@Override
	public void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
	}

	@Override
	public Alignment getChildAlign() {
		return super.getChildAlign();
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		return super.onEventInput(event);
	}

	@Override
	protected void onDraw() {
		super.onDraw();
	}

	public void render() {
		onDraw();
	}

	/** Not a hook: a public method of the same family stays. */
	public void drawNothing() {
	}

	/** A public method that implements an interface method stays public. */
	public interface Sized {
		void setSize(Vector2f size);
	}

	public static class Boxed extends Widget implements Sized {
		@Override
		public void setSize(final Vector2f size) {
			super.setSize(size);
		}
	}

	/** The other placement hooks are public too in the old ewol. */
	public static class Offsetting extends Widget {
		@Override
		public void setOffset(final Vector2f offset) {
			super.setOffset(offset);
		}
	}

	/** The hit-test is protected now: a public override goes back to protected, a call on another widget is undecided. */
	public static class Hitting extends Widget {
		@Override
		public Widget getWidgetAtPos(final Vector2f pos) {
			return super.getWidgetAtPos(pos);
		}

		public Widget under(final Widget other, final Vector2f pos) {
			return other.getWidgetAtPos(pos);
		}
	}
}
