package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * Pages under a bar of tabs, one page shown at a time: the settings of an application, the panels of an editor.
 *
 * <pre>{@code
 * final TabView tabs = TabView.create()
 *         .tab("_T{settings.general}", generalPage)
 *         .tab("_T{settings.audio}", audioPage)
 *         .onChange(index -> settings.setLastTab(index));
 * tabs.select(1);                     // from the code: no CHANGE
 * }</pre>
 *
 * <p>A tab's text is a plain text or a {@code _T{key}}, which follows the language as a {@link Label} does. A click on
 * a tab shows its page. The bar is one tab stop (the tab of the page shown): Left and Right go to the tab before and
 * after it, Home and End to the first and the last, and show its page; Ctrl+Tab and Ctrl+Shift+Tab show the next and
 * the previous page from anywhere inside the view (a view inside another takes them first). A disabled tab
 * ({@link #setTabDisabled(int, boolean)}) is skipped.</p>
 *
 * <p>Too many tabs for the width: the bar scrolls sideways, with no scroll bar (the wheel with Shift, or a sideways
 * wheel); the tab shown, or the one the keyboard reaches, is scrolled into view. The bar is at the top, or at the bottom
 * ({@link #setTabsAtBottom(boolean)}). The view keeps the size of its largest page whichever page shows.</p>
 *
 * <p>Two slots of the bar hold widgets of the application: {@link #setAfterTabs(Widget)} right after the last tab (a
 * "+" that adds a page: it follows the last tab while the tabs fit, then stays at the right end of the strip while the
 * tabs scroll), and {@link #setBarEnd(Widget)} at the far right of the bar (a menu, a gear). They are tab stops of their
 * own, after the tab of the bar.</p>
 *
 * <p>The bar can also stand at the left or at the right ({@link #tabsAt(TabPlacement)}): a column of tabs, the text
 * aligned to the start, as wide as its widest tab between the theme keys {@code side-min-width} and
 * {@code side-max-width} of {@code TabView.bar} (a longer text is cut with an ellipsis and shown whole in a tooltip).
 * The strip scrolls with the wheel, with no bar. Up and Down replace Left and Right on such a bar. The slot
 * {@code afterTabs} goes under the last tab and {@code barEnd} at the foot of the bar.</p>
 *
 * <p>A tab can have an icon ({@link #tab(String, String, Widget)}), or an icon alone, its text being then the tooltip
 * ({@link #iconTab(String, String, Widget)}). A tab can be closable ({@link #setTabClosable(int, boolean)},
 * {@link #closableTabs(boolean)}): a cross shows on the tab shown and on the tab under the pointer; the click on the
 * cross, a middle click on the tab and the Delete key on the bar emit {@link #CLOSE} ({@link #onClose}), the index of
 * the tab. The view never removes the tab itself: the application calls {@link #removeTab(int)}.</p>
 *
 * <p>Events (the user's action only, a setter never emits): {@link #CHANGE} ({@link #onChange}), the index of the page
 * shown, and {@link #CLOSE}. Its look: the styles {@code TabView.bar} (the strip of the tabs), {@code TabView.tab} (a
 * tab: a button style, its "checked" state is the tab shown, keys {@code gap}, {@code icon-size}, {@code close-size}),
 * {@code TabView.close} (the cross) and {@code TabView.page} (the frame of the pages); the variants {@code .bottom},
 * {@code .left} and {@code .right} of the first, second and last are used for the bar on that side.</p>
 */
public final class TabView extends CompoundWidget {
	/** The user showed another page (a click on its tab, the arrows, Ctrl+Tab; never a setter): its index. */
	public static final WidgetEvent<Integer> CHANGE = WidgetEvent.of(TabView.class, "CHANGE");
	/** The style of the strip that holds the tabs. */
	public static final String BAR_STYLE = "TabView.bar";
	/** The style of a tab (a button style: its "checked" state is the tab of the page shown). */
	public static final String TAB_STYLE = "TabView.tab";
	/**
	 * The suffix of the styles of the bar and of the tabs under the pages ({@code TabView.bar.bottom},
	 * {@code TabView.tab.bottom}): they inherit the styles above and turn their lines over.
	 */
	public static final String BOTTOM = ".bottom";
	/** The style of the frame around the pages. */
	public static final String PAGE_STYLE = "TabView.page";

	/** The user asked to close a tab (its cross, a middle click on it, Delete): its index. The view closes nothing. */
	public static final WidgetEvent<Integer> CLOSE = WidgetEvent.of(TabView.class, "CLOSE");
	/** The suffix of the styles of the bar and of the tabs at the left of the pages ({@code TabView.bar.left}...). */
	public static final String LEFT = ".left";
	/** The suffix of the styles of the bar and of the tabs at the right of the pages ({@code TabView.bar.right}...). */
	public static final String RIGHT = ".right";
	/** The style of the close cross of a tab (an icon: it takes the text color of its tab). */
	public static final String CLOSE_STYLE = "TabView.close";

	private static final char DELETE = 0x7F;
	private static final float DEFAULT_SIDE_MIN_WIDTH = 80.0f;
	private static final float DEFAULT_SIDE_MAX_WIDTH = 220.0f;
	private static final float DEFAULT_ICON_SIZE = 16.0f;
	private static final float DEFAULT_CLOSE_SIZE = 14.0f;
	private static final float DEFAULT_GAP = 6.0f;
	private static final String CLOSE_ICON = "close";
	private static final String ELLIPSIS = "…";

	private final Column main = Column.create();
	/** The layout of a bar at the left or at the right: the bar and the pages side by side. */
	private final Row sideMain = Row.create();
	private final Row strip = Row.create();
	/** The column of the tabs of a side bar. */
	private final Column sideStrip = Column.create();
	private final StripView scroller = new StripView(false);
	private final StripView sideScroller = new StripView(true);
	/** The strip of the tabs and the slot after them: the slot follows the tabs, then stays at the right. */
	private final Row tabsAndAfter = Row.create();
	private final Column sideTabsAndAfter = Column.create();
	/** The whole line of the bar: the tabs and their slot, then the slot at the far end. */
	private final Row barLine = Row.create();
	private final Column sideLine = Column.create();
	private final Box bar = new Box(this.barLine);
	private Widget afterTabs;
	private Widget barEnd;
	private final PageStack pages = new PageStack();
	private final Box frame = new Box(this.pages);
	private final List<Button> tabs = new ArrayList<>();
	/** What each tab holds, in the order of {@link #tabs}. */
	private final List<Tab> items = new ArrayList<>();
	/** The tab to scroll into view at the next layout, null for none. */
	private Button reveal;
	/** A tab was removed under a resting pointer: the hover is computed again at the next layout. */
	private boolean hoverStale = false;
	private TabPlacement placement = TabPlacement.TOP;
	private boolean closableTabs;
	/** Measures the text of a tab of a side bar (never shown). */
	private final Label probe = new Probe();

	/**
	 * An empty tab view: add its pages with {@link #tab(String, Widget)}.
	 */
	public TabView() {
		this.scroller.setShowHorizontal(false);
		this.scroller.setShowVertical(false);
		// the strip takes the width of its tabs, no more, while they fit: what follows it comes right after them
		this.scroller.grow();
		this.scroller.stretch();
		this.scroller.setContent(this.strip);
		this.tabsAndAfter.grow();
		this.tabsAndAfter.stretch();
		this.tabsAndAfter.add(this.scroller);
		this.barLine.stretch();
		this.barLine.add(this.tabsAndAfter);
		this.sideScroller.setShowHorizontal(false);
		this.sideScroller.setShowVertical(false);
		this.sideScroller.grow();
		this.sideScroller.stretch();
		this.sideScroller.setContent(this.sideStrip);
		this.sideTabsAndAfter.grow();
		this.sideTabsAndAfter.stretch();
		this.sideTabsAndAfter.add(this.sideScroller);
		this.sideLine.stretch();
		this.sideLine.add(this.sideTabsAndAfter);
		this.bar.setStyleName(BAR_STYLE);
		this.bar.stretch();
		this.frame.setStyleName(PAGE_STYLE);
		this.frame.grow();
		this.frame.stretch();
		this.main.add(this.bar, this.frame);
		setPart(this.main);
		// a focus left in a page that goes (from the code too) goes to the tab of the page shown
		this.pages.setFocusHeir(index -> index >= 0 && index < this.tabs.size() ? this.tabs.get(index) : null);
		this.propertyStretch = true;
	}

	/**
	 * Create an empty tab view.
	 * @return a new TabView
	 */
	public static TabView create() {
		return new TabView();
	}

	// ========================================================================
	// Pages
	// ========================================================================

	/**
	 * Add a page, with its tab at the end of the bar; the first page added shows.
	 * @param text the text of the tab: a plain text or a {@code _T{key}}
	 * @param page the page, shown when its tab is chosen
	 * @return this view for chaining
	 */
	public TabView tab(final String text, final Widget page) {
		addTab(text, page);
		return this;
	}

	/**
	 * Add a page, with its tab at the end of the bar: an icon before the text.
	 * @param text the text of the tab: a plain text or a {@code _T{key}}
	 * @param icon the name of the icon (as {@link Icon#create(String)} takes it), null for none
	 * @param page the page, shown when its tab is chosen
	 * @return this view for chaining
	 */
	public TabView tab(final String text, final String icon, final Widget page) {
		addTab(text, icon, page);
		return this;
	}

	/**
	 * Add a page, with its tab at the end of the bar: a tab with an icon alone. The text is the tooltip of the tab and
	 * stays what {@link #getTabText(int)} gives.
	 * @param icon the name of the icon (as {@link Icon#create(String)} takes it)
	 * @param text the text of the tab (its tooltip): a plain text or a {@code _T{key}}
	 * @param page the page, shown when its tab is chosen
	 * @return this view for chaining
	 */
	public TabView iconTab(final String icon, final String text, final Widget page) {
		addIconTab(icon, text, page);
		return this;
	}

	/**
	 * Add a page, with its tab at the end of the bar; the first page added shows.
	 * @param text the text of the tab: a plain text or a {@code _T{key}}
	 * @param page the page, shown when its tab is chosen
	 */
	public void addTab(final String text, final Widget page) {
		addTab(text, null, page);
	}

	/**
	 * Add a page, with its tab at the end of the bar: an icon before the text.
	 * @param text the text of the tab: a plain text or a {@code _T{key}}
	 * @param icon the name of the icon, null for none
	 * @param page the page, shown when its tab is chosen
	 */
	public void addTab(final String text, final String icon, final Widget page) {
		addTab(text, icon, false, page);
	}

	/**
	 * Add a page, with its tab at the end of the bar: an icon alone, the text is its tooltip.
	 * @param icon the name of the icon
	 * @param text the text of the tab (its tooltip)
	 * @param page the page, shown when its tab is chosen
	 */
	public void addIconTab(final String icon, final String text, final Widget page) {
		if (icon == null) {
			throw new IllegalArgumentException("TabView.iconTab(null, \"" + text + "\", ...): give the icon of the tab");
		}
		addTab(text, icon, true, page);
	}

	private void addTab(final String text, final String icon, final boolean iconOnly, final Widget page) {
		if (page == null) {
			throw new IllegalArgumentException("TabView.tab(\"" + text + "\", null): give the page the tab shows");
		}
		final Button button = Button.create(text);
		button.setStyleName(tabStyle());
		button.stretch();
		final Tab tab = new Tab(button, text == null ? "" : text);
		tab.iconName = icon;
		tab.iconOnly = iconOnly && icon != null;
		tab.closable = this.closableTabs;
		button.onClick(() -> clicked(button));
		button.onHoverEnter(() -> {
			tab.hover = true;
			updateCross(tab);
		});
		button.onHoverLeave(() -> {
			tab.hover = false;
			updateCross(tab);
		});
		this.tabs.add(button);
		this.items.add(tab);
		activeStrip().add(button);
		this.pages.addPage(page);
		rebuild(tab);
		button.setChecked(this.pages.getCurrent() == this.tabs.size() - 1);
		updateCross(tab);
	}

	/**
	 * Remove a page and its tab; the page shown stays shown, or the one after it when it is the one removed.
	 * @param index the index of the page
	 */
	public void removeTab(final int index) {
		checkIndex(index, "removeTab");
		// a pointer that rests on the bar: the tab that slides under it must be hovered once the bar is laid out again
		this.hoverStale = this.bar.isHovered();
		final Button button = this.tabs.remove(index);
		this.items.remove(index);
		activeStrip().remove(button);
		this.pages.removePage(index);
		updateChecked();
	}

	/**
	 * @return the number of pages
	 */
	public int getTabCount() {
		return this.tabs.size();
	}

	/**
	 * @param index the index of a page
	 * @return the text of its tab, as given (a {@code _T{key}} stays one)
	 */
	public String getTabText(final int index) {
		checkIndex(index, "getTabText");
		return this.items.get(index).text;
	}

	/**
	 * Change the text of a tab.
	 * @param index the index of the page
	 * @param text a plain text or a {@code _T{key}}
	 */
	public void setTabText(final int index, final String text) {
		checkIndex(index, "setTabText");
		final Tab tab = this.items.get(index);
		tab.text = text == null ? "" : text;
		rebuild(tab);
		requestLayout();
	}

	/**
	 * @param index the index of a page
	 * @return the name of the icon of its tab, null when it has none
	 */
	public String getTabIcon(final int index) {
		checkIndex(index, "getTabIcon");
		return this.items.get(index).iconName;
	}

	/**
	 * Change the icon of a tab. A tab made by {@link #iconTab(String, String, Widget)} stays an icon alone.
	 * @param index the index of the page
	 * @param icon the name of the icon, null for none (the tab then shows its text)
	 */
	public void setTabIcon(final int index, final String icon) {
		checkIndex(index, "setTabIcon");
		final Tab tab = this.items.get(index);
		tab.iconName = icon;
		if (icon == null) {
			tab.iconOnly = false;
		}
		rebuild(tab);
		requestLayout();
	}

	/**
	 * @param index the index of a page
	 * @return true when its tab has a close cross
	 */
	public boolean isTabClosable(final int index) {
		checkIndex(index, "isTabClosable");
		return this.items.get(index).closable;
	}

	/**
	 * Give a tab a close cross, or take it away. The cross shows on the tab chosen and on the tab under the pointer; a
	 * click on it, a middle click on the tab and Delete (the bar has the focus) emit {@link #CLOSE}. The view never
	 * removes the tab itself: the application calls {@link #removeTab(int)}.
	 * @param index the index of the page
	 * @param closable true for a cross
	 */
	public void setTabClosable(final int index, final boolean closable) {
		checkIndex(index, "setTabClosable");
		final Tab tab = this.items.get(index);
		if (tab.closable == closable) {
			return;
		}
		tab.closable = closable;
		rebuild(tab);
		requestLayout();
	}

	/**
	 * Fluent form of {@link #setTabClosable(int, boolean)}.
	 * @param index the index of the page
	 * @param closable true for a cross
	 * @return this view for chaining
	 */
	public TabView tabClosable(final int index, final boolean closable) {
		setTabClosable(index, closable);
		return this;
	}

	/**
	 * @return true when the tabs added from now on get a close cross
	 */
	public boolean isClosableTabs() {
		return this.closableTabs;
	}

	/**
	 * The tabs added after this call get a close cross (false by default); the tabs already there keep theirs.
	 * @param closable true for a cross on each tab added from now on
	 */
	public void setClosableTabs(final boolean closable) {
		this.closableTabs = closable;
	}

	/**
	 * Fluent form of {@link #setClosableTabs(boolean)}: put it before the tabs it concerns.
	 * @param closable true for a cross on each tab added from now on
	 * @return this view for chaining
	 */
	public TabView closableTabs(final boolean closable) {
		setClosableTabs(closable);
		return this;
	}

	/**
	 * Listen to the user asking to close a tab (its cross, a middle click, Delete on the bar). The view closes nothing: the
	 * listener calls {@link #removeTab(int)} when it agrees.
	 * @param listener receives the index of the tab; null removes the listener
	 * @return this view for chaining
	 */
	public TabView onClose(final IntConsumer listener) {
		subscribe(CLOSE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	/**
	 * @param index the index of a page
	 * @return true when its tab is disabled
	 */
	public boolean isTabDisabled(final int index) {
		checkIndex(index, "isTabDisabled");
		return this.tabs.get(index).isDisabled();
	}

	/**
	 * Disable a tab, or enable it again: a disabled tab takes no click and the keys skip it; its page may still be
	 * shown from the code ({@link #setSelectedIndex(int)}).
	 * @param index the index of the page
	 * @param disabled true to disable it
	 */
	public void setTabDisabled(final int index, final boolean disabled) {
		checkIndex(index, "setTabDisabled");
		this.tabs.get(index).setDisabled(disabled);
		updateCross(this.items.get(index));
	}

	/**
	 * Fluent form of {@link #setTabDisabled(int, boolean)}.
	 * @param index the index of the page
	 * @param disabled true to disable it
	 * @return this view for chaining
	 */
	public TabView tabDisabled(final int index, final boolean disabled) {
		setTabDisabled(index, disabled);
		return this;
	}

	// ========================================================================
	// Selection
	// ========================================================================

	/**
	 * @return the index of the page shown, -1 when the view has none
	 */
	public int getSelectedIndex() {
		return this.pages.getCurrent();
	}

	/**
	 * Show a page, from the code ({@link #CHANGE} is not emitted).
	 * @param index the index of the page
	 */
	public void setSelectedIndex(final int index) {
		checkIndex(index, "setSelectedIndex");
		showPage(index);
	}

	/**
	 * Show a page, from the code ({@link #CHANGE} is not emitted).
	 * @param index the index of the page
	 * @return this view for chaining
	 */
	public TabView select(final int index) {
		setSelectedIndex(index);
		return this;
	}

	/**
	 * @return true when the bar is under the pages
	 */
	public boolean isTabsAtBottom() {
		return this.placement == TabPlacement.BOTTOM;
	}

	/**
	 * Put the bar under the pages, or back over them (the default): the bottom or the top of {@link #setTabPlacement}.
	 * @param bottom true for the bar under the pages
	 */
	public void setTabsAtBottom(final boolean bottom) {
		setTabPlacement(bottom ? TabPlacement.BOTTOM : TabPlacement.TOP);
	}

	/**
	 * @return the side of the pages where the bar stands
	 */
	public TabPlacement getTabPlacement() {
		return this.placement;
	}

	/**
	 * Put the bar over, under, at the left or at the right of the pages. At a side the tabs are a column: their text
	 * starts at the start, the bar is as wide as its widest tab (between the keys {@code side-min-width} and
	 * {@code side-max-width} of its style, a longer text is cut with an ellipsis and the tab gets a tooltip with the
	 * whole text), it scrolls up and down with the wheel, and Up, Down, Home and End move along it.
	 * @param placement the side
	 */
	public void setTabPlacement(final TabPlacement placement) {
		if (placement == null) {
			throw new IllegalArgumentException("TabView.setTabPlacement(null): give TOP, BOTTOM, LEFT or RIGHT");
		}
		if (this.placement == placement) {
			return;
		}
		final boolean wasSide = this.placement.isSide();
		final boolean side = placement.isSide();
		this.placement = placement;
		if (wasSide != side) {
			moveBarContent(side);
		}
		this.main.clear();
		this.sideMain.clear();
		final Widget first = placement == TabPlacement.TOP || placement == TabPlacement.LEFT ? this.bar : this.frame;
		final Widget second = first == this.bar ? this.frame : this.bar;
		if (side) {
			this.sideMain.add(first, second);
			setPart(this.sideMain);
		} else {
			this.main.add(first, second);
			setPart(this.main);
		}
		this.bar.setStyleName(barStyle());
		this.frame.setStyleName(pageStyle());
		for (final Tab tab : this.items) {
			tab.button.setStyleName(tabStyle());
			tab.button.stretch();
			styleLabel(tab);
		}
		requestLayout();
		final int current = this.pages.getCurrent();
		if (current >= 0) {
			revealTab(this.tabs.get(current));
		}
	}

	/** The tabs, the two slots and the bar go from the row of a top or bottom bar to the column of a side bar, or back. */
	private void moveBarContent(final boolean side) {
		final Widget after = this.afterTabs;
		final Widget end = this.barEnd;
		final Row fromStrip = this.strip;
		final Column toStrip = this.sideStrip;
		for (final Button button : this.tabs) {
			if (side) {
				fromStrip.remove(button);
			} else {
				toStrip.remove(button);
			}
		}
		if (after != null) {
			if (side) {
				this.tabsAndAfter.remove(after);
			} else {
				this.sideTabsAndAfter.remove(after);
			}
		}
		if (end != null) {
			if (side) {
				this.barLine.remove(end);
			} else {
				this.sideLine.remove(end);
			}
		}
		for (final Button button : this.tabs) {
			if (side) {
				toStrip.add(button);
			} else {
				fromStrip.add(button);
			}
		}
		if (after != null) {
			if (side) {
				this.sideTabsAndAfter.add(after);
			} else {
				this.tabsAndAfter.add(after);
			}
		}
		if (end != null) {
			if (side) {
				this.sideLine.add(end);
			} else {
				this.barLine.add(end);
			}
		}
		this.bar.setContent(side ? this.sideLine : this.barLine);
	}

	/** The container of the tabs of the bar now. */
	private LinearLayout activeStrip() {
		return this.placement.isSide() ? this.sideStrip : this.strip;
	}

	/** The scroll view of the tabs of the bar now. */
	private StripView activeScroller() {
		return this.placement.isSide() ? this.sideScroller : this.scroller;
	}

	/** The style of the bar: {@link #BAR_STYLE}, or its variant under, at the left or at the right of the pages. */
	private String barStyle() {
		return BAR_STYLE + suffix();
	}

	/** The style of a tab: {@link #TAB_STYLE}, or its variant under, at the left or at the right of the pages. */
	private String tabStyle() {
		return TAB_STYLE + suffix();
	}

	/** The style of the frame of the pages: the plain one over and under them, its variant at the sides. */
	private String pageStyle() {
		return this.placement.isSide() ? PAGE_STYLE + suffix() : PAGE_STYLE;
	}

	private String suffix() {
		return switch (this.placement) {
			case BOTTOM -> BOTTOM;
			case LEFT -> LEFT;
			case RIGHT -> RIGHT;
			default -> "";
		};
	}

	/**
	 * Fluent form of {@link #setTabPlacement(TabPlacement)}.
	 * @param placement the side
	 * @return this view for chaining
	 */
	public TabView tabsAt(final TabPlacement placement) {
		setTabPlacement(placement);
		return this;
	}

	/**
	 * Fluent form of {@link #setTabsAtBottom(boolean)}.
	 * @param bottom true for the bar under the pages
	 * @return this view for chaining
	 */
	public TabView tabsAtBottom(final boolean bottom) {
		setTabsAtBottom(bottom);
		return this;
	}

	/**
	 * Listen to the user showing another page.
	 * @param listener receives the index of the page shown; null removes the listener
	 * @return this view for chaining
	 */
	public TabView onChange(final IntConsumer listener) {
		subscribe(CHANGE, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// ========================================================================
	// Slots of the bar
	// ========================================================================

	/**
	 * @return the widget right after the last tab, null when there is none
	 */
	public Widget getAfterTabs() {
		return this.afterTabs;
	}

	/**
	 * Put a widget right after the last tab (a "+" that adds a page): it follows the last tab while the tabs fit, then
	 * stays at the right end of the strip while the tabs scroll under it. A tab stop of its own after the tab of the
	 * bar, when it is one (a button).
	 * @param widget the widget, null to empty the slot
	 */
	public void setAfterTabs(final Widget widget) {
		final LinearLayout holder = this.placement.isSide() ? this.sideTabsAndAfter : this.tabsAndAfter;
		if (this.afterTabs != null) {
			holder.remove(this.afterTabs);
		}
		this.afterTabs = widget;
		if (widget != null) {
			holder.add(widget);
		}
	}

	/**
	 * Fluent form of {@link #setAfterTabs(Widget)}.
	 * @param widget the widget, null to empty the slot
	 * @return this view for chaining
	 */
	public TabView afterTabs(final Widget widget) {
		setAfterTabs(widget);
		return this;
	}

	/**
	 * @return the widget at the far end of the bar, null when there is none
	 */
	public Widget getBarEnd() {
		return this.barEnd;
	}

	/**
	 * Put a widget at the far right of the bar (a gear, a menu): it stays there whatever the tabs. A tab stop of its
	 * own after the tab of the bar and the slot after the tabs, when it is one (a button).
	 * @param widget the widget, null to empty the slot
	 */
	public void setBarEnd(final Widget widget) {
		final LinearLayout holder = this.placement.isSide() ? this.sideLine : this.barLine;
		if (this.barEnd != null) {
			holder.remove(this.barEnd);
		}
		this.barEnd = widget;
		if (widget != null) {
			holder.add(widget);
		}
	}

	/**
	 * Fluent form of {@link #setBarEnd(Widget)}.
	 * @param widget the widget, null to empty the slot
	 * @return this view for chaining
	 */
	public TabView barEnd(final Widget widget) {
		setBarEnd(widget);
		return this;
	}

	// ========================================================================
	// Inside
	// ========================================================================

	/**
	 * A label that only measures texts: changing its text must not ask the window for a layout, or measuring the
	 * tabs of a side bar would ask for another layout at every one.
	 */
	private static final class Probe extends Label {
		Probe() {
			super("");
		}

		@Override
		public void requestLayout() {
			// nothing is shown: nobody has to lay out
		}

		@Override
		public void requestRedraw() {
			// nothing is shown: nobody has to redraw
		}
	}

	/**
	 * The strip of the tabs: as wide as its tabs at most, so that the slot after it follows the last tab; narrower
	 * when they do not fit, and it scrolls.
	 */
	private static final class StripView extends ScrollView {
		private final boolean vertical;
		/** The width of a vertical strip: the view fixes it (the widest tab, clamped). */
		private float fixedWidth;

		StripView(final boolean vertical) {
			this.vertical = vertical;
		}

		void setFixedWidth(final float width) {
			this.fixedWidth = width;
		}

		@Override
		protected void measure() {
			super.measure();
			final Widget content = getContent();
			if (content == null) {
				return;
			}
			if (this.vertical) {
				// as tall as its tabs at most, so that the slot under it follows the last tab; as wide as the bar is
				this.minSize = new Vector2f(this.fixedWidth, this.minSize.y());
				this.maxSize = new Vector2f(this.fixedWidth, Math.max(this.minSize.y(), content.getMeasuredMinSize().y()));
			} else {
				this.maxSize = new Vector2f(Math.max(this.minSize.x(), content.getMeasuredMinSize().x()),
						Vector2f.MAX_VALUE.y());
			}
		}
	}

	/** What a tab holds: its button, and the widgets of the button when it has an icon or a cross. */
	private static final class Tab {
		final Button button;
		/** The text as given (a {@code _T{key}} stays one). */
		String text;
		String iconName;
		/** The tab shows its icon alone, its text is its tooltip. */
		boolean iconOnly;
		boolean closable;
		/** The pointer is over the tab. */
		boolean hover;
		/** The label shows a text cut with an ellipsis (a side bar too narrow for it). */
		boolean cut;
		/** The text the label shows while it is cut. */
		String cutText;
		Label label;
		Icon icon;
		Icon cross;
		Row row;
		/** The cross is drawn (the tab is chosen or hovered), not just there to keep its room. */
		boolean crossShown;
		float iconSize = -1.0f;
		float crossSize = -1.0f;

		Tab(final Button button, final String text) {
			this.button = button;
			this.text = text;
		}
	}

	/** Build again what a tab shows: its label alone, or an icon, a label and a cross in a row. */
	private void rebuild(final Tab tab) {
		tab.cut = false;
		tab.cutText = null;
		tab.iconSize = -1.0f;
		tab.crossSize = -1.0f;
		if (tab.iconName == null && !tab.closable) {
			// the plain tab: the label of the button, as a Button gives it
			tab.row = null;
			tab.icon = null;
			tab.cross = null;
			if (tab.button.getContent() instanceof final Label existing) {
				existing.setText(tab.text);
			} else {
				tab.button.setText(tab.text);
			}
			tab.label = (Label) tab.button.getContent();
			// the size of the text is the font-size of the style of the tab, inherited by its label
			tab.label.setFontSize(0.0f);
		} else {
			final Row row = Row.create();
			tab.row = row;
			tab.icon = null;
			tab.label = null;
			tab.cross = null;
			if (tab.iconName != null) {
				tab.icon = Icon.create(tab.iconName).secondaryTint(Color.NONE);
				tab.icon.setAlign(Alignment.CENTER);
				row.add(tab.icon);
			}
			if (!tab.iconOnly) {
				tab.label = new Label(tab.text);
				tab.label.setGrow(1.0f);
				row.add(tab.label);
			}
			if (tab.closable) {
				tab.cross = Icon.create(CLOSE_ICON).secondaryTint(Color.NONE);
				tab.cross.setStyleName(CLOSE_STYLE);
				tab.cross.setAlign(Alignment.CENTER);
				tab.cross.setTooltip("_T{ewol.tabview.close}");
				row.add(tab.cross);
			}
			tab.button.setContent(row);
		}
		styleLabel(tab);
		tab.button.setTooltip(tab.iconOnly ? tab.text : null);
		updateCross(tab);
	}

	/** The text of a tab starts at the start on a side bar, and is centered on the other bars. */
	private void styleLabel(final Tab tab) {
		if (tab.label != null) {
			tab.label.setAlign(this.placement.isSide() ? Alignment.LEFT : Alignment.CENTER);
		}
	}

	/** The cross of a tab shows on the tab chosen and on the tab under the pointer, and keeps its room otherwise. */
	private void updateCross(final Tab tab) {
		if (tab.cross == null) {
			return;
		}
		final boolean show = !tab.button.isDisabled() && (tab.button.isChecked() || tab.hover);
		tab.cross.setTint(show ? null : Color.NONE);
		// a tint cannot hide an icon (its alpha is ignored): a hidden cross draws no icon, and keeps its minimum size
		tab.cross.setIcon(show ? CLOSE_ICON : "");
		tab.crossShown = show;
	}

	/** The sizes of the icon and of the cross of a tab: keys of the style of the tab, read again after a theme switch. */
	private void applyTabMetrics(final Tab tab) {
		if (tab.row == null) {
			return;
		}
		final Style style = tab.button.getStyle();
		final float gap = style.number("gap", StyleState.NORMAL, DEFAULT_GAP);
		tab.row.setGap(gap);
		final float iconSize = style.number("icon-size", StyleState.NORMAL, DEFAULT_ICON_SIZE);
		if (tab.icon != null && iconSize != tab.iconSize) {
			tab.iconSize = iconSize;
			tab.icon.setIconSize(iconSize);
			tab.icon.minSize(iconSize, iconSize);
		}
		final float closeSize = style.number("close-size", StyleState.NORMAL, DEFAULT_CLOSE_SIZE);
		if (tab.cross != null && closeSize != tab.crossSize) {
			tab.crossSize = closeSize;
			tab.cross.setIconSize(closeSize);
			tab.cross.minSize(closeSize, closeSize);
		}
	}

	/**
	 * The width of a side bar: its widest tab, between {@code side-min-width} and {@code side-max-width}. A text that
	 * does not fit is cut with an ellipsis, and the tab gets the whole text as its tooltip.
	 */
	private void fitSideTabs() {
		final Style style = this.bar.getStyle();
		final float minWidth = style.number("side-min-width", StyleState.NORMAL, DEFAULT_SIDE_MIN_WIDTH);
		final float maxWidth = Math.max(minWidth, style.number("side-max-width", StyleState.NORMAL, DEFAULT_SIDE_MAX_WIDTH));
		final int count = this.items.size();
		final float[] chrome = new float[count];
		final float[] full = new float[count];
		final String[] shown = new String[count];
		float widest = 0.0f;
		for (int iii = 0; iii < count; iii++) {
			final Tab tab = this.items.get(iii);
			LayoutPass.measure(tab.button);
			if (tab.label == null) {
				chrome[iii] = tab.button.getMeasuredMinSize().x();
			} else {
				chrome[iii] = tab.button.getMeasuredMinSize().x() - tab.label.getMeasuredMinSize().x();
				this.probe.setFontSize(tab.label.getEffectiveFontSize());
				this.probe.setText(tab.text);
				shown[iii] = this.probe.getDisplayedText();
				full[iii] = textWidth(shown[iii]);
			}
			widest = Math.max(widest, chrome[iii] + full[iii]);
		}
		final float width = Math.min(maxWidth, Math.max(minWidth, widest));
		this.sideScroller.setFixedWidth(width);
		for (int iii = 0; iii < count; iii++) {
			final Tab tab = this.items.get(iii);
			if (tab.label == null) {
				continue;
			}
			final float available = width - chrome[iii];
			if (full[iii] <= available) {
				if (tab.cut) {
					tab.cut = false;
					tab.cutText = null;
					tab.label.setText(tab.text);
					tab.button.setTooltip(null);
				}
				continue;
			}
			final String cutText = cutToWidth(shown[iii], available);
			if (!tab.cut || !cutText.equals(tab.cutText)) {
				tab.cut = true;
				tab.cutText = cutText;
				tab.label.setText(cutText);
			}
			tab.button.setTooltip(tab.text);
		}
	}

	/** The bar moved to the top or the bottom: a text cut for a side bar is whole again, with the tooltip it had. */
	private void uncutTabs() {
		for (final Tab tab : this.items) {
			if (tab.cut) {
				tab.cut = false;
				tab.cutText = null;
				if (tab.label != null) {
					tab.label.setText(tab.text);
				}
				tab.button.setTooltip(tab.iconOnly ? tab.text : null);
			}
		}
	}

	private float textWidth(final String text) {
		this.probe.setText(text);
		this.probe.measure();
		return this.probe.getMeasuredMinSize().x();
	}

	/** The longest start of a text that fits a width once the ellipsis follows it. */
	private String cutToWidth(final String text, final float width) {
		int low = 0;
		int high = text.length();
		while (low < high) {
			final int middle = (low + high + 1) / 2;
			if (textWidth(text.substring(0, middle).stripTrailing() + ELLIPSIS) <= width) {
				low = middle;
			} else {
				high = middle - 1;
			}
		}
		return text.substring(0, low).stripTrailing() + ELLIPSIS;
	}

	@Override
	protected void measure() {
		for (final Tab tab : this.items) {
			applyTabMetrics(tab);
		}
		if (this.placement.isSide()) {
			fitSideTabs();
		} else {
			uncutTabs();
		}
		super.measure();
	}

	private void checkIndex(final int index, final String call) {
		if (index < 0 || index >= this.tabs.size()) {
			throw new IndexOutOfBoundsException("TabView." + call + "(" + index + "): the view has " + this.tabs.size()
					+ " page(s), give an index from 0");
		}
	}

	private void clicked(final Button button) {
		final int index = this.tabs.indexOf(button);
		if (index < 0) {
			return;
		}
		chooseByUser(index, false);
	}

	/** The user chose a page: show it, give the focus to its tab when asked, emit CHANGE when it is another page. */
	private void chooseByUser(final int index, final boolean focusTab) {
		final boolean other = index != this.pages.getCurrent();
		final Widget focused = getWidgetManager().focusGet();
		final boolean focusInPage = other && focused != null && this.pages.getCurrent() >= 0
				&& isInside(focused, this.pages.page(this.pages.getCurrent()));
		showPage(index);
		if (focusTab || focusInPage) {
			// the focus was in the page that left: it goes to the tab of the new one
			this.tabs.get(index).requestFocus(FocusCause.KEYBOARD);
		}
		if (other) {
			emit(CHANGE, index);
		}
	}

	private void showPage(final int index) {
		if (index != this.pages.getCurrent()) {
			this.pages.show(index);
		}
		updateChecked();
		revealTab(this.tabs.get(index));
	}

	private void updateChecked() {
		final int current = this.pages.getCurrent();
		for (int iii = 0; iii < this.tabs.size(); iii++) {
			this.tabs.get(iii).setChecked(iii == current);
			updateCross(this.items.get(iii));
		}
	}

	/** Scroll a tab into the bar: now when the bar is laid out, else at its next layout. */
	private void revealTab(final Button button) {
		this.reveal = button;
		if (button.getSize().x() > 0.0f) {
			activeScroller().scrollToShow(button);
		}
		requestLayout();
	}

	private static boolean isInside(final Widget widget, final Widget ancestor) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it == ancestor) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		final Button button = this.reveal;
		if (button != null) {
			this.reveal = null;
			activeScroller().scrollToShow(button);
		}
		if (this.hoverStale) {
			this.hoverStale = false;
			// the listeners of HOVER_ENTER and the hover sound run in the next frame, not from the layout
			Ewol.runLater(this::refreshHover);
		}
	}

	/**
	 * A tab went away under a pointer that rests: what is under the pointer now (the window finds it, from its root, as
	 * for a move: the strip clips its tabs, an overlay or the page may be there instead) is hovered, the others are not.
	 */
	private void refreshHover() {
		if (isDisposed()) {
			return;
		}
		final WidgetManager manager = getWidgetManager();
		Window window = findOwnWindow();
		if (window == null) {
			window = getWindow();
		}
		if (manager != null) {
			manager.hoverRefreshUnderPointer(window);
		}
	}

	/** The cross of a tab under the pointer, null when the pointer is on none (or the cross is hidden). */
	private Tab crossAt(final InputSystem event) {
		final Widget dest = event.dest();
		if (dest == null) {
			return null;
		}
		for (final Tab tab : this.items) {
			if (tab.cross == null || !tab.crossShown) {
				continue;
			}
			if (dest == tab.cross || (dest == tab.button && isOver(tab.cross, event.event().pos()))) {
				return tab;
			}
		}
		return null;
	}

	private static boolean isOver(final Widget widget, final Vector2f pos) {
		final Vector2f origin = widget.getOrigin();
		final Vector2f size = widget.getSize();
		return pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
	}

	/** The closable tab a widget is in (the tab, or what it holds), null when there is none. */
	private Tab closableTabOf(final Widget widget) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			final int index = this.tabs.indexOf(it);
			if (index >= 0) {
				final Tab tab = this.items.get(index);
				return tab.closable && !tab.button.isDisabled() ? tab : null;
			}
		}
		return null;
	}

	/**
	 * A parent sees a pointer event before its children (Widget.systemEventInput): the cross of a tab takes its click
	 * (the tab is not chosen), and a middle click on a closable tab closes it.
	 */
	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (input.type() == KeyType.mouse && !isDisabled() && !this.items.isEmpty()) {
			final KeyStatus status = input.status();
			if (input.inputId() == 1) {
				final Tab tab = crossAt(event);
				if (tab != null) {
					if (status == KeyStatus.pressSingle) {
						emit(CLOSE, this.items.indexOf(tab));
					}
					if (status == KeyStatus.down || status == KeyStatus.up || status == KeyStatus.pressSingle) {
						return true;
					}
				}
			} else if (input.inputId() == 2 && status == KeyStatus.pressSingle) {
				final Tab tab = closableTabOf(event.dest());
				if (tab != null) {
					emit(CLOSE, this.items.indexOf(tab));
					return true;
				}
			}
		}
		return super.systemEventInput(event);
	}

	/**
	 * The bar is one tab stop: the tab that has the focus, else the tab of the page shown, else the first one Tab can
	 * reach. The stops of the page shown stay stops.
	 */
	@Override
	protected void collectTabStops(final List<Widget> out) {
		final List<Widget> inside = new ArrayList<>();
		super.collectTabStops(inside);
		Widget chosen = getWidgetManager().focusGet();
		if (!this.tabs.contains(chosen) || !inside.contains(chosen)) {
			chosen = null;
			final int current = this.pages.getCurrent();
			if (current >= 0 && inside.contains(this.tabs.get(current))) {
				chosen = this.tabs.get(current);
			}
		}
		for (final Widget stop : inside) {
			if (chosen == null && this.tabs.contains(stop)) {
				chosen = stop;
			}
			if (stop == chosen || !this.tabs.contains(stop)) {
				out.add(stop);
			}
		}
	}

	/**
	 * Left, Right, Home and End while a tab has the focus; Ctrl+Tab and Ctrl+Shift+Tab while the focus is anywhere in
	 * the view (and in no view inside it).
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down || this.tabs.isEmpty()) {
			return super.onEventEntry(event);
		}
		final Widget focused = getWidgetManager().focusGet();
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean otherModifier = special != null && (special.getAlt() || special.getAltGr() || special.getMeta());
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == '\t' && ctrl
				&& !otherModifier) {
			if (focused == null || nearestTabView(focused) != this) {
				return super.onEventEntry(event);
			}
			final int step = special.getShift() ? -1 : 1;
			final int next = nextEnabled(this.pages.getCurrent(), step, true);
			if (next >= 0) {
				final boolean focusInBar = this.tabs.contains(focused);
				chooseByUser(next, focusInBar);
			}
			return true;
		}
		final int index = this.tabs.indexOf(focused);
		if (index < 0 || ctrl || otherModifier) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == DELETE) {
			if (this.items.get(index).closable && !this.tabs.get(index).isDisabled()) {
				if (!event.repeat()) {
					emit(CLOSE, index);
				}
				return true;
			}
			return super.onEventEntry(event);
		}
		final boolean side = this.placement.isSide();
		final int target = switch (event.type()) {
			case LEFT -> side ? -2 : nextEnabled(index, -1, false);
			case RIGHT -> side ? -2 : nextEnabled(index, 1, false);
			case UP -> side ? nextEnabled(index, -1, false) : -2;
			case DOWN -> side ? nextEnabled(index, 1, false) : -2;
			case START -> nextEnabled(-1, 1, false);
			case END -> nextEnabled(this.tabs.size(), -1, false);
			default -> -2;
		};
		if (target == -2) {
			return super.onEventEntry(event);
		}
		if (target >= 0) {
			chooseByUser(target, true);
		}
		return true;
	}

	/** The nearest tab view holding a widget, from the widget up. */
	private static TabView nearestTabView(final Widget widget) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it instanceof final TabView view) {
				return view;
			}
		}
		return null;
	}

	/**
	 * The next tab that takes the keys (enabled and shown) from an index, by a step; around the bar when it wraps.
	 * @return its index, -1 when there is none
	 */
	private int nextEnabled(final int from, final int step, final boolean wrap) {
		final int size = this.tabs.size();
		int index = from;
		for (int iii = 0; iii < size; iii++) {
			index += step;
			if (wrap) {
				index = Math.floorMod(index, size);
			} else if (index < 0 || index >= size) {
				return -1;
			}
			final Button button = this.tabs.get(index);
			if (!button.isDisabled() && button.isVisible()) {
				return index;
			}
		}
		return -1;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public TabView onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public TabView onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public TabView id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public TabView tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public TabView tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public TabView shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public TabView visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public TabView grow() {
		super.grow();
		return this;
	}

	@Override
	public TabView grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public TabView stretch() {
		super.stretch();
		return this;
	}

	@Override
	public TabView stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public TabView align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public TabView minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public TabView minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public TabView minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public TabView maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public TabView maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public TabView maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public TabView width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public TabView height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public TabView widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public TabView heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public TabView clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public TabView clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public TabView focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public TabView tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public TabView style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public TabView disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public TabView cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
