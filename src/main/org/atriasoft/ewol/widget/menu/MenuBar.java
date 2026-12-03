package org.atriasoft.ewol.widget.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Windows;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Horizontal menu bar that contains labelled buttons, each opening a {@link MenuPopup} dropdown.
 *
 * <p>When a menu is open and the user hovers over another button, the open menu
 * switches to the new dropdown (walk-through behavior).</p>
 *
 * <p>Usage:</p>
 * <pre>
 * MenuBar.create()
 *     .menu("File", () -> MenuPopup.create()
 *         .item("New", "file-new", "ctrl+n", () -> newFile())
 *         .item("Open", "folder-open", "ctrl+o", () -> openFile())
 *         .separator()
 *         .item("Quit", null, "alt+F4", () -> quit())
 *     )
 *     .menu("Edit", () -> MenuPopup.create()
 *         .item("Cut", "cut", "ctrl+x", () -> cut())
 *         .item("Copy", "copy", "ctrl+c", () -> copy())
 *         .item("Paste", "paste", "ctrl+v", () -> paste())
 *     );
 * </pre>
 */
public class MenuBar extends Sizer {
	private static final Logger LOGGER = LoggerFactory.getLogger(MenuBar.class);

	// Colors: the theme's "MenuBar" style (background, border-color) and "MenuBar.button"
	// (a flat button; its "checked" state marks the button of the open menu)

	private final CompositingDrawing background = new CompositingGC();

	private MenuPopup activeMenu = null;
	private Button activeButton = null;

	private final List<MenuEntry> entries = new ArrayList<>();
	private final List<Connection> connections = new ArrayList<>();
	/** The shortcut that ran an item: its release is the bar's too (the widget that has the focus saw no press). */
	private EventShortCut shortcutDown = null;

	private static class MenuEntry {
		final String label;
		final Supplier<MenuPopup> menuFactory;
		Button button;

		MenuEntry(final String label, final Supplier<MenuPopup> menuFactory) {
			this.label = label;
			this.menuFactory = menuFactory;
		}
	}

	public MenuBar() {
		super(DisplayMode.HORIZONTAL);
		setPropertyExpand(Vector2b.TRUE_FALSE);
		setPropertyFill(Vector2b.TRUE);
		setPropertyGravity(Gravity.LEFT);
	}

	// ========================================================================
	// Factory and fluent API
	// ========================================================================

	public static MenuBar create() {
		return new MenuBar();
	}

