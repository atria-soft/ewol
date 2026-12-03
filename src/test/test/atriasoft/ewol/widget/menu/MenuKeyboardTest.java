package test.atriasoft.ewol.widget.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Windows;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.menu.MenuPopup;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The keys of a menu: Up/Down skip the separators and the disabled items, Enter and Space activate,
 * Escape closes; in a menu bar Left/Right go to the neighbour menu.
 */
class MenuKeyboardTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);

	private final List<String> actions = new ArrayList<>();
	private Windows windows;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.actions.clear();
		this.windows = new Windows() {
		};
		Ewol.getContext().setWindows(this.windows);
		this.windows.setSize(WINDOW);
		this.windows.onChangeSize();
	}

	private MenuPopup fileMenu() {
		return MenuPopup.create().item("New", () -> this.actions.add("new")).item("Open", () -> this.actions.add("open"))
				.separator().disabledItem("Recent").item("Quit", () -> this.actions.add("quit"));
	}

	private MenuPopup editMenu() {
		return MenuPopup.create().item("Cut", () -> this.actions.add("cut")).item("Copy", () -> this.actions.add("copy"));
	}

	private static EntrySystem key(final KeyKeyboard type) {
		return new EntrySystem(type, KeyStatus.down, new KeySpecial(), null);
	}

	private static EntrySystem character(final char value, final boolean repeat) {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), value, repeat);
	}

	/** Send a key to the widget that has the focus, as the context does. */
	private static boolean send(final EntrySystem event) {
		final Widget focused = Ewol.getContext().getWidgetManager().focusGet();
		return focused != null && focused.systemEventEntry(event);
	}

	private static void layOut(final Widget popup) {
		popup.calculateMinMaxSize();
		popup.setSize(WINDOW);
		popup.onChangeSize();
	}

	@Test
	void downSkipsTheSeparatorAndTheDisabledItemAndWraps() {
		final MenuPopup popup = fileMenu();
		layOut(popup);
		assertNull(popup.getHighlightedItem());
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		assertEquals("New", popup.getHighlightedItem().getText());
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		assertEquals("Open", popup.getHighlightedItem().getText());
		// the separator and the disabled "Recent" are skipped
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		assertEquals("Quit", popup.getHighlightedItem().getText());
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		assertEquals("New", popup.getHighlightedItem().getText(), "it wraps around");
		popup.systemEventEntry(key(KeyKeyboard.UP));
		assertEquals("Quit", popup.getHighlightedItem().getText());
	}

	@Test
	void theHighlightIsDrawnAsAHover() {
		final MenuPopup popup = fileMenu();
		layOut(popup);
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		final MenuItem first = popup.getHighlightedItem();
		assertTrue(first.isHovered());
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		assertFalse(first.isHovered());
		assertTrue(popup.getHighlightedItem().isHovered());
	}

	@Test
	void upFromNothingGoesToTheLastItemAndHomeEndGoToTheEnds() {
		final MenuPopup popup = fileMenu();
		layOut(popup);
		popup.systemEventEntry(key(KeyKeyboard.UP));
		assertEquals("Quit", popup.getHighlightedItem().getText());
		popup.systemEventEntry(key(KeyKeyboard.START));
		assertEquals("New", popup.getHighlightedItem().getText());
		popup.systemEventEntry(key(KeyKeyboard.END));
		assertEquals("Quit", popup.getHighlightedItem().getText());
	}

	@Test
	void enterAndSpaceActivateTheHighlightedItem() {
		final MenuPopup popup = fileMenu();
		layOut(popup);
		// nothing highlighted: nothing happens
		popup.systemEventEntry(character('\r', false));
		assertTrue(this.actions.isEmpty());
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		popup.systemEventEntry(character('\r', false));
		assertEquals(List.of("open"), this.actions);

		final MenuPopup other = fileMenu();
		layOut(other);
		other.systemEventEntry(key(KeyKeyboard.DOWN));
		other.systemEventEntry(character(' ', false));
		assertEquals(List.of("open", "new"), this.actions);
	}

	@Test
	void aHeldEnterActivatesOnlyOnce() {
		final MenuPopup popup = fileMenu();
		layOut(popup);
		popup.systemEventEntry(key(KeyKeyboard.DOWN));
		popup.systemEventEntry(character('\r', true));
		assertTrue(this.actions.isEmpty());
	}

	@Test
	void escapeClosesTheMenu() {
		final MenuPopup popup = fileMenu();
		final int[] closed = new int[1];
		final Connection connection = popup.signalClosed.connect(() -> closed[0]++);
		layOut(popup);
		assertTrue(popup.systemEventEntry(character((char) 0x1B, false)));
		assertEquals(1, closed[0]);
		assertTrue(connection.isConnected());
	}

	@Test
	void leftAndRightDoNothingOutsideAMenuBar() {
		final MenuPopup popup = fileMenu();
		layOut(popup);
		assertFalse(popup.systemEventEntry(key(KeyKeyboard.LEFT)));
		assertFalse(popup.systemEventEntry(key(KeyKeyboard.RIGHT)));
	}

	@Test
	void leftAndRightSwitchBetweenTheMenusOfABar() {
		final MenuBar bar = MenuBar.create().menu("File", this::fileMenu).menu("Edit", this::editMenu);
		this.windows.setSubWidget(bar);
		this.windows.onChangeSize();
		final Button file = (Button) bar.getSubWidgets().get(0);
		final Button edit = (Button) bar.getSubWidgets().get(1);
		file.signalClick.emit();
		assertTrue(file.getPropertyChecked());
		assertFalse(edit.getPropertyChecked());
		// Right: the next menu, its first item highlighted
		assertTrue(send(key(KeyKeyboard.RIGHT)));
		assertFalse(file.getPropertyChecked());
		assertTrue(edit.getPropertyChecked());
		assertTrue(send(key(KeyKeyboard.DOWN)));
		assertTrue(send(character('\r', false)));
		assertEquals(List.of("copy"), this.actions, "the first item was highlighted, Down went to the second");
		// the menu closed on the activation
		assertFalse(edit.getPropertyChecked());
	}

	@Test
	void rightFromTheLastMenuWrapsToTheFirstAndLeftGoesBack() {
		final MenuBar bar = MenuBar.create().menu("File", this::fileMenu).menu("Edit", this::editMenu);
		this.windows.setSubWidget(bar);
		this.windows.onChangeSize();
		final Button file = (Button) bar.getSubWidgets().get(0);
		final Button edit = (Button) bar.getSubWidgets().get(1);
		edit.signalClick.emit();
		assertTrue(edit.getPropertyChecked());
		send(key(KeyKeyboard.RIGHT));
		assertTrue(file.getPropertyChecked());
		send(key(KeyKeyboard.LEFT));
		assertTrue(edit.getPropertyChecked());
	}
}
