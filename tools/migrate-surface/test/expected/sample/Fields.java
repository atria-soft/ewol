package sample;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/** The fields of the ewol widget classes that are private now, used from subclasses. */
public class Fields {
	/** A widget author: writes and reads. */
	public static class Author extends Widget {
		public void configure(final Author other) {
			this.setFocusable(true);
			setTabStop(false);
			this.setStretch(other.propertyStretch);
			other.setStretch(true);
			this.setVisible(false);
			setVisible(true);
			this.propertyHide = !other.isVisible();
			final boolean hidden = !this.isVisible();
			final boolean shown = this.isVisible();
			if (isFocusable() && other.isVisible()) {
				requestRedraw();
			}
			final boolean value = (this.propertyStretch = true);
		}

		public void others(final Author other) {
			final boolean off = this.propertyDisabled;
			this.propertyWidth = 3;
			this.propertyGrow += 1;
			this.propertyMinWidth++;
			this.needRegenerateDisplay = true;
			final float zoomed = other.zoom;
			final Vector2f kept = this.size;
			this.minSize = new Vector2f(1, 1);
			this.origin = this.offset;
			this.maxSize = this.size;
		}

		public void identity(final Author other) {
			final boolean gone = this.isDisposed();
			final String id = this.getId();
			final EwolObject up = this.getParentObject();
			final boolean orphan = this.parent == null;
			this.name = "x";
			this.destroy = true;
			this.parent = null;
			final String shared = other.getId();
		}
	}

	/** A widget with fields of its own that have the names of the ewol ones: they are not touched. */
	public static class Hiding extends Widget {
		private String name = "mine";
		private Object parent = null;
		private boolean destroy = false;
		private final List<String> items = new ArrayList<>();
		private int zoom = 2;

		public String describe(final Hiding other) {
			this.name = "other";
			this.parent = other.parent;
			this.destroy = other.destroy;
			this.items.add(this.name + this.zoom + other.name);
			return this.name + this.parent + this.destroy + super.getUid();
		}

		public String inherited() {
			return super.getId();
		}
	}

	/** Not a widget: its fields are its own. */
	public static class Holder {
		public String name;
		public Object parent;
		public int size;
		public boolean propertyHide;

		public void change(final Holder other, final Author author) {
			this.name = other.name;
			this.parent = other.parent;
			this.size = 3;
			this.propertyHide = !other.propertyHide;
			final String n = author.getId();
		}
	}

	/** A box: its color. */
	public static class Painted extends Box {
		public void paint(final Color color) {
			this.setBackground(color);
			final Color old = this.propertyColor;
			this.setBackground(old);
		}
	}

	/** A scrolling widget: the fields of its layout state stay. */
	public static class Scrolled extends ScrollableWidget {
		public void scroll() {
			this.scrollOrigin = new Vector2f(0, 0);
			this.maxSize = this.size;
		}
	}

	/** A window: its content field is private. */
	public static class Framed extends Window {
		public Widget content() {
			return this.subWidget;
		}
	}
}
