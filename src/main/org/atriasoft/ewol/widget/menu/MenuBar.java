package org.atriasoft.ewol.widget.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Horizontal menu bar that contains labelled buttons, each opening a {@link Menu} dropdown.
 *
 * <p>When a menu is open and the user hovers over another button, the open menu
 * switches to the new dropdown (walk-through behavior).</p>
 *
 * <p>Usage:</p>
 * <pre>
 * MenuBar.create()
 *     .menu("File", () -> Menu.create()
 *         .item("New", "add", "ctrl+n", () -> newFile())
 *         .item("Open", "folder-open", "ctrl+o", () -> openFile())
 *         .separator()
 *         .shortcutItem("Quit", "alt+F4", () -> quit())
 *     )
 *     .menu("Edit", () -> Menu.create()
 *         .shortcutItem("Cut", "ctrl+x", () -> cut())
 *         .shortcutItem("Copy", "ctrl+c", () -> copy())
 *         .item("Paste", "paste", "ctrl+v", () -> paste())
 *     );
 * </pre>
 */
public final class MenuBar extends LinearLayout {
	private static final Logger LOGGER = LoggerFactory.getLogger(MenuBar.class);

	// Colors: the theme's "MenuBar" style (background, border-color) and "MenuBar.button"
	// (a flat button; its "checked" state marks the button of the open menu)

	private final CompositingDrawing background = new CompositingGC();

	private Menu activeMenu = null;
	private Button activeButton = null;

	private final List<MenuEntry> entries = new ArrayList<>();

	private static class MenuEntry {
		final String label;
		final Supplier<Menu> menuFactory;
		Button button;
		/** The shortcuts seen in the builds of its menu, by their text in lower case; null before the first build. */
		Map<String, EventShortCut> knownShortcuts = null;

		MenuEntry(final String label, final Supplier<Menu> menuFactory) {
			this.label = label;
			this.menuFactory = menuFactory;
		}

		/** Keep the shortcuts its menu shows now, with the ones seen before. */
		void learn(final Menu menu) {
			if (this.knownShortcuts == null) {
				this.knownShortcuts = new HashMap<>();
			}
			for (final String text : menu.shortcutTexts()) {
				final String key = text.trim().toLowerCase(Locale.ROOT);
				if (!this.knownShortcuts.containsKey(key)) {
					final EventShortCut shortcut = EventShortCut.parse(null, text);
					if (shortcut != null) {
						this.knownShortcuts.put(key, shortcut);
					}
				}
			}
		}

		/** Whether its menu was seen showing this key. */
		boolean knows(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
			for (final EventShortCut shortcut : this.knownShortcuts.values()) {
				if (shortcut.matches(special, unicodeValue, kbMove)) {
					return true;
				}
			}
			return false;
		}
	}

	public MenuBar() {
		super(DisplayMode.HORIZONTAL);
		setAlign(Alignment.LEFT);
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
	 * @param menuFactory factory creating the Menu (called each time the menu opens)
	 * @return this bar for chaining
	 */
	public MenuBar menu(final String label, final Supplier<Menu> menuFactory) {
		final MenuEntry entry = new MenuEntry(label, menuFactory);

		final Button btn = new Button();
		btn.setStyleName("MenuBar.button");
		// the menus are opened by the pointer and moved through with the arrows: Tab goes over the bar
		btn.setTabStop(false);

		final Label labelWidget = new Label(label);
		labelWidget.setFontSize(12);
		labelWidget.setAlign(Alignment.CENTER);
		btn.setContent(labelWidget);

		entry.button = btn;

		btn.onClick(() -> onButtonClicked(entry));
		// hover comes from the button's style
		btn.onHoverEnter(() -> onButtonHover(entry));

		this.entries.add(entry);
		add(btn);
		return this;
	}

	/**
	 * Take a widget out of the bar; a menu button taken out leaves the bar for good: the arrows and the shortcuts skip
	 * its menu ({@link #menu(String, Supplier)} adds one).
	 * @param widget the child; a widget that is not one does nothing
	 */
	@Override
	public void remove(final Widget widget) {
		super.remove(widget);
		syncEntries();
	}

	/** Take every widget out of the bar, its menus with them. */
	@Override
	public void clear() {
		super.clear();
		syncEntries();
	}

	@Override
	public void replace(final Widget oldWidget, final Widget newWidget) {
		super.replace(oldWidget, newWidget);
		syncEntries();
	}

	/** The menus follow their buttons: the ones left out of the list leave the bar, the others take its order. */
	@Override
	public void setChildren(final List<Widget> listData) {
		super.setChildren(listData);
		syncEntries();
	}

	/** A menu button destroyed, or added to another container, leaves the bar with its menu. */
	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		super.requestDestroyFromChild(child);
		syncEntries();
	}

