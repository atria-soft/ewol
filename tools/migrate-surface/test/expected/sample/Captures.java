package sample;

import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Widget;

/** Methods of the user that already have the name of a new ewol method: a renamed call would reach them. */
public class Captures {
	/** A container with its own add(w) and clear(). */
	public static class Shelf extends MultiContainer {
		public void add(final Widget widget) {
			subWidgetAdd(widget);
		}

		public void clear() {
			this.subWidgetRemoveAll();
		}

		public void refill(final Widget widget, final Shelf other, final Column column) {
			this.subWidgetAdd(widget);
			other.subWidgetRemoveAll();
			column.clear();
		}
	}

	/** A container that overrides the old method: super reaches the ewol one. */
	public static class Roster extends MultiContainer {
		@Override
		public void clear() {
			super.clear();
		}

		public void empty() {
			clear();
			this.clear ();
		}
	}

	/** A widget with its own measure(): once migrated, it overrides the ewol one. */
	public static class Metered extends Widget {
		public void measure() {
		}

		public void refresh() {
			calculateMinMaxSize();
			super.measure();
		}
	}

	/** Declarations with a space before the parenthesis, and a comment with the name in it. */
	public static class Spaced extends Widget {
		@Override
		protected void measure () {
			super.measure ();
		}

		/* onChangeSize( is the next one */
		@Override
		protected void /* onChangeSize( */ onLayout () {
			super.onLayout();
		}
	}
}
