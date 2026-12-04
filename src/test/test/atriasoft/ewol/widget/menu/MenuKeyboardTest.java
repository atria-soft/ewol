package test.atriasoft.ewol.widget.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The keys of a menu: Up/Down skip the separators and the disabled items, Enter and Space activate,
 * Escape closes; in a menu bar Left/Right go to the neighbour menu.
 */
class MenuKeyboardTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);

	private final List<String> actions = new ArrayList<>();
	private Window windows;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.actions.clear();
		this.windows = new Window() {
		};
		EwolTestContext.setCurrentWindow(this.windows);
		WidgetInternals.setSize(this.windows, WINDOW);
		WidgetInternals.onLayout(this.windows);
	}

	private Menu fileMenu() {
		return Menu.create().item("New", () -> this.actions.add("new")).item("Open", () -> this.actions.add("open"))
				.separator().disabledItem("Recent").item("Quit", () -> this.actions.add("quit"));
	}

	private Menu editMenu() {
		return Menu.create().item("Cut", () -> this.actions.add("cut")).item("Copy", () -> this.actions.add("copy"));
	}

	private static EntrySystem key(final KeyKeyboard type) {
		return new EntrySystem(type, KeyStatus.down, new KeySpecial(), null);
	}

	private static EntrySystem character(final char value, final boolean repeat) {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), value, repeat);
	}

	/** Send a key to the widget that has the focus, as the context does. */
	private static boolean send(final EntrySystem event) {
		final Widget focused = Ewol.getContext().getFocusedWidget();
		return focused != null && WidgetInternals.systemEventEntry(focused, event);
	}

	private static void layOut(final Widget popup) {
		WidgetInternals.measure(popup);
		WidgetInternals.setSize(popup, WINDOW);
		WidgetInternals.onLayout(popup);
	}

	@Test
	void downSkipsTheSeparatorAndTheDisabledItemAndWraps() {
		final Menu popup = fileMenu();
		layOut(popup);
		assertNull(popup.getHighlightedItem());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		assertEquals("New", popup.getHighlightedItem().getText());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		assertEquals("Open", popup.getHighlightedItem().getText());
		// the separator and the disabled "Recent" are skipped
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		assertEquals("Quit", popup.getHighlightedItem().getText());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		assertEquals("New", popup.getHighlightedItem().getText(), "it wraps around");
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.UP));
		assertEquals("Quit", popup.getHighlightedItem().getText());
	}

	@Test
	void theHighlightIsDrawnAsAHover() {
		final Menu popup = fileMenu();
		layOut(popup);
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		final MenuItem first = popup.getHighlightedItem();
		assertTrue(first.isHovered());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		assertFalse(first.isHovered());
		assertTrue(popup.getHighlightedItem().isHovered());
	}

	@Test
	void upFromNothingGoesToTheLastItemAndHomeEndGoToTheEnds() {
		final Menu popup = fileMenu();
		layOut(popup);
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.UP));
		assertEquals("Quit", popup.getHighlightedItem().getText());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.START));
		assertEquals("New", popup.getHighlightedItem().getText());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.END));
		assertEquals("Quit", popup.getHighlightedItem().getText());
	}

	@Test
	void enterAndSpaceActivateTheHighlightedItem() {
		final Menu popup = fileMenu();
		layOut(popup);
		// nothing highlighted: nothing happens
		WidgetInternals.systemEventEntry(popup, character('\r', false));
		assertTrue(this.actions.isEmpty());
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		WidgetInternals.systemEventEntry(popup, character('\r', false));
		assertEquals(List.of("open"), this.actions);

		final Menu other = fileMenu();
		layOut(other);
		WidgetInternals.systemEventEntry(other, key(KeyKeyboard.DOWN));
		WidgetInternals.systemEventEntry(other, character(' ', false));
		assertEquals(List.of("open", "new"), this.actions);
	}

	@Test
	void aHeldEnterActivatesOnlyOnce() {
		final Menu popup = fileMenu();
		layOut(popup);
		WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.DOWN));
		WidgetInternals.systemEventEntry(popup, character('\r', true));
		assertTrue(this.actions.isEmpty());
	}

	@Test
	void escapeClosesTheMenu() {
		final Menu popup = fileMenu();
		final int[] closed = new int[1];
		popup.onClose(result -> closed[0]++);
		popup.show(this.windows);
		layOut(popup);
		assertTrue(WidgetInternals.systemEventEntry(popup, character((char) 0x1B, false)));
		assertEquals(1, closed[0]);
		assertFalse(popup.isShowing());
	}

	@Test
	void leftAndRightDoNothingOutsideAMenuBar() {
		final Menu popup = fileMenu();
		layOut(popup);
		assertFalse(WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.LEFT)));
		assertFalse(WidgetInternals.systemEventEntry(popup, key(KeyKeyboard.RIGHT)));
	}

	@Test
	void leftAndRightSwitchBetweenTheMenusOfABar() {
		final MenuBar bar = MenuBar.create().menu("File", this::fileMenu).menu("Edit", this::editMenu);
		this.windows.setSubWidget(bar);
		WidgetInternals.onLayout(this.windows);
		final Button file = (Button) bar.getChildren().get(0);
		final Button edit = (Button) bar.getChildren().get(1);
		UserInput.click(file);
		assertTrue(file.isChecked());
		assertFalse(edit.isChecked());
		// Right: the next menu, its first item highlighted
		assertTrue(send(key(KeyKeyboard.RIGHT)));
		assertFalse(file.isChecked());
		assertTrue(edit.isChecked());
		assertTrue(send(key(KeyKeyboard.DOWN)));
		assertTrue(send(character('\r', false)));
		assertEquals(List.of("copy"), this.actions, "the first item was highlighted, Down went to the second");
		// the menu closed on the activation
		assertFalse(edit.isChecked());
	}

	@Test
	void rightFromTheLastMenuWrapsToTheFirstAndLeftGoesBack() {
		final MenuBar bar = MenuBar.create().menu("File", this::fileMenu).menu("Edit", this::editMenu);
		this.windows.setSubWidget(bar);
		WidgetInternals.onLayout(this.windows);
		final Button file = (Button) bar.getChildren().get(0);
		final Button edit = (Button) bar.getChildren().get(1);
		UserInput.click(edit);
		assertTrue(edit.isChecked());
		send(key(KeyKeyboard.RIGHT));
		assertTrue(file.isChecked());
		send(key(KeyKeyboard.LEFT));
		assertTrue(edit.isChecked());
	}
}
