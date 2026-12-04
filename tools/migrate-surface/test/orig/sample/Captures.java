package sample;

import java.util.Iterator;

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
			column.subWidgetRemoveAll();
		}
	}

	/**
	 * A container whose anonymous classes are around the calls: the one that has its own remove() captures an unqualified
	 * renamed call (Java binds remove(w) to the innermost class that has a method named remove); the one that has none does not.
	 */
	public static class Walker extends MultiContainer {
		public Iterator<Widget> iterator(final Widget widget) {
			return new Iterator<Widget>() {
				@Override
				public boolean hasNext() {
					return false;
				}

				@Override
				public Widget next() {
					subWidgetRemove(widget);
					return null;
				}

				@Override
				public void remove() {
					subWidgetRemove(widget);
				}
			};
		}

		public Runnable task(final Widget widget) {
			return new Runnable() {
				@Override
				public void run() {
					subWidgetRemove(widget);
				}
			};
		}
	}

	/** A container that overrides the old method: super reaches the ewol one. */
	public static class Roster extends MultiContainer {
		@Override
		public void subWidgetRemoveAll() {
			super.subWidgetRemoveAll();
		}

		public void empty() {
			subWidgetRemoveAll();
			this.subWidgetRemoveAll ();
		}
	}

	/** A widget with its own measure(): once migrated, it overrides the ewol one. */
	public static class Metered extends Widget {
		public void measure() {
		}

		public void refresh() {
			calculateMinMaxSize();
			super.calculateMinMaxSize();
		}
	}

	/** Declarations with a space before the parenthesis, and a comment with the name in it. */
	public static class Spaced extends Widget {
		@Override
		public void calculateMinMaxSize () {
			super.calculateMinMaxSize ();
		}

		/* onChangeSize( is the next one */
		@Override
		public void /* onChangeSize( */ onChangeSize () {
			super.onChangeSize();
		}
	}
}
