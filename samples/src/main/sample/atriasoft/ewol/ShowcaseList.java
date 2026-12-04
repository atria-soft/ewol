package sample.atriasoft.ewol;

import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.AbstractCellList;
import org.atriasoft.ewol.widget.model.ListRole;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A {@link AbstractCellList} of one column of texts, the way an application subclasses it: the matrix, the data of a
 * cell and the selection are its own. The keys (arrows, Page up/down, Home/End, Enter) come from the base class.
 */
final class ShowcaseList extends AbstractCellList {
	private final List<String> items;
	private final IntConsumer onSelect;
	private final IntConsumer onActivate;
	private int selected = -1;

	/**
	 * @param items the text of each row
	 * @param onSelect called with the row selected by a click or an arrow
	 * @param onActivate called with the row validated by Enter or a double click
	 */
	ShowcaseList(final List<String> items, final IntConsumer onSelect, final IntConsumer onActivate) {
		this.items = items;
		this.onSelect = onSelect;
		this.onActivate = onActivate;
		setMaxClickCount(1);
	}

	@Override
	protected int getSelectedRow() {
		return this.selected;
	}

	@Override
	protected Vector2i getMatrixSize() {
		return new Vector2i(1, this.items.size());
	}

	@Override
	protected Object getData(final ListRole role, final Vector2i pos) {
		if (pos.y() < 0 || pos.y() >= this.items.size()) {
			return null;
		}
		switch (role) {
			case Text:
				return this.items.get(pos.y());
			case FgColor:
				return themeColor("text", Color.BLACK);
			case BgColor:
				if (pos.y() == this.selected) {
					return themeColor("selected", Color.GRAY);
				}
				return themeColor(pos.y() % 2 == 0 ? "background1" : "background2", Color.WHITE);
			default:
				return null;
		}
	}

	@Override
	protected boolean onItemEvent(final EventInput event, final Vector2i pos, final Vector2f mousePosition) {
		if (event.inputId() != 1 || pos.y() < 0 || pos.y() >= this.items.size()) {
			return false;
		}
		if (event.status() == KeyStatus.pressSingle) {
			this.selected = pos.y();
			this.onSelect.accept(this.selected);
			requestRedraw();
			return true;
		}
		if (event.status() == KeyStatus.pressDouble) {
			this.onActivate.accept(pos.y());
			return true;
		}
		return false;
	}
}
