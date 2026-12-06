package guide;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;

public final class Cursors {
	/** A widget of the application whose cursor depends on where the pointer is: a crosshair left, a hand right. */
	static final class Picker extends Widget {
		Picker() {
			setMinWidth(160);
			setMinHeight(40);
		}

		@Override
		protected Cursor getCursorAt(final Vector2f pos) {
			return pos.x() < getOrigin().x() + getSize().x() * 0.5f ? Cursor.crossHair : Cursor.pointer;
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// the theme gives each widget its cursor: a hand on a button, an I-beam on a text field, the arrow on a label
		final Button open = Button.create("Open");
		final TextField name = TextField.create().placeholder("Name");
		// the code gives another one: a fluent setter, shown over the widget and its children
		final Box handle = Box.panel(Label.create("Drag me")).cursor(Cursor.move).minSize(120, 40);
		final Box help = Box.panel(Label.create("What is this?")).cursor(Cursor.help).minSize(120, 40);
		// a disabled widget shows the arrow, as it does nothing
		final Button off = Button.create("Not now").disabled(true);
		return Window.create("Cursors").size(520, 320).content(Column.of(
				Row.of(open, name, off).gap(8),
				Row.of(handle, help, new Picker()).gap(8)
		).gap(12).padding(12));
	}
}
