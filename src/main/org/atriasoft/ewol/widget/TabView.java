package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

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
 * <p>Event (the user's action only, a setter never emits): {@link #CHANGE} ({@link #onChange}), the index of the page
 * shown. Its look: the styles {@code TabView.bar} (the strip of the tabs), {@code TabView.tab} (a tab: a button style,
 * its "checked" state is the tab shown) and {@code TabView.page} (the frame of the pages).</p>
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

	private final Column main = Column.create();
	private final Row strip = Row.create();
	private final ScrollView scroller = new StripView();
	/** The strip of the tabs and the slot after them: the slot follows the tabs, then stays at the right. */
	private final Row tabsAndAfter = Row.create();
	/** The whole line of the bar: the tabs and their slot, then the slot at the far end. */
	private final Row barLine = Row.create();
	private final Box bar = new Box(this.barLine);
	private Widget afterTabs;
	private Widget barEnd;
	private final PageStack pages = new PageStack();
	private final Box frame = new Box(this.pages);
	private final List<Button> tabs = new ArrayList<>();
	/** The tab to scroll into view at the next layout, null for none. */
	private Button reveal;
	private boolean propertyTabsAtBottom;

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
	 * Add a page, with its tab at the end of the bar; the first page added shows.
	 * @param text the text of the tab: a plain text or a {@code _T{key}}
	 * @param page the page, shown when its tab is chosen
	 */
	public void addTab(final String text, final Widget page) {
		if (page == null) {
			throw new IllegalArgumentException("TabView.tab(\"" + text + "\", null): give the page the tab shows");
		}
		final Button button = Button.create(text);
		button.setStyleName(tabStyle());
		button.onClick(() -> clicked(button));
		this.tabs.add(button);
		this.strip.add(button);
		this.pages.addPage(page);
		button.setChecked(this.pages.getCurrent() == this.tabs.size() - 1);
	}

	/**
	 * Remove a page and its tab; the page shown stays shown, or the one after it when it is the one removed.
	 * @param index the index of the page
	 */
	public void removeTab(final int index) {
		checkIndex(index, "removeTab");
		final Button button = this.tabs.remove(index);
		this.strip.remove(button);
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
		return this.tabs.get(index).getText();
	}

	/**
	 * Change the text of a tab.
	 * @param index the index of the page
	 * @param text a plain text or a {@code _T{key}}
	 */
	public void setTabText(final int index, final String text) {
		checkIndex(index, "setTabText");
		this.tabs.get(index).setText(text);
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
		return this.propertyTabsAtBottom;
	}

	/**
	 * Put the bar under the pages, or back over them (the default).
	 * @param bottom true for the bar under the pages
	 */
	public void setTabsAtBottom(final boolean bottom) {
		if (this.propertyTabsAtBottom == bottom) {
			return;
		}
		this.propertyTabsAtBottom = bottom;
		this.main.clear();
		if (bottom) {
			this.main.add(this.frame, this.bar);
		} else {
			this.main.add(this.bar, this.frame);
		}
		this.bar.setStyleName(barStyle());
		for (final Button button : this.tabs) {
			button.setStyleName(tabStyle());
		}
	}

	/** The style of the bar: {@link #BAR_STYLE}, or its {@code .bottom} variant under the pages. */
	private String barStyle() {
		return this.propertyTabsAtBottom ? BAR_STYLE + BOTTOM : BAR_STYLE;
	}

	/** The style of a tab: {@link #TAB_STYLE}, or its {@code .bottom} variant under the pages. */
	private String tabStyle() {
		return this.propertyTabsAtBottom ? TAB_STYLE + BOTTOM : TAB_STYLE;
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
		if (this.afterTabs != null) {
			this.tabsAndAfter.remove(this.afterTabs);
		}
		this.afterTabs = widget;
		if (widget != null) {
			this.tabsAndAfter.add(widget);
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
		if (this.barEnd != null) {
			this.barLine.remove(this.barEnd);
		}
		this.barEnd = widget;
		if (widget != null) {
			this.barLine.add(widget);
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
	 * The strip of the tabs: as wide as its tabs at most, so that the slot after it follows the last tab; narrower
	 * when they do not fit, and it scrolls.
	 */
	private static final class StripView extends ScrollView {
		@Override
		protected void measure() {
			super.measure();
			final Widget content = getContent();
			if (content != null) {
				this.maxSize = new Vector2f(Math.max(this.minSize.x(), content.getMeasuredMinSize().x()),
						Vector2f.MAX_VALUE.y());
			}
		}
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
		}
	}

	/** Scroll a tab into the bar: now when the bar is laid out, else at its next layout. */
	private void revealTab(final Button button) {
		this.reveal = button;
		if (button.getSize().x() > 0.0f) {
			this.scroller.scrollToShow(button);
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
			this.scroller.scrollToShow(button);
		}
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
		final int target = switch (event.type()) {
			case LEFT -> nextEnabled(index, -1, false);
			case RIGHT -> nextEnabled(index, 1, false);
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
