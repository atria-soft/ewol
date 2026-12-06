package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.theme.CursorNames;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;

/**
 * The mouse cursor: the theme's choice for each widget, one tile per shape (the pointer over a tile shows it), and a box
 * whose cursor depends on where the pointer is in it.
 */
final class ShowcaseCursorsPage extends ShowcasePage {
	/** The width of the band along the edges of {@link EdgeBox} where the cursor says "resize", in pixels. */
	private static final float BAND = 14;

	/** A box whose cursor is the arrow of the edge or the corner under the pointer, and a hand to move it inside. */
	private static final class EdgeBox extends Box {
		EdgeBox(final Widget content) {
			content(content);
			setStyleName("Panel");
			setMinWidth(320);
			setMinHeight(160);
		}

		@Override
		protected Cursor getCursorAt(final Vector2f pos) {
			final float left = pos.x() - getOrigin().x();
			final float bottom = pos.y() - getOrigin().y();
			final boolean west = left < BAND;
			final boolean east = left > getSize().x() - BAND;
			// the pointer's y axis goes up: the top of the box is its high y
			final boolean south = bottom < BAND;
			final boolean north = bottom > getSize().y() - BAND;
			if (north && west || south && east) {
				return Cursor.resizeNwSe;
			}
			if (north && east || south && west) {
				return Cursor.resizeNeSw;
			}
			if (west || east) {
				return Cursor.resizeColumn;
			}
			if (north || south) {
				return Cursor.resizeRow;
			}
			return Cursor.move;
		}
	}

	@Override
	String titleKey() {
		return "showcase.page.cursors";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("cursors", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		final TextField field = TextField.create().placeholder(tr("showcase.cursors.field"));
		field.minWidth(200);
		final Button disabled = Button.create(tr("showcase.cursors.disabled"));
		disabled.setDisabled(true);
		final Slider slider = Slider.create().range(0, 100).value(40);
		slider.minWidth(160);
		sections.add(section(tr("showcase.cursors.theme"),
				row(Button.create(tr("showcase.cursors.button")), CheckBox.create(tr("showcase.cursors.check")), slider),
				row(field, disabled, Label.create(tr("showcase.cursors.label")))));
		final List<Widget> tiles = new ArrayList<>();
		for (final Cursor cursor : Cursor.values()) {
			tiles.add(tile(cursor));
		}
		final int perRow = 6;
		final List<Widget> rows = new ArrayList<>();
		for (int first = 0; first < tiles.size(); first += perRow) {
			rows.add(row(tiles.subList(first, Math.min(tiles.size(), first + perRow)).toArray(new Widget[0])));
		}
		sections.add(section(tr("showcase.cursors.shapes"), rows.toArray(new Widget[0])));
		sections.add(section(tr("showcase.cursors.edges"),
				new EdgeBox(Label.create(tr("showcase.cursors.edgebox")))));
	}

	/** A tile that shows a cursor over itself: its name is the word of the style when there is one. */
	private static Widget tile(final Cursor cursor) {
		String word = cursor.name();
		for (final String name : CursorNames.names()) {
			if (CursorNames.parse(name) == cursor) {
				word = name;
				break;
			}
		}
		final Box box = Box.panel(Label.create(word)).cursor(cursor);
		box.minSize(120, 44);
		return box;
	}
}