	/**
	 * Add a menu entry to the bar.
	 * @param label the button label
	 * @param menuFactory factory creating the MenuPopup (called each time the menu opens)
	 * @return this bar for chaining
	 */
	public MenuBar menu(final String label, final Supplier<MenuPopup> menuFactory) {
		final MenuEntry entry = new MenuEntry(label, menuFactory);

		final Button btn = new Button();
		btn.setPropertyExpand(Vector2b.FALSE);
		btn.setPropertyFill(Vector2b.FALSE);
		btn.setPropertyStyle("MenuBar.button");
		// the menus are opened by the pointer and moved through with the arrows: Tab goes over the bar
		btn.setPropertyTabStop(false);

		final Label labelWidget = new Label(label);
		labelWidget.setPropertyFontSize(12);
		labelWidget.setPropertyFill(Vector2b.FALSE);
		labelWidget.setPropertyExpand(Vector2b.FALSE);
		labelWidget.setPropertyGravity(Gravity.CENTER);
		btn.setSubWidget(labelWidget);

		entry.button = btn;

		this.connections.add(btn.signalClick.connect(() -> onButtonClicked(entry)));
		// hover comes from the button's style
		this.connections.add(btn.signalEnter.connect(() -> onButtonHover(entry)));

		this.entries.add(entry);
		subWidgetAdd(btn);
		return this;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	public void onDraw() {
		this.background.draw();
		super.onDraw();
	}

	@Override
	public void onRegenerateDisplay() {
		this.background.clear();
		// Background fill
		final Style style = getStyle();
		final int state = getStyleState();
		this.background.setColor(style.color("background", state, Color.NONE));
		this.background.setPos(Vector2f.ZERO);
		this.background.rectangleWidth(new Vector2f(this.size.x(), this.size.y()));
		// Bottom border line
		this.background.setColor(style.color("border-color", state, Color.NONE));
		this.background.setPos(new Vector2f(0, 0));
		this.background.rectangleWidth(new Vector2f(this.size.x(), 1));
		this.background.flush();
		super.onRegenerateDisplay();
	}

	// ========================================================================
	// Menu logic
	// ========================================================================

	private void onButtonClicked(final MenuEntry entry) {
		if (this.activeMenu != null && this.activeButton == entry.button) {
			// Toggle: close the active menu if clicking the same button
			this.activeMenu.close();
			this.activeMenu = null;
			this.activeButton = null;
			return;
		}
		openMenu(entry);
	}

	private void onButtonHover(final MenuEntry entry) {
		// Walk-through: switch menus when hovering with one already open
		if (this.activeMenu != null && this.activeButton != entry.button) {
			this.activeMenu.close();
			openMenu(entry);
		}
	}

	/**
	 * Called by MenuPopup when the mouse moves outside the popup area.
	 * Checks if the position is over one of the menu bar buttons and
	 * triggers walk-through if so.
	 * @param pos absolute position
	 * @return true if the position is over the menu bar area
	 */
	boolean handleHoverAt(final Vector2f pos) {
		for (final MenuEntry entry : this.entries) {
			final Button btn = entry.button;
			final Vector2f btnOrigin = btn.getOrigin();
			final Vector2f btnSize = btn.getSize();
			final boolean over = pos.x() >= btnOrigin.x()
					&& pos.x() <= btnOrigin.x() + btnSize.x()
					&& pos.y() >= btnOrigin.y()
					&& pos.y() <= btnOrigin.y() + btnSize.y();
			if (over && this.activeMenu != null && this.activeButton != btn) {
				this.activeMenu.close();
				openMenu(entry);
				return true;
			}
		}
		return false;
	}

	/**
	 * Close the open menu and open the previous (or next) one of the bar, with its first item
	 * highlighted: the Left and Right keys of a menu. Nothing is done when no menu is open.
	 * @param step -1 for the previous menu, 1 for the next one (the bar wraps around)
	 */
	void moveMenu(final int step) {
		if (this.activeMenu == null || this.entries.isEmpty()) {
			return;
		}
		int index = 0;
		for (int iii = 0; iii < this.entries.size(); iii++) {
			if (this.entries.get(iii).button == this.activeButton) {
				index = iii;
			}
		}
		final int count = this.entries.size();
		final MenuEntry next = this.entries.get((index + step + count) % count);
		if (next.button == this.activeButton) {
			return;
		}
		this.activeMenu.close();
		openMenu(next);
		if (this.activeMenu != null) {
			this.activeMenu.highlightFirst();
		}
	}

	/**
	 * The shortcut shown by an item of its menus runs that item, as a click on it does, when the item may run
	 * (enabled, not disabled) and the bar is shown and enabled. Each menu is built again from its factory to look for
	 * it: the item is the one the menu would show now (an item disabled since, or added, is seen). The window offers
	 * the key once the widget that has the focus did not use it, never while a pop-up is open (an open menu runs its
	 * own items); the release of the key is taken too.
	 */
	@Override
	protected boolean onEventWindowShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (!isDown) {
			if (this.shortcutDown != null && this.shortcutDown.isKey(unicodeValue, kbMove)) {
				this.shortcutDown = null;
				return true;
			}
			return false;
		}
		for (final MenuEntry entry : new ArrayList<>(this.entries)) {
			final MenuPopup menu = entry.menuFactory.get();
			if (menu == null) {
				continue;
			}
			// a menu that runs nothing is never shown: nothing holds it
			final EventShortCut ran = menu.activateShortCut(special, unicodeValue, kbMove);
			if (ran != null) {
				this.shortcutDown = ran;
				return true;
			}
		}
		return false;
	}

	private void openMenu(final MenuEntry entry) {
		final Windows windows = getWindows();
		if (windows == null) {
			LOGGER.error("Cannot open menu: no windows available");
			return;
		}

		final MenuPopup menu = entry.menuFactory.get();
		menu.anchorBelow(entry.button);
		menu.setMenuBar(this);
		final Button btn = entry.button;
		btn.setPropertyChecked(true);
		this.connections.add(menu.signalClosed.connect(() -> {
			if (this.activeButton == btn) {
				btn.setPropertyChecked(false);
			}
			this.activeMenu = null;
			this.activeButton = null;
		}));
		menu.show(windows);
		this.activeMenu = menu;
		this.activeButton = btn;
	}
}
