package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * A select in a dialog: Enter on the closed select goes to the dialog's default button, the focus
 * comes back to the select when its list closes (only if the select is still there), and a list
 * does not outlive its select.
 */
class SelectFocusTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static EntrySystem key(final KeyKeyboard type, final Character character) {
		return new EntrySystem(type, KeyStatus.down, new KeySpecial(), character);
	}

	private static EntrySystem typed(final char character) {
		return key(KeyKeyboard.CHARACTER, character);
	}

	/** A window with a dialog holding a select (on the second item) and a primary button. */
	private static final class Probe {
		final Window windows = new Window() {};
		final Dialog dialog = Dialog.create();
		final Select<String> select = Select.create("Apple", "Banana", "Cherry").selectedIndex(1);
		final int[] clicked = new int[1];
		final List<Integer> signals = new ArrayList<>();

		Probe() {
			WidgetInternals.setSize(this.windows, new Vector2f(800, 600));
			this.select.onIndexChange(this.signals::add);
			this.dialog.content(this.select).primaryButton("OK", () -> this.clicked[0]++);
			this.dialog.show(this.windows);
			this.select.requestFocus();
		}

		Widget focused() {
			return this.select.getWidgetManager().focusGet();
		}

		void open() {
			WidgetInternals.systemEventEntry(this.select, typed(' '));
		}
	}

	@Test
	void enterOnTheClosedSelectPressesThePrimaryButtonOfItsDialog() {
		final Probe probe = new Probe();
		assertTrue(probe.select.isFocused());
		WidgetInternals.systemEventEntry(probe.select, typed('\r'));
		assertEquals(1, probe.clicked[0]);
		assertFalse(probe.select.isPopupOpen());
		// the primary button closed the dialog after its action
		assertEquals(0, probe.windows.getPopupCount());
	}

	@Test
	void spaceOpensTheListAndEscapeGivesTheFocusBackToTheSelect() {
		final Probe probe = new Probe();
		probe.open();
		assertTrue(probe.select.isPopupOpen());
		assertEquals(2, probe.windows.getPopupCount());
		assertTrue(probe.focused() instanceof SelectPopup, "the list has the focus: " + probe.focused());
		WidgetInternals.systemEventEntry(probe.focused(), typed((char) 0x1B));
		assertFalse(probe.select.isPopupOpen());
		assertEquals(1, probe.windows.getPopupCount());
		assertSame(probe.select, probe.focused());
		assertTrue(probe.signals.isEmpty());
		// and Enter now goes on to the dialog again
		WidgetInternals.systemEventEntry(probe.select, typed('\r'));
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void choosingAnItemGivesTheFocusBackAndSaysSoOnlyWhenTheValueChanges() {
		final Probe probe = new Probe();
		// Enter on the highlighted current value: closes, no signal
		probe.open();
		WidgetInternals.systemEventEntry(probe.focused(), typed('\n'));
		assertEquals(1, probe.windows.getPopupCount());
		assertSame(probe.select, probe.focused());
		assertTrue(probe.signals.isEmpty());
		assertEquals(1, probe.select.getSelectedIndex());
		// Down then Enter: the next item, one signal
		probe.open();
		WidgetInternals.systemEventEntry(probe.focused(), key(KeyKeyboard.DOWN, (char) 0));
		WidgetInternals.systemEventEntry(probe.focused(), typed('\n'));
		assertEquals(List.of(2), probe.signals);
		assertEquals("Cherry", probe.select.getValue());
		assertSame(probe.select, probe.focused());
	}

	@Test
	void newItemsWhileTheListIsOpenCloseItSoThatNoRankOfTheOldListIsChosen() {
		final Probe probe = new Probe();
		probe.open();
		assertTrue(probe.select.isPopupOpen());
		probe.select.setItems(List.of("Date", "Elder", "Fig"));
		assertFalse(probe.select.isPopupOpen(), "the list was a copy of the old items: it closed");
		assertEquals(1, probe.windows.getPopupCount());
		assertSame(probe.select, probe.focused(), "closed as Escape does: the focus is back on the select");
		assertTrue(probe.signals.isEmpty());
		assertEquals(-1, probe.select.getSelectedIndex(), "Banana is not in the new items");
	}

	@Test
	void anItemAddedWhileTheListIsOpenClosesItToo() {
		final Probe probe = new Probe();
		probe.open();
		probe.select.add("Date");
		assertFalse(probe.select.isPopupOpen());
		assertEquals(1, probe.windows.getPopupCount());
	}

	@Test
	void aListenerOfTheChoiceThatSetsItemsDoesNotCancelTheChoice() {
		final Probe probe = new Probe();
		probe.select.onChange(value -> probe.select.setItems(List.of("Apple", "Banana", "Cherry", "Date")));
		probe.open();
		WidgetInternals.systemEventEntry(probe.focused(), key(KeyKeyboard.DOWN, (char) 0));
		WidgetInternals.systemEventEntry(probe.focused(), typed('\n'));
		assertEquals(List.of(2), probe.signals, "the choice went through before the items changed");
		assertEquals("Cherry", probe.select.getValue());
		assertFalse(probe.select.isPopupOpen());
		assertEquals(1, probe.windows.getPopupCount());
		assertSame(probe.select, probe.focused());
	}

	@Test
	void aSelectDestroyedWhileOpenClosesItsListAndTakesNoFocus() {
		final Probe probe = new Probe();
		probe.open();
		assertEquals(2, probe.windows.getPopupCount());
		probe.select.dispose();
		assertEquals(1, probe.windows.getPopupCount());
		assertFalse(probe.select.isPopupOpen());
		assertNotSame(probe.select, probe.focused());
		// the focus went to the dialog below, as for any pop-up that leaves
		assertSame(probe.dialog, probe.focused());
	}

	@Test
	void aSelectTakenOutOfTheTreeWhileOpenIsNotGivenTheFocusBack() {
		final Probe probe = new Probe();
		probe.open();
		final Widget list = probe.focused();
		probe.dialog.content(new Label("other"));
		WidgetInternals.systemEventEntry(list, typed((char) 0x1B));
		assertEquals(1, probe.windows.getPopupCount());
		assertFalse(probe.select.isFocused());
		assertSame(probe.dialog, probe.focused());
	}
}