	/**
	 * Keep the menus whose button is still in the bar, in the order of the buttons; the menu open closes when its
	 * button left.
	 */
	private void syncEntries() {
		final List<Widget> children = getChildren();
		final List<MenuEntry> kept = new ArrayList<>();
		for (final Widget child : children) {
			for (final MenuEntry entry : this.entries) {
				if (entry.button == child) {
					kept.add(entry);
					break;
				}
			}
		}
		this.entries.clear();
		this.entries.addAll(kept);
		if (this.activeMenu != null && !children.contains(this.activeButton)) {
			this.activeMenu.close();
		}
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onDraw() {
		this.background.draw();
		super.onDraw();
	}

	@Override
	protected void onRegenerateDisplay() {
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
	 * Called by Menu when the mouse moves outside the popup area.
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
	 * (enabled, not disabled) and the bar is shown and enabled. A menu is built from its factory only for a key it is
	 * known to show (the shortcuts seen in each build of it are kept: when it opens, at the first key offered, at
	 * each run), then built again to run the item as the menu would show it now (an item disabled since is not run).
	 * An item that comes and goes (Undo) is known once seen: give it its shortcut when disabled too
	 * ({@code MenuItem.create("Undo").shortcut("ctrl+z").disabled(true)}). The window offers the press once the widget
	 * that has the focus did not use it, never while a pop-up is open (an open menu runs its own items); the context
	 * takes the repeats and the release of the key.
	 */
	@Override
	protected boolean onEventWindowShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (!isDown) {
			return false;
		}
		for (final MenuEntry entry : new ArrayList<>(this.entries)) {
			if (entry.knownShortcuts != null && !entry.knows(special, unicodeValue, kbMove)) {
				continue;
			}
			// never built yet (its shortcuts are learnt), or a key it shows: the menu as it is now
			final Menu menu = entry.menuFactory.get();
			if (menu == null) {
				continue;
			}
			entry.learn(menu);
			// a menu that runs nothing is never shown: nothing holds it
			if (menu.activateShortCut(special, unicodeValue, kbMove) != null) {
				return true;
			}
		}
		return false;
	}

	private void openMenu(final MenuEntry entry) {
		final Window windows = getWindow();
		if (windows == null) {
			LOGGER.error("Cannot open menu: no windows available");
			return;
		}

		final Menu menu = entry.menuFactory.get();
		entry.learn(menu);
		menu.anchorBelow(entry.button);
		menu.setMenuBar(this);
		final Button btn = entry.button;
		btn.setChecked(true);
		menu.onClose((final CloseResult result) -> {
			if (this.activeButton == btn) {
				btn.setChecked(false);
			}
			this.activeMenu = null;
			this.activeButton = null;
		});
		menu.show(windows);
		this.activeMenu = menu;
		this.activeButton = btn;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from LinearLayout
	@Override
	public MenuBar gap(final float gap) {
		super.gap(gap);
		return this;
	}

	@Override
	public MenuBar padding(final float padding) {
		super.padding(padding);
		return this;
	}

	// from MultiContainer
	@Override
	public MenuBar add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}

	@Override
	public MenuBar insert(final int index, final Widget widget) {
		super.insert(index, widget);
		return this;
	}

	// from Widget
	@Override
	public MenuBar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MenuBar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MenuBar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public MenuBar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MenuBar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MenuBar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public MenuBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MenuBar grow() {
		super.grow();
		return this;
	}

	@Override
	public MenuBar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MenuBar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MenuBar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MenuBar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MenuBar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MenuBar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MenuBar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MenuBar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MenuBar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MenuBar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MenuBar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MenuBar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MenuBar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MenuBar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MenuBar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MenuBar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public MenuBar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MenuBar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MenuBar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MenuBar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public MenuBar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
