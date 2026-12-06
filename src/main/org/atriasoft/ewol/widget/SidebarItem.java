/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.atriasoft.gale.context.Cursor;

/**
 * An entry of a {@link Sidebar}: an icon, a label, a count, an action shown on hover and, below it, sub-items that
 * fold under a chevron.
 * <pre>{@code
 * final SidebarItem inbox = SidebarItem.create("home", "Inbox").badge(12).action("plus", () -> compose());
 * final SidebarItem projects = SidebarItem.create("folder", "Projects").add(SidebarItem.create(null, "Atria"));
 * }</pre>
 *
 * <p>An item with sub-items is a folder: a click, Enter or Space folds or unfolds it (Right unfolds, Left folds), it
 * is never the active one. Any other item is chosen: it becomes the active item of its sidebar and
 * {@link Sidebar#onSelect} fires, for the user only. Folding and every setter emit nothing. In the rail of a collapsed
 * sidebar only the icon shows, and a tooltip shows the label.</p>
 */
public final class SidebarItem extends CompoundWidget {
	private final SidebarRow row;
	private final LinearLayout column;
	private final Box subBox;
	private final LinearLayout subColumn;
	private final List<SidebarItem> subItems = new ArrayList<>();
	private Sidebar owner = null;
	private SidebarItem parentItem = null;
	private String key = null;
	private boolean expanded = false;
	private boolean rail = false;
	private Runnable actionListener = null;

	/**
	 * An item with a label alone.
	 * @param label a plain text or a {@code _T{key}}
	 */
	public SidebarItem(final String label) {
		this(null, label);
	}

