package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.WidgetList;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The keys of a list: a move is a click on the row and Enter a double click, as a subclass handles
 * them in onItemEvent; the row is scrolled into view.
 */
class WidgetListKeyboardTest {
	private static final int ROWS = 20;
	private static final int ROW_HEIGHT = 20;

	private static final class ProbeList extends WidgetList {
		final List<String> events = new ArrayList<>();
		int selected = -1;

		ProbeList() {
			setSize(new Vector2f(200, 100));
			for (int iii = 0; iii < ROWS; iii++) {
				this.listSizeY.add(ROW_HEIGHT);
			}
		}

		@Override
		protected Vector2i getMatrixSize() {
			return new Vector2i(1, ROWS);
		}

		@Override
		protected boolean onItemEvent(final EventInput event, final Vector2i pos, final Vector2f mousePosition) {
			if (event.inputId() == 1 && (event.status() == KeyStatus.pressSingle
					|| event.status() == KeyStatus.pressDouble)) {
				this.events.add(event.status() + " " + pos.y());
				if (event.status() == KeyStatus.pressSingle) {
					this.selected = pos.y();
				}
				return true;
			}
			return false;
		}

		float scrollY() {
			return this.originScrooled.y();
		}
	}

	private ProbeList list;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.list = new ProbeList();
	}

	private boolean key(final KeyKeyboard type) {
		return this.list.systemEventEntry(new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
	}

	private boolean enter(final boolean repeat) {
		return this.list.systemEventEntry(
				new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\n', repeat));
	}

	@Test
	void downAndUpClickTheNextAndPreviousRow() {
		assertTrue(key(KeyKeyboard.DOWN));
		assertEquals(0, this.list.selected);
		key(KeyKeyboard.DOWN);
		key(KeyKeyboard.DOWN);
		assertEquals(2, this.list.selected);
		key(KeyKeyboard.UP);
		assertEquals(1, this.list.selected);
		assertEquals("pressSingle 1", this.list.events.get(this.list.events.size() - 1));
	}

	@Test
	void upWithoutSelectionGoesToTheLastRow() {
		key(KeyKeyboard.UP);
		assertEquals(ROWS - 1, this.list.selected);
		key(KeyKeyboard.DOWN);
		assertEquals(ROWS - 1, this.list.selected);
	}

	@Test
	void homeEndAndPages() {
		key(KeyKeyboard.END);
		assertEquals(ROWS - 1, this.list.selected);
		key(KeyKeyboard.START);
		assertEquals(0, this.list.selected);
		key(KeyKeyboard.PAGE_DOWN);
		assertEquals(4, this.list.selected, "100 px of 20 px rows: a page is 4 rows");
		key(KeyKeyboard.PAGE_UP);
		assertEquals(0, this.list.selected);
	}

	@Test
	void enterIsADoubleClickOnTheSelectedRowButNotOnRepeat() {
		assertTrue(enter(false), "the key is used even with nothing selected");
		assertTrue(this.list.events.isEmpty());
		key(KeyKeyboard.DOWN);
		key(KeyKeyboard.DOWN);
		enter(false);
		assertEquals("pressDouble 1", this.list.events.get(this.list.events.size() - 1));
		final int count = this.list.events.size();
		enter(true);
		assertEquals(count, this.list.events.size());
	}

	@Test
	void theRowIsScrolledIntoView() {
		key(KeyKeyboard.START);
		assertEquals(0.0f, this.list.scrollY(), 0.01f);
		key(KeyKeyboard.END);
		assertEquals(ROWS * ROW_HEIGHT - 100, this.list.scrollY(), 0.01f);
		key(KeyKeyboard.START);
		assertEquals(0.0f, this.list.scrollY(), 0.01f);
		// going down by one row scrolls only when the row leaves the view
		for (int iii = 0; iii < 4; iii++) {
			key(KeyKeyboard.DOWN);
		}
		assertEquals(0.0f, this.list.scrollY(), 0.01f);
		key(KeyKeyboard.DOWN);
		assertEquals(20.0f, this.list.scrollY(), 0.01f);
	}

	@Test
	void otherKeysAreLeftToTheOthers() {
		assertFalse(key(KeyKeyboard.F1));
		assertFalse(this.list.systemEventEntry(
				new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), 'a')));
	}
}
