package org.atriasoft.ewol.widget.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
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
public class MenuBar extends LinearLayout {
	private static final Logger LOGGER = LoggerFactory.getLogger(MenuBar.class);

	// Colors: the theme's "MenuBar" style (background, border-color) and "MenuBar.button"
	// (a flat button; its "checked" state marks the button of the open menu)

	private final CompositingDrawing background = new CompositingGC();

	private MenuPopup activeMenu = null;
	private Button activeButton = null;

	private final List<MenuEntry> entries = new ArrayList<>();
	private final List<Connection> connections = new ArrayList<>();

	private static class MenuEntry {
		final String label;
		final Supplier<MenuPopup> menuFactory;
		Button button;
		/** The shortcuts seen in the builds of its menu, by their text in lower case; null before the first build. */
		Map<String, EventShortCut> knownShortcuts = null;

		MenuEntry(final String label, final Supplier<MenuPopup> menuFactory) {
			this.label = label;
			this.menuFactory = menuFactory;
		}

		/** Keep the shortcuts its menu shows now, with the ones seen before. */
		void learn(final MenuPopup menu) {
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
		setExpand(Vector2b.TRUE_FALSE);
		setFill(Vector2b.TRUE);
		setGravity(Gravity.LEFT);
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
		btn.setExpand(Vector2b.FALSE);
		btn.setFill(Vector2b.FALSE);
		btn.setStyleName("MenuBar.button");
		// the menus are opened by the pointer and moved through with the arrows: Tab goes over the bar
		btn.setTabStop(false);

		final Label labelWidget = new Label(label);
		labelWidget.setFontSize(12);
		labelWidget.setFill(Vector2b.FALSE);
		labelWidget.setExpand(Vector2b.FALSE);
		labelWidget.setGravity(Gravity.CENTER);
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
	 * (enabled, not disabled) and the bar is shown and enabled. A menu is built from its factory only for a key it is
	 * known to show (the shortcuts seen in each build of it are kept: when it opens, at the first key offered, at
	 * each run), then built again to run the item as the menu would show it now (an item disabled since is not run).
	 * An item that comes and goes (Undo) is known once seen: give it its shortcut when disabled too
	 * ({@code MenuItem.create("Undo").shortcut("ctrl+z").enabled(false)}). The window offers the press once the widget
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
			final MenuPopup menu = entry.menuFactory.get();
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
		final Window windows = getWindows();
		if (windows == null) {
			LOGGER.error("Cannot open menu: no windows available");
			return;
		}

		final MenuPopup menu = entry.menuFactory.get();
		entry.learn(menu);
		menu.anchorBelow(entry.button);
		menu.setMenuBar(this);
		final Button btn = entry.button;
		btn.setChecked(true);
		this.connections.add(menu.signalClosed.connect(() -> {
			if (this.activeButton == btn) {
				btn.setChecked(false);
			}
			this.activeMenu = null;
			this.activeButton = null;
		}));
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

	@Override
	public MenuBar border(final Dimension2f border) {
		super.border(border);
		return this;
	}

	@Override
	public MenuBar add(final Widget widget) {
		super.add(widget);
		return this;
	}

	@Override
	public MenuBar add(final Widget... widgets) {
		super.add(widgets);
		return this;
	}

	// from MultiContainer
	@Override
	public MenuBar lockExpand(final boolean x, final boolean y) {
		super.lockExpand(x, y);
		return this;
	}

	// from Widget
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
	public MenuBar expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public MenuBar expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public MenuBar expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public MenuBar fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public MenuBar fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public MenuBar fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public MenuBar expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public MenuBar expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public MenuBar expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public MenuBar gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public MenuBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MenuBar minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public MenuBar minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public MenuBar minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public MenuBar minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public MenuBar maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public MenuBar maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public MenuBar maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public MenuBar maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
