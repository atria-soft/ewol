/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The navigation panel of an application, beside its page: a header, groups of items that scroll, a footer.
 * <pre>{@code
 * final Sidebar sidebar = new Sidebar().header(Label.create("My app"))
 *         .add(SidebarGroup.create("Platform").add(
 *                 SidebarItem.create("home", "Home").key("home"),
 *                 SidebarItem.create("folder", "Projects").badge(3)))
 *         .content(page)
 *         .active("home");
 * sidebar.onSelect(key -> show(key));
 * final Button toggle = sidebar.trigger();            // the button that collapses it
 * }</pre>
 *
 * <p>Items ({@link SidebarItem}) have an icon, a label, a count, an action shown on hover and sub-items. The active
 * one is highlighted ({@link #setActive(String)}). {@link #onSelect(Consumer)} fires when the user
 * chooses an item (pointer, Enter or Space); {@link #setActive(String)} and the other setters emit nothing.</p>
 *
 * <p>The sidebar collapses to a rail of icons (the labels hide, a tooltip names each item): with the
 * {@link #trigger() trigger} button and with Ctrl+B ({@link #setCollapseShortcut(String)} changes the keys, null
 * turns them off). It follows the motion setting: the {@code slide-animation} of the {@code Sidebar} style, instant
 * when the animations are off. Its width can be dragged from its inner edge ({@link #setResizable(boolean)}), between
 * {@link #setMinWidth(float)} and {@link #setMaxWidth(float)}; {@link #onResize} reports the user's drag.</p>
 *
 * <p>Under {@link #setBreakpoint(float) a breakpoint} width (the {@code breakpoint} of the style) the sidebar turns
 * into a {@link Drawer} over the page, opened by the same trigger and Ctrl+B, and comes back when the window is wide
 * again.</p>
 *
 * <p>Keyboard: Tab enters the items (one tab stop for the whole list), Up and Down move between the visible items,
 * Home and End go to the first and the last, Right unfolds an item with sub-items (then goes into them), Left folds
 * it (or goes back to its parent), Enter and Space choose.</p>
 *
 * <p>Looks ({@link SidebarVariant}): {@code PLAIN} (a flat panel with a border), {@code FLOATING} (rounded, with a
 * margin and a shadow), {@code INSET} (the page in a rounded card). Side: left or right.</p>
 */
public final class Sidebar extends CompoundWidget {
	/** The user chose an item: the value is its key. */
	public static final WidgetEvent<String> SELECT = WidgetEvent.of(Sidebar.class, "SELECT");
	/** The user collapsed (true) or expanded (false) the sidebar. */
	public static final WidgetEvent<Boolean> COLLAPSE = WidgetEvent.of(Sidebar.class, "COLLAPSE");
	/** The user dragged the edge: the value is the new width, in logical pixels. */
	public static final WidgetEvent<Float> RESIZE = WidgetEvent.of(Sidebar.class, "RESIZE");
	/** The default keys that collapse the sidebar. */
	public static final String DEFAULT_COLLAPSE_SHORTCUT = "ctrl+b";
	private static final float DEFAULT_WIDTH = 256.0f;
	private static final float DEFAULT_RAIL_WIDTH = 56.0f;
	private static final float DEFAULT_MIN_WIDTH = 160.0f;
	private static final float DEFAULT_MAX_WIDTH = 480.0f;
	private static final float DEFAULT_BREAKPOINT = 720.0f;
	/** The width of the grip of the edge, in logical pixels. */
	private static final float GRIP = 6.0f;

	private final DrawerLayout layout;
	private final Box frame;
	private final Box headerHolder;
	private final Box footerHolder;
	private final LinearLayout groupsColumn;
	private final ScrollView scroll;
	private final Box contentHolder;
	private final Drawer narrowDrawer;
	private final Tween collapseTween;
	private final List<SidebarGroup> groups = new ArrayList<>();
	private final List<Button> triggers = new ArrayList<>();
	private SidebarVariant variant = SidebarVariant.PLAIN;
	private DrawerSide side = DrawerSide.LEFT;
	private boolean collapsed = false;
	private boolean rail = false;
	private boolean narrow = false;
	private boolean resizable = true;
	private boolean dragging = false;
	private float width = -1.0f;
	private float minWidth = -1.0f;
	private float maxWidth = -1.0f;
	private float breakpoint = -1.0f;
	private EventShortCut collapseShortcut = EventShortCut.parse(null, DEFAULT_COLLAPSE_SHORTCUT);
	private String collapseKeys = DEFAULT_COLLAPSE_SHORTCUT;
	private SidebarItem active = null;
	private SidebarItem roving = null;

	/** An empty sidebar, expanded, plain, on the left. */
	public Sidebar() {
		this.propertyStretch = true;
		this.layout = new DrawerLayout(new DrawerLayout.Metrics() {
			@Override
			public DrawerSide side() {
				return Sidebar.this.side;
			}

			@Override
			public float length(final float whole) {
				return panelLengthPx(whole);
			}
		});
		setPart(this.layout);
		this.headerHolder = new Box();
		this.headerHolder.setStyleName("Sidebar.header");
		this.headerHolder.setVisible(false);
		this.footerHolder = new Box();
		this.footerHolder.setStyleName("Sidebar.footer");
		this.footerHolder.setVisible(false);
		this.groupsColumn = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		this.groupsColumn.setStretch(true);
		this.scroll = ScrollView.create().content(this.groupsColumn).showHorizontal(false);
		this.scroll.setGrow(1.0f);
		this.scroll.setStretch(true);
		final LinearLayout column = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		column.setStretch(true);
		column.add(this.headerHolder, this.scroll, this.footerHolder);
		this.frame = new Box(column) {
			/** In the narrow mode the frame is in a pop-up, which the window shortcuts do not reach: the frame serves the key. */
			@Override
			protected boolean onEventShortCut(
					final KeySpecial special,
					final Character unicodeValue,
					final KeyKeyboard kbMove,
					final boolean isDown) {
				if (narrowKey(special, unicodeValue, kbMove, isDown)) {
					return true;
				}
				return super.onEventShortCut(special, unicodeValue, kbMove, isDown);
			}
		};
		this.frame.setStretch(true);
		this.contentHolder = new Box();
		this.contentHolder.setStretch(true);
		this.contentHolder.setGrow(1.0f);
		this.layout.setContentWidget(this.contentHolder);
		this.layout.showPanel(this.frame);
		this.narrowDrawer = new Drawer();
		this.narrowDrawer.setMode(DrawerMode.OVER);
		this.narrowDrawer.setShowCloseButton(false);
		this.narrowDrawer.onClose(this::refreshTriggers);
		this.narrowDrawer.setKeyHook(this::narrowKey);
		this.collapseTween = new Tween(this, 1.0f, this::collapseStep);
		applyVariant();
	}

	// ========================================================================
	// Content: header, groups, footer, page
	// ========================================================================

	/**
	 * Add groups of items.
	 * @param newGroups the groups
	 * @return this sidebar
	 */
	public Sidebar add(final SidebarGroup... newGroups) {
		for (final SidebarGroup group : newGroups) {
			this.groups.add(group);
			this.groupsColumn.add(group);
			group.bind(this);
			group.setRail(this.rail);
		}
		contentChanged();
		return this;
	}

	/**
	 * Add items without a group (a group without label holds them).
	 * @param items the items
	 * @return this sidebar
	 */
	public Sidebar add(final SidebarItem... items) {
		final SidebarGroup group = new SidebarGroup();
		group.add(items);
		return add(group);
	}

	/** @return the groups */
	public List<SidebarGroup> getGroups() {
		return Collections.unmodifiableList(this.groups);
	}

	/**
	 * Find an item by its key (or label), in the sub-items too.
	 * @param key the key
	 * @return the item, null when none
	 */
	public SidebarItem findItem(final String key) {
		if (key == null) {
			return null;
		}
		for (final SidebarItem item : allItems()) {
			if (key.equals(item.getKey())) {
				return item;
			}
		}
		return null;
	}

	/** @return what is above the groups, null when none */
	public Widget getHeader() {
		return this.headerHolder.getContent();
	}

	/**
	 * Give the header (a title, a switcher).
	 * @param header the widget (null for none)
	 */
	public void setHeader(final Widget header) {
		fill(this.headerHolder, header);
	}

	/** @return what is under the groups, null when none */
	public Widget getFooter() {
		return this.footerHolder.getContent();
	}

	/**
	 * Give the footer (the account, a settings button).
	 * @param footer the widget (null for none)
	 */
	public void setFooter(final Widget footer) {
		fill(this.footerHolder, footer);
	}

	private void fill(final Box holder, final Widget widget) {
		if (widget == null) {
			holder.clearContent();
		} else {
			holder.setContent(widget);
		}
		refreshHolders();
	}

	/** The header and the footer are the application's widgets: they are wider than a rail, so the rail hides them. */
	private void refreshHolders() {
		this.headerHolder.setVisible(!this.rail && this.headerHolder.getContent() != null);
		this.footerHolder.setVisible(!this.rail && this.footerHolder.getContent() != null);
	}

	/** @return the page beside the sidebar */
	public Widget getContent() {
		return this.contentHolder.getContent();
	}

	/**
	 * Give the page beside the sidebar.
	 * @param content the widget (null for none)
	 */
	public void setContent(final Widget content) {
		if (content == null) {
			this.contentHolder.clearContent();
		} else {
			this.contentHolder.setContent(content);
		}
	}

	// ========================================================================
	// Active item
	// ========================================================================

	/** @return the key of the active item, null when none */
	public String getActive() {
		return this.active == null ? null : this.active.getKey();
	}

	/**
	 * Highlight an item from the program: it emits nothing ({@link #onSelect} is the user's). The folders above it
	 * unfold.
	 * @param key the key of the item (null or unknown: none is active)
	 */
	public void setActive(final String key) {
		setActiveItem(findItem(key));
	}

	private void setActiveItem(final SidebarItem item) {
		this.active = item;
		refreshMarks();
		if (item != null) {
			for (SidebarItem up = item.getParentItem(); up != null; up = up.getParentItem()) {
				up.setExpanded(true);
			}
			if (this.roving == null || !visibleRows().contains(this.roving)) {
				setRoving(item);
			}
		}
		contentChanged();
	}

	/** The active item shows its mark; in the rail a folder that holds it shows the mark too (its sub-items are hidden). */
	private void refreshMarks() {
		for (final SidebarItem item : allItems()) {
			item.setActiveMark(item == this.active || this.rail && this.active != null && item.holds(this.active));
		}
	}

	/** A folder of the rail was chosen: the sidebar expands and the folder opens (the user asked, so it emits). */
	void expandByUser(final SidebarItem folder) {
		if (!this.narrow && this.collapsed) {
			changeCollapsed(false);
			emit(COLLAPSE, false);
		}
		folder.setExpanded(true);
	}

	void selectByUser(final SidebarItem item) {
		setActiveItem(item);
		if (this.narrow) {
			this.narrowDrawer.setOpen(false);
			refreshTriggers();
		}
		emit(SELECT, item.getKey());
	}

	// ========================================================================
	// Keyboard: one tab stop, arrows
	// ========================================================================

	private List<SidebarItem> allItems() {
		final List<SidebarItem> out = new ArrayList<>();
		for (final SidebarGroup group : this.groups) {
			for (final SidebarItem item : group.getItems()) {
				collectAll(item, out);
			}
		}
		return out;
	}

	private static void collectAll(final SidebarItem item, final List<SidebarItem> out) {
		out.add(item);
		for (final SidebarItem sub : item.getSubItems()) {
			collectAll(sub, out);
		}
	}

	private List<SidebarItem> visibleRows() {
		final List<SidebarItem> out = new ArrayList<>();
		for (final SidebarGroup group : this.groups) {
			for (final SidebarItem item : group.getItems()) {
				item.collectRows(out);
			}
		}
		return out;
	}

	/** The items changed (added, folded, activated): keep exactly one tab stop on a visible item. */
	void contentChanged() {
		final List<SidebarItem> rows = visibleRows();
		if (rows.isEmpty()) {
			this.roving = null;
			return;
		}
		SidebarItem wanted = this.roving;
		while (wanted != null && !rows.contains(wanted)) {
			wanted = wanted.getParentItem();
		}
		if (wanted == null) {
			wanted = this.active != null && rows.contains(this.active) ? this.active : rows.get(0);
		}
		setRoving(wanted);
	}

	void setRoving(final SidebarItem item) {
		if (this.roving != null && this.roving != item) {
			this.roving.setRowTabStop(false);
		}
		this.roving = item;
		if (item != null) {
			item.setRowTabStop(true);
		}
	}

	void moveFocus(final SidebarItem from, final int delta) {
		final List<SidebarItem> rows = visibleRows();
		final int index = rows.indexOf(from);
		if (index < 0) {
			return;
		}
		final int target = Math.max(0, Math.min(rows.size() - 1, index + delta));
		focusItem(rows.get(target));
	}

	void moveFocusTo(final boolean first) {
		final List<SidebarItem> rows = visibleRows();
		if (!rows.isEmpty()) {
			focusItem(rows.get(first ? 0 : rows.size() - 1));
		}
	}

	private void focusItem(final SidebarItem item) {
		item.focusRow();
		this.scroll.scrollToShow(item.getRow());
	}

	// ========================================================================
	// Look: variant, side
	// ========================================================================

	/** @return the look */
	public SidebarVariant getVariant() {
		return this.variant;
	}

	/**
	 * Choose the look.
	 * @param variant plain, floating or inset (not null)
	 */
	public void setVariant(final SidebarVariant variant) {
		if (variant == null) {
			throw new IllegalArgumentException("Sidebar.setVariant(null)");
		}
		this.variant = variant;
		applyVariant();
	}

	private void applyVariant() {
		this.frame.setStyleName(this.variant.panelStyle());
		this.contentHolder.setStyleName(this.variant.contentStyle());
		this.layout.requestLayout();
		requestRedraw();
	}

	/** @return the edge of the window the sidebar sits against */
	public DrawerSide getSide() {
		return this.side;
	}

	/**
	 * Put the sidebar against the left or the right edge.
	 * @param side {@link DrawerSide#LEFT} or {@link DrawerSide#RIGHT}
	 */
	public void setSide(final DrawerSide side) {
		if (side != DrawerSide.LEFT && side != DrawerSide.RIGHT) {
			throw new IllegalArgumentException("Sidebar.setSide(" + side + "): LEFT or RIGHT");
		}
		this.side = side;
		this.narrowDrawer.setSide(side);
		this.layout.requestLayout();
	}

	// ========================================================================
	// Width, rail, breakpoint
	// ========================================================================

	private float styleNumber(final String key, final float fallback) {
		return this.frame.getStyle().number(key, StyleState.NORMAL, fallback);
	}

	/** @return the width of the expanded panel, in logical pixels */
	public float getPanelWidth() {
		return this.width > 0.0f ? this.width : styleNumber("width", DEFAULT_WIDTH);
	}

	/**
	 * Set the width of the expanded panel, within the minimum and the maximum.
	 * @param width logical pixels (zero or negative: the {@code width} of the style)
	 */
	public void setPanelWidth(final float width) {
		this.width = width <= 0.0f ? -1.0f : clampWidth(width);
		this.narrowDrawer.setPanelSize(getPanelWidth());
		this.layout.requestLayout();
	}

	private float clampWidth(final float wanted) {
		final float min = getMinWidth();
		final float max = Math.max(min, getMaxWidth());
		return Math.max(min, Math.min(max, wanted));
	}

	/** @return the narrowest the user can drag the panel, in logical pixels */
	public float getMinWidth() {
		return this.minWidth > 0.0f ? this.minWidth : styleNumber("min-width", DEFAULT_MIN_WIDTH);
	}

	/**
	 * Set the narrowest width of a drag (and of {@link #setPanelWidth}).
	 * @param min logical pixels (zero or negative: the {@code min-width} of the style)
	 */
	public void setMinWidth(final float min) {
		this.minWidth = min <= 0.0f ? -1.0f : min;
		if (this.width > 0.0f) {
			this.width = clampWidth(this.width);
		}
		this.layout.requestLayout();
	}

	/** @return the widest the user can drag the panel, in logical pixels */
	public float getMaxWidth() {
		return this.maxWidth > 0.0f ? this.maxWidth : styleNumber("max-width", DEFAULT_MAX_WIDTH);
	}

	/**
	 * Set the widest width of a drag (and of {@link #setPanelWidth}).
	 * @param max logical pixels (zero or negative: the {@code max-width} of the style)
	 */
	public void setMaxWidth(final float max) {
		this.maxWidth = max <= 0.0f ? -1.0f : max;
		if (this.width > 0.0f) {
			this.width = clampWidth(this.width);
		}
		this.layout.requestLayout();
	}

	/** @return the width of the rail, in logical pixels */
	public float getRailWidth() {
		return styleNumber("rail-width", DEFAULT_RAIL_WIDTH);
	}

	/** @return whether a drag of the inner edge changes the width */
	public boolean isResizable() {
		return this.resizable;
	}

	/**
	 * Allow or forbid the drag of the inner edge.
	 * @param resizable false to fix the width
	 */
	public void setResizable(final boolean resizable) {
		this.resizable = resizable;
		if (!resizable) {
			this.dragging = false;
		}
	}

	/** @return the window width under which the sidebar becomes a drawer, in logical pixels; zero when never */
	public float getBreakpoint() {
		return this.breakpoint >= 0.0f ? this.breakpoint : styleNumber("breakpoint", DEFAULT_BREAKPOINT);
	}

	/**
	 * Set the width under which the sidebar becomes a drawer opened by the trigger.
	 * @param breakpoint logical pixels; zero to never, negative to follow the {@code breakpoint} of the style
	 */
	public void setBreakpoint(final float breakpoint) {
		this.breakpoint = breakpoint < 0.0f ? -1.0f : breakpoint;
		this.layout.requestLayout();
		requestLayout();
	}

	/** @return whether the sidebar is a drawer now (the window is under the breakpoint) */
	public boolean isNarrow() {
		return this.narrow;
	}

	/** @return whether the narrow-mode drawer is open */
	public boolean isDrawerOpen() {
		return this.narrow && this.narrowDrawer.isOpen();
	}

	/** The length of the panel in the layout, in pixels. */
	float panelLengthPx(final float whole) {
		final float expanded = px(getPanelWidth());
		final float railPx = px(getRailWidth());
		final float length = railPx + (expanded - railPx) * this.collapseTween.get();
		return Math.round(Math.max(0.0f, Math.min(whole, length)));
	}

	// ========================================================================
	// Collapse
	// ========================================================================

	/** @return whether the sidebar is collapsed (a rail of icons) or collapsing */
	public boolean isCollapsed() {
		return this.collapsed;
	}

	/**
	 * Collapse or expand from the program: it emits nothing ({@link #onCollapse} is the user's).
	 * @param collapsed true for the rail
	 */
	public void setCollapsed(final boolean collapsed) {
		changeCollapsed(collapsed);
	}

	private void changeCollapsed(final boolean wanted) {
		this.collapsed = wanted;
		this.collapseTween.go(wanted ? 0.0f : 1.0f);
		refreshTriggers();
	}

	/** The tooltip of the triggers says what they do now: collapse, expand, or open or close the drawer. */
	private void refreshTriggers() {
		final String text;
		if (this.narrow) {
			text = this.narrowDrawer.isOpen() ? "_T{ewol.drawer.close}" : "_T{ewol.drawer.open}";
		} else {
			text = this.collapsed ? "_T{ewol.sidebar.expand}" : "_T{ewol.sidebar.collapse}";
		}
		for (final Button button : this.triggers) {
			button.setTooltip(text);
		}
	}

	private void collapseStep() {
		updateRail();
		this.layout.requestLayout();
	}

	private void updateRail() {
		final boolean wanted = !this.narrow && this.collapseTween.get() < 0.5f;
		if (wanted == this.rail) {
			return;
		}
		this.rail = wanted;
		for (final SidebarGroup group : this.groups) {
			group.setRail(wanted);
		}
		refreshHolders();
		refreshMarks();
		contentChanged();
	}

	/** The collapse keys in the narrow mode, where the pop-up of the drawer holds the keyboard. */
	private boolean narrowKey(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove, final boolean isDown) {
		if (this.narrow && this.collapseShortcut != null && isDown && this.collapseShortcut.matches(special, unicodeValue, kbMove)) {
			toggleByUser();
			return true;
		}
		return false;
	}

	/** Collapse or expand because the user asked (trigger, Ctrl+B): the drawer opens in the narrow mode. */
	void toggleByUser() {
		if (this.narrow) {
			this.narrowDrawer.change(!this.narrowDrawer.isOpen(), true);
			refreshTriggers();
			return;
		}
		changeCollapsed(!this.collapsed);
		emit(COLLAPSE, this.collapsed);
	}

	/**
	 * A button that collapses and expands the sidebar (opens the drawer in the narrow mode), with the Material
	 * {@code view-sidebar} icon. Place it in the page, a tool bar for example.
	 * @return a new flat button
	 */
	public Button trigger() {
		final Button button = new Button();
		button.setStyleName("Sidebar.trigger");
		final Icon icon = Icon.create("view-sidebar");
		icon.setIconSize(20);
		button.setContent(icon);
		button.onClick(this::toggleByUser);
		this.triggers.add(button);
		refreshTriggers();
		return button;
	}

	/** @return the keys that collapse the sidebar, null when none */
	public String getCollapseShortcut() {
		return this.collapseKeys;
	}

	/**
	 * Change the keys that collapse the sidebar.
	 * @param keys a shortcut text ({@code ctrl+b}), null to turn it off
	 */
	public void setCollapseShortcut(final String keys) {
		if (keys == null) {
			this.collapseShortcut = null;
			this.collapseKeys = null;
			return;
		}
		final EventShortCut parsed = EventShortCut.parseOrThrow("Sidebar.setCollapseShortcut", keys);
		this.collapseShortcut = parsed;
		this.collapseKeys = keys;
	}

	@Override
	protected boolean onEventWindowShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		if (this.collapseShortcut != null && isDown && this.collapseShortcut.matches(special, unicodeValue, kbMove)) {
			toggleByUser();
			return true;
		}
		return false;
	}

	// ========================================================================
	// Layout: the narrow mode
	// ========================================================================

	@Override
	protected void onLayout() {
		if (!this.propertyHide) {
			final float limit = getBreakpoint();
			final boolean wanted = limit > 0.0f && this.size.x() > 0.0f && this.size.x() < px(limit);
			if (wanted != this.narrow) {
				setNarrow(wanted);
			}
		}
		super.onLayout();
	}

	private void setNarrow(final boolean wanted) {
		this.narrow = wanted;
		if (wanted) {
			this.layout.hidePanel();
			this.narrowDrawer.setPanelSize(getPanelWidth());
			this.narrowDrawer.setPanel(this.frame);
			this.rail = false;
			for (final SidebarGroup group : this.groups) {
				group.setRail(false);
			}
			refreshHolders();
		} else {
			this.narrowDrawer.setOpen(false);
			this.narrowDrawer.setPanel(null);
			this.layout.showPanel(this.frame);
		}
		updateRail();
		refreshMarks();
		refreshTriggers();
		this.layout.requestLayout();
	}

	// ========================================================================
	// The drag of the inner edge
	// ========================================================================

	private boolean onGrip(final Vector2f pos) {
		if (!this.resizable || this.narrow || this.rail || !this.layout.hasPanel()) {
			return false;
		}
		final Vector2f origin = this.frame.getOrigin();
		final Vector2f size = this.frame.getSize();
		if (pos.y() < origin.y() || pos.y() > origin.y() + size.y()) {
			return false;
		}
		final float grip = px(GRIP);
		final float edge = this.side == DrawerSide.LEFT ? origin.x() + size.x() : origin.x();
		return pos.x() >= edge - grip && pos.x() <= edge + grip;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (this.dragging || onGrip(pos)) {
			return this;
		}
		return super.getWidgetAtPos(pos);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down && onGrip(event.pos())) {
			this.dragging = true;
			return true;
		}
		if (event.status() == KeyStatus.up && this.dragging) {
			this.dragging = false;
			return true;
		}
		if (event.status() == KeyStatus.move && this.dragging) {
			final Vector2f origin = this.frame.getOrigin();
			final Vector2f size = this.frame.getSize();
			final float panelPx = this.side == DrawerSide.LEFT ? event.pos().x() - origin.x()
					: origin.x() + size.x() - event.pos().x();
			final float logical = clampWidth(panelPx / px(1.0f));
			if (logical != getPanelWidth()) {
				this.width = logical;
				this.narrowDrawer.setPanelSize(logical);
				this.layout.requestLayout();
				emit(RESIZE, logical);
			}
			return true;
		}
		return false;
	}

	// ========================================================================
	// Events and Fluent API
	// ========================================================================

	/**
	 * Listen to the user choosing an item.
	 * @param listener receives the key of the item
	 * @return this sidebar
	 */
	public Sidebar onSelect(final Consumer<String> listener) {
		subscribe(SELECT, listener);
		return this;
	}

	/**
	 * Listen to the user collapsing or expanding the sidebar.
	 * @param listener receives true for collapsed
	 * @return this sidebar
	 */
	public Sidebar onCollapse(final Consumer<Boolean> listener) {
		subscribe(COLLAPSE, listener);
		return this;
	}

	/**
	 * Listen to the user dragging the edge.
	 * @param listener receives the new width in logical pixels
	 * @return this sidebar
	 */
	public Sidebar onResize(final Consumer<Float> listener) {
		subscribe(RESIZE, listener);
		return this;
	}

	/**
	 * Fluent: the header.
	 * @param header the widget
	 * @return this sidebar
	 */
	public Sidebar header(final Widget header) {
		setHeader(header);
		return this;
	}

	/**
	 * Fluent: the footer.
	 * @param footer the widget
	 * @return this sidebar
	 */
	public Sidebar footer(final Widget footer) {
		setFooter(footer);
		return this;
	}

	/**
	 * Fluent: the page beside the sidebar.
	 * @param content the widget
	 * @return this sidebar
	 */
	public Sidebar content(final Widget content) {
		setContent(content);
		return this;
	}

	/**
	 * Fluent: the active item.
	 * @param key its key
	 * @return this sidebar
	 */
	public Sidebar active(final String key) {
		setActive(key);
		return this;
	}

	/**
	 * Fluent: the look.
	 * @param variant plain, floating or inset
	 * @return this sidebar
	 */
	public Sidebar variant(final SidebarVariant variant) {
		setVariant(variant);
		return this;
	}

	/**
	 * Fluent: the edge.
	 * @param side left or right
	 * @return this sidebar
	 */
	public Sidebar side(final DrawerSide side) {
		setSide(side);
		return this;
	}

	/**
	 * Fluent: collapse or expand from the program, emitting nothing.
	 * @param collapsed true for the rail
	 * @return this sidebar
	 */
	public Sidebar collapsed(final boolean collapsed) {
		setCollapsed(collapsed);
		return this;
	}

	/**
	 * Fluent: the width of the expanded panel in logical pixels.
	 * @param width the width
	 * @return this sidebar
	 */
	public Sidebar panelWidth(final float width) {
		setPanelWidth(width);
		return this;
	}

	/**
	 * Fluent: the narrowest and the widest width of a drag.
	 * @param min the narrowest
	 * @param max the widest
	 * @return this sidebar
	 */
	public Sidebar widthRange(final float min, final float max) {
		setMinWidth(min);
		setMaxWidth(max);
		return this;
	}

	/**
	 * Fluent: the breakpoint under which it is a drawer.
	 * @param breakpoint logical pixels, zero for never
	 * @return this sidebar
	 */
	public Sidebar breakpoint(final float breakpoint) {
		setBreakpoint(breakpoint);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Sidebar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Sidebar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Sidebar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Sidebar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Sidebar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Sidebar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Sidebar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Sidebar grow() {
		super.grow();
		return this;
	}

	@Override
	public Sidebar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Sidebar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Sidebar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Sidebar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Sidebar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Sidebar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Sidebar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Sidebar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Sidebar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Sidebar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Sidebar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Sidebar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Sidebar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Sidebar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Sidebar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Sidebar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Sidebar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Sidebar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Sidebar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Sidebar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Sidebar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
