/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Uri;

/**
 * A choice of a {@link RadialMenu}: a short label, an optional icon, an optional shortcut key, and optionally a sub-ring
 * of choices of its own (one level).
 * <pre>{@code
 * RadialItem.of("Heal", "plus").shortcut('h');
 * RadialItem.of("Spells", "settings").sub(RadialItem.of("Fire"), RadialItem.of("Ice"), RadialItem.of("Light"));
 * RadialItem.of("Drop", "delete").disabled(true).data(slot);
 * }</pre>
 *
 * <p>The label is shown as it is given: translate it before ({@code ETranslate.tr}). The icon is the name of an icon of
 * the theme ({@code "plus"}, as {@link Icon#create(String)}) or an {@link Uri}. The {@link #data(Object) data} is
 * left for the application and comes back with the item in {@link RadialMenu#SELECT}.</p>
 *
 * <p>An item is a plain value: the menu reads it when it draws, so one that changes ({@link #disabled(boolean)}) is
 * seen at the next opening of the menu, or at the next change of its pointer or keyboard state.</p>
 */
public final class RadialItem {
	private final String label;
	private String icon = null;
	private Uri iconUri = null;
	private char shortcut = 0;
	private boolean disabled = false;
	private final List<RadialItem> children = new ArrayList<>();
	/** The item whose sub-ring holds this one: it cannot have a sub-ring itself (one level). */
	private RadialItem owner = null;
	private Object data = null;

	private RadialItem(final String label) {
		this.label = label;
	}

	/**
	 * Create an item.
	 * @param label the short text of the choice, as it is shown (it must not be null)
	 * @return a new item
	 */
	public static RadialItem of(final String label) {
		if (label == null) {
			throw new IllegalArgumentException("RadialItem.of(null): give the label of the item");
		}
		return new RadialItem(label);
	}

	/**
	 * Create an item with an icon of the theme.
	 * @param label the short text of the choice, as it is shown
	 * @param icon the name of an icon of the theme ({@code "plus"}, {@code "home"}...)
	 * @return a new item
	 */
	public static RadialItem of(final String label, final String icon) {
		return of(label).icon(icon);
	}

	/** @return the text of the choice */
	public String getLabel() {
		return this.label;
	}

	/** @return the name of the icon of the theme, null for none (or when the icon is an {@link #getIconUri() Uri}) */
	public String getIcon() {
		return this.icon;
	}

	/** @return the source of the icon when it was given as an {@link Uri}, else null */
	public Uri getIconUri() {
		return this.iconUri;
	}

	/** @return the key that chooses the item, 0 for none */
	public char getShortcut() {
		return this.shortcut;
	}

	/** @return whether the item cannot be chosen (it is drawn dimmed, the keys pass over it) */
	public boolean isDisabled() {
		return this.disabled;
	}

	/** @return the items of the sub-ring, empty for none (a copy: use {@link #sub(RadialItem...)} to change it) */
	public List<RadialItem> getChildren() {
		return List.copyOf(this.children);
	}

	/** @return whether choosing the item opens a sub-ring */
	public boolean hasChildren() {
		return !this.children.isEmpty();
	}

	/** @return the value the application attached to the item, null for none */
	public Object getData() {
		return this.data;
	}

	/**
	 * Set the icon, by the name of an icon of the theme.
	 * @param name the name ({@code "plus"}), null for no icon
	 * @return this item for chaining
	 */
	public RadialItem icon(final String name) {
		this.icon = name == null || name.isEmpty() ? null : name;
		this.iconUri = null;
		return this;
	}

	/**
	 * Set the icon, from an SVG file.
	 * @param source the SVG, null for no icon
	 * @return this item for chaining
	 */
	public RadialItem icon(final Uri source) {
		this.iconUri = source;
		this.icon = null;
		return this;
	}

	/**
	 * Set the key that chooses the item while the menu is open (the letter of the label, shown with it). The case does
	 * not matter. The digits 1 to 9 always choose the item of that rank.
	 * @param key the key, 0 for none
	 * @return this item for chaining
	 */
	public RadialItem shortcut(final char key) {
		this.shortcut = key;
		return this;
	}

	/**
	 * Set whether the item cannot be chosen.
	 * @param value true to disable it
	 * @return this item for chaining
	 */
	public RadialItem disabled(final boolean value) {
		this.disabled = value;
		return this;
	}

	/**
	 * Give the item a sub-ring: choosing it opens the ring in place, with these items.
	 * @param items from 2 to 12 items (none: no sub-ring); a sub-ring holds no other ring (one level)
	 * @return this item for chaining
	 * @throws IllegalArgumentException when the count is not in 2 to 12, when an item is null or has a sub-ring itself,
	 *         or when this item is in the sub-ring of another (a refused call changes nothing)
	 */
	public RadialItem sub(final RadialItem... items) {
		if (items == null || items.length == 0) {
			clearChildren();
			return this;
		}
		// the whole call is checked before the item changes: a refused call leaves the sub-ring as it was
		if (items.length < RadialMenu.MIN_ITEMS || items.length > RadialMenu.MAX_ITEMS) {
			throw new IllegalArgumentException("RadialItem.sub(...): a ring holds " + RadialMenu.MIN_ITEMS + " to "
					+ RadialMenu.MAX_ITEMS + " items, got " + items.length);
		}
		if (this.owner != null) {
			throw new IllegalArgumentException("RadialItem.sub(...): a sub-ring holds no other ring (one level), '"
					+ this.label + "' is in the sub-ring of '" + this.owner.label + "'");
		}
		for (final RadialItem it : items) {
			if (it == null) {
				throw new IllegalArgumentException("RadialItem.sub(...): an item is null");
			}
			if (it == this || it.hasChildren()) {
				throw new IllegalArgumentException("RadialItem.sub(...): a sub-ring holds no other ring (one level), '"
						+ it.label + "' has one");
			}
		}
		clearChildren();
		for (final RadialItem it : items) {
			this.children.add(it);
			it.owner = this;
		}
		return this;
	}

	private void clearChildren() {
		for (final RadialItem old : this.children) {
			if (old.owner == this) {
				old.owner = null;
			}
		}
		this.children.clear();
	}

	/**
	 * Attach a value of the application to the item.
	 * @param value anything, null for none
	 * @return this item for chaining
	 */
	public RadialItem data(final Object value) {
		this.data = value;
		return this;
	}

	@Override
	public String toString() {
		return "RadialItem[" + this.label + "]";
	}
}