	/**
	 * An item with an icon and a label.
	 * @param iconName the name of a theme icon ({@code home}, {@code folder}...), null for none
	 * @param label a plain text or a {@code _T{key}}
	 */
	public SidebarItem(final String iconName, final String label) {
		this.row = new SidebarRow(this, iconName, label);
		this.column = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		this.column.add(this.row);
		this.subColumn = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		this.subBox = new Box(this.subColumn);
		this.subBox.setStyleName("Sidebar.sub");
		this.subBox.setVisible(false);
		this.column.add(this.subBox);
		this.column.setStretch(true);
		this.subColumn.setStretch(true);
		this.subBox.setStretch(true);
		setStretch(true);
		setPart(this.column);
		setFocusable(false);
		setTabStop(false);
		this.row.getAction().onClick(this::actionByUser);
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the label, as given */
	public String getLabel() {
		return this.row.getLabel().getText();
	}

	/**
	 * Set the label.
	 * @param label a plain text or a {@code _T{key}}
	 */
	public void setLabel(final String label) {
		this.row.getLabel().setText(label);
	}

	/**
	 * What {@link Sidebar#onSelect} and {@link Sidebar#setActive(String)} name this item by: its key, else its label.
	 * @return the key
	 */
	public String getKey() {
		return this.key != null ? this.key : getLabel();
	}

	/**
	 * Name this item.
	 * @param key the key (null for the label)
	 */
	public void setKey(final String key) {
		this.key = key;
	}

	/**
	 * Change the icon.
	 * @param iconName the name of a theme icon
	 */
	public void setIconName(final String iconName) {
		this.row.setIconName(iconName);
	}

	/**
	 * Show a count after the label ({@link Badge} rules: "99+" past 99).
	 * @param count the count, zero or less to hide it
	 */
	public void setBadge(final int count) {
		setBadgeText(count <= 0 ? null : count > Badge.DEFAULT_MAX ? Badge.DEFAULT_MAX + "+" : Integer.toString(count));
	}

	/**
	 * Show a word after the label.
	 * @param text the text, null or empty to hide it
	 */
	public void setBadgeText(final String text) {
		this.row.setBadgeText(text);
	}

	/**
	 * Give the item an action button, shown when the pointer or the focus is on the item.
	 * @param iconName the icon of the button ({@code plus}, {@code menu}...)
	 * @param action what it does, for the user (it is not run by the setter)
	 */
	public void setAction(final String iconName, final Runnable action) {
		this.actionListener = action;
		this.row.setHasAction(action != null, iconName);
	}

	/** @return whether this item is the active one of its sidebar */
	public boolean isActive() {
		return this.row.isActive();
	}

	/** @return the line of the item (the widget that has the focus), for a test that clicks it */
	public Widget getRow() {
		return this.row;
	}

	// ========================================================================
	// Sub-items
	// ========================================================================

	/**
	 * Add sub-items: this item becomes a folder.
	 * @param items the items
	 * @return this item
	 */
	public SidebarItem add(final SidebarItem... items) {
		for (final SidebarItem sub : items) {
			sub.parentItem = this;
			this.subItems.add(sub);
			this.subColumn.add(sub);
			if (this.owner != null) {
				// this item is in a sidebar already: the new item joins it as the others did
				sub.bind(this.owner);
				sub.setRail(this.rail);
			}
		}
		this.row.setChildren(!this.subItems.isEmpty());
		refreshSub();
		if (this.owner != null) {
			this.owner.contentChanged();
		}
		return this;
	}

	/** @return the sub-items */
	public List<SidebarItem> getSubItems() {
		return Collections.unmodifiableList(this.subItems);
	}

	/** @return whether the sub-items show */
	public boolean isExpanded() {
		return this.expanded;
	}

	/**
	 * Fold or unfold the sub-items from the program: it emits nothing.
	 * @param expanded true to unfold
	 */
	public void setExpanded(final boolean expanded) {
		if (this.expanded == expanded) {
			return;
		}
		this.expanded = expanded;
		this.row.setExpanded(expanded);
		refreshSub();
		if (this.owner != null) {
			this.owner.contentChanged();
		}
	}

	private void refreshSub() {
		this.subBox.setVisible(this.expanded && !this.rail && !this.subItems.isEmpty());
		requestLayout();
	}

	// ========================================================================
	// Internal: the sidebar and the line talk
	// ========================================================================

	void bind(final Sidebar owner) {
		this.owner = owner;
		for (final SidebarItem sub : this.subItems) {
			sub.bind(owner);
		}
	}

	void setActiveMark(final boolean active) {
		this.row.setActive(active);
	}

	void setRail(final boolean rail) {
		this.rail = rail;
		this.row.setRail(rail);
		refreshSub();
		for (final SidebarItem sub : this.subItems) {
			sub.setRail(rail);
		}
	}

	SidebarItem getParentItem() {
		return this.parentItem;
	}

	/** Add this line and the lines of the sub-items shown, in the order of the screen. */
	void collectRows(final List<SidebarItem> out) {
		out.add(this);
		if (this.expanded && !this.rail) {
			for (final SidebarItem sub : this.subItems) {
				sub.collectRows(out);
			}
		}
	}

	/** @return whether {@code other} is one of the sub-items of this item, at any depth */
	boolean holds(final SidebarItem other) {
		for (SidebarItem up = other.parentItem; up != null; up = up.parentItem) {
			if (up == this) {
				return true;
			}
		}
		return false;
	}

	void chooseByUser() {
		if (!this.subItems.isEmpty()) {
			if (this.rail && this.owner != null) {
				// the sub-items do not show in the rail: the sidebar expands and the folder opens
				this.owner.expandByUser(this);
			} else {
				setExpanded(!this.expanded);
			}
			return;
		}
		if (this.owner != null) {
			this.owner.selectByUser(this);
		}
	}

	private void actionByUser() {
		if (this.actionListener != null) {
			this.actionListener.run();
		}
	}

	void rowFocused() {
		if (this.owner != null) {
			this.owner.setRoving(this);
		}
	}

	void moveFocus(final int delta) {
		if (this.owner != null) {
			this.owner.moveFocus(this, delta);
		}
	}

	void moveFocusTo(final boolean first) {
		if (this.owner != null) {
			this.owner.moveFocusTo(first);
		}
	}

	void arrowRight() {
		if (this.subItems.isEmpty() || this.rail) {
			return;
		}
		if (!this.expanded) {
			setExpanded(true);
		} else {
			this.subItems.get(0).focusRow();
		}
	}

	void arrowLeft() {
		if (!this.subItems.isEmpty() && this.expanded) {
			setExpanded(false);
		} else if (this.parentItem != null) {
			this.parentItem.focusRow();
		}
	}

	void focusRow() {
		this.row.requestFocus(FocusCause.KEYBOARD);
	}

	void setRowTabStop(final boolean tabStop) {
		this.row.setTabStop(tabStop);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create an item.
	 * @param iconName the name of a theme icon, null for none
	 * @param label a plain text or a {@code _T{key}}
	 * @return a new item
	 */
	public static SidebarItem create(final String iconName, final String label) {
		return new SidebarItem(iconName, label);
	}

	/**
	 * Fluent: the key.
	 * @param key the key
	 * @return this item
	 */
	public SidebarItem key(final String key) {
		setKey(key);
		return this;
	}

	/**
	 * Fluent: a count.
	 * @param count the count
	 * @return this item
	 */
	public SidebarItem badge(final int count) {
		setBadge(count);
		return this;
	}

	/**
	 * Fluent: a word.
	 * @param text the text
	 * @return this item
	 */
	public SidebarItem badgeText(final String text) {
		setBadgeText(text);
		return this;
	}

	/**
	 * Fluent: an action button.
	 * @param iconName the icon
	 * @param action what it does
	 * @return this item
	 */
	public SidebarItem action(final String iconName, final Runnable action) {
		setAction(iconName, action);
		return this;
	}

	/**
	 * Fluent: fold or unfold.
	 * @param expanded true to unfold
	 * @return this item
	 */
	public SidebarItem expanded(final boolean expanded) {
		setExpanded(expanded);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public SidebarItem onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public SidebarItem onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public SidebarItem id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public SidebarItem tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public SidebarItem tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public SidebarItem shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public SidebarItem visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public SidebarItem grow() {
		super.grow();
		return this;
	}

	@Override
	public SidebarItem grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public SidebarItem stretch() {
		super.stretch();
		return this;
	}

	@Override
	public SidebarItem stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public SidebarItem align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public SidebarItem minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public SidebarItem minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public SidebarItem minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public SidebarItem maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public SidebarItem maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public SidebarItem maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public SidebarItem width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public SidebarItem height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public SidebarItem widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public SidebarItem heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public SidebarItem clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public SidebarItem clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public SidebarItem focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public SidebarItem tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public SidebarItem style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public SidebarItem disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public SidebarItem cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
