/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.ShortcutFormatter;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A strip of tools, horizontal or vertical: icon buttons, toggles, separators, spacers and any widget (a search
 * field, a {@link ButtonGroup}).
 * <pre>{@code
 * Toolbar.horizontal()
 *         .button("open", "folder", "_T{app.open}", "ctrl+o", () -> open())      // the tooltip reads "Open [Ctrl+O]"
 *         .button("save", "content-save", "_T{app.save}", "ctrl+s", () -> save())
 *         .separator()
 *         .toggle("grid", "grid", "_T{app.grid}", null, true, on -> showGrid(on))
 *         .spacer()                                                              // pushes what follows to the end
 *         .widget(TextField.create());
 * }</pre>
 *
 * <p>An item is named by an {@code id} (null for one that is never looked up): {@link #setToggled(String, boolean)},
 * {@link #setItemDisabled(String, boolean)} and {@link #getItemWidget(String)} find it. The label is the tooltip of an
 * icon button (a plain text or a {@code _T{key}}), followed by the keys: {@code Label [Ctrl+S]}. The keys are
 * registered on the toolbar, so they work while the focus is in it; register the same keys on the window
 * ({@code window.shortcut(...)}) for them to work everywhere.</p>
 *
 * <p>The items that do not fit are left out, from the end, and a {@code >>} button at the end opens a menu of them
 * (a button, a toggle shown with a check): {@link #getOverflowCount()} counts them. A widget that does not fit is
 * hidden and has no entry in the menu, so give the widgets that must stay first. An item the application hides
 * ({@link #setItemVisible}, or {@code setVisible(false)} on its widget) stays hidden, takes no room and is not in the
 * menu.</p>
 *
 * <p>The keyboard: the toolbar is one tab stop, the button that has the focus, or the one that had it last; the
 * arrows (Left and Right, or Up and Down in a vertical one), Home and End move the focus along the buttons, and
 * Space presses the focused one. The widgets of the toolbar (a field) are tab stops of their own.</p>
 *
 * <p>The action of an item runs when the user presses it: a setter ({@code setToggled}...) never calls one.</p>
 *
 * <p>Theme: {@code Toolbar} (the strip: background, border, padding, {@code gap} between two items),
 * {@code Toolbar.vertical} (the strip standing), {@code Toolbar.button} (a flat button, a hover and a checked
 * background) and {@code Toolbar.separator} ({@code line-color}, {@code line-width}, {@code space}, {@code length},
 * {@code inset}).</p>
 */
public final class Toolbar extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(Toolbar.class);
	/** The name of the style of the strip standing. */
	private static final String VERTICAL_STYLE = "Toolbar.vertical";
	/** The name of the style of a button of the strip. */
	private static final String BUTTON_STYLE = "Toolbar.button";
	/** The space between two items, in logical pixels: the style number {@code gap} of {@code Toolbar}. */
	private static final float ITEM_GAP = 2.0f;

	/** What an item of the strip is. */
	private enum Kind {
		BUTTON, TOGGLE, SEPARATOR, SPACER, WIDGET
	}

	/** One item: its widget and what the overflow menu needs. */
	private static final class Item {
		private final Kind kind;
		private final String id;
		private final Widget widget;
		private final String label;
		private final String icon;
		private final String keys;
		private final Runnable action;
		private final Consumer<Boolean> toggled;
		/** Whether the item was hidden for lack of room. */
		private boolean overflowed = false;
		/** Whether the application wants the item shown ({@link Toolbar#setItemVisible}, or a {@code setVisible} on its widget). */
		private boolean wanted = true;
		/** The least size the widget has when shown: a hidden widget measures nothing, and the room it would take decides to show it again. */
		private Vector2f least = Vector2f.ZERO;

		Item(final Kind kind, final String id, final Widget widget, final String label, final String icon,
				final String keys, final Runnable action, final Consumer<Boolean> toggled) {
			this.kind = kind;
			this.id = id;
			this.widget = widget;
			this.label = label;
			this.icon = icon;
			this.keys = keys;
			this.action = action;
			this.toggled = toggled;
		}

		boolean isButton() {
			return this.kind == Kind.BUTTON || this.kind == Kind.TOGGLE;
		}

		/**
		 * What the application did to the widget since the last layout: a widget the strip left shown that is hidden
		 * now was hidden by the application, a widget the strip hid for lack of room that is shown now was shown by it.
		 */
		void observe() {
			final boolean shown = this.widget.isVisible();
			if (!this.overflowed) {
				this.wanted = shown;
			} else if (shown) {
				this.wanted = true;
			}
		}
	}

	/** A line between two groups of items, from the theme ({@code Toolbar.separator}). */
	private static final class Divider extends Widget {
		/** The width of the line: the style number {@code line-width}. */
		private static final float THICKNESS = 1.0f;
		/** The room taken along the strip: {@code space}. */
		private static final float SPACE = 7.0f;
		/** The least length across the strip: {@code length}. */
		private static final float LENGTH = 16.0f;
		/** The room kept at both ends of the line: {@code inset}. */
		private static final float INSET = 2.0f;
		private final CompositingGC lineDraw = new CompositingGC();
		private boolean vertical = false;

		Divider() {
			setStyleName("Toolbar.separator");
			setStretch(true);
		}

		void setStanding(final boolean vertical) {
			if (this.vertical != vertical) {
				this.vertical = vertical;
				requestRedraw();
				requestLayout();
			}
		}

		@Override
		protected Widget getWidgetAtPos(final Vector2f pos) {
			return null;
		}

		@Override
		protected void measure() {
			final float space = px(getStyle().number("space", StyleState.NORMAL, SPACE));
			final float length = px(getStyle().number("length", StyleState.NORMAL, LENGTH));
			if (this.vertical) {
				this.minSize = new Vector2f(length, space);
				this.maxSize = new Vector2f(Float.MAX_VALUE, space);
			} else {
				this.minSize = new Vector2f(space, length);
				this.maxSize = new Vector2f(space, Float.MAX_VALUE);
			}
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			this.lineDraw.clear();
			final float thickness = px(getStyle().number("line-width", StyleState.NORMAL, THICKNESS));
			final float margin = px(getStyle().number("inset", StyleState.NORMAL, INSET));
			final Vector2f pos;
			final Vector2f lineSize;
			if (this.vertical) {
				pos = new Vector2f(margin, (this.size.y() - thickness) * 0.5f);
				lineSize = new Vector2f(this.size.x() - 2.0f * margin, thickness);
			} else {
				pos = new Vector2f((this.size.x() - thickness) * 0.5f, margin);
				lineSize = new Vector2f(thickness, this.size.y() - 2.0f * margin);
			}
			this.lineDraw.setPaintFillColor(getStyle().color("line-color", getStyleState(), Color.GRAY));
			this.lineDraw.setPaintStrokeWidth(0);
			this.lineDraw.addRectangle(pos, lineSize);
			this.lineDraw.flush();
		}

		@Override
		protected void onDraw() {
			this.lineDraw.draw(true);
		}
	}

	/** The row of the items: it hides the ones that do not fit, and shows the {@code >>} button when it did. */
	private final class Strip extends LinearLayout {
		Strip() {
			super(DisplayMode.HORIZONTAL);
			setGap(ITEM_GAP);
		}

		private boolean standing() {
			return getMode() == DisplayMode.VERTICAL;
		}

		/** The size of the ">>" button along the strip, in pixels, as it is when shown (it is hidden until something overflows). */
		private float alongMore() {
			final Vector2f least = Toolbar.this.more.measuredMinSizeShown();
			return Math.round(standing() ? least.y() : least.x());
		}

		private float along(final Item item) {
			return Math.round(standing() ? item.least.y() : item.least.x());
		}

		@Override
		boolean measuresHidden() {
			return true;
		}

		@Override
		protected void measure() {
			setGap(Toolbar.this.getStyle().number("gap", StyleState.NORMAL, ITEM_GAP));
			// the room an item takes is what decides to show it again: the size it has when shown is kept (a hidden
			// widget measures nothing)
			float across = 0.0f;
			for (final Item item : Toolbar.this.items) {
				LayoutPass.measureEvenHidden(item.widget);
				item.least = item.widget.measuredMinSizeShown();
				item.observe();
				if (item.wanted) {
					across = Math.max(across, standing() ? item.least.x() : item.least.y());
				}
			}
			LayoutPass.measureEvenHidden(Toolbar.this.more);
			final Vector2f more = Toolbar.this.more.measuredMinSizeShown();
			across = Math.max(across, standing() ? more.x() : more.y());
			// the strip can be as short as its ">>" button: what does not fit goes into the menu
			this.minSize = standing() ? new Vector2f(across, Math.round(more.y())) : new Vector2f(Math.round(more.x()), across);
			this.maxSize = Vector2f.MAX_VALUE;
		}

		@Override
		protected void onLayout() {
			final float available = standing() ? this.size.y() : this.size.x();
			final float gap = Math.round(px(getGap()));
			// the items the application wants shown: the others take no room and never go to the menu
			final List<Item> all = new ArrayList<>();
			for (final Item item : Toolbar.this.items) {
				item.observe();
				if (item.wanted) {
					all.add(item);
				} else {
					item.overflowed = false;
					item.widget.setVisible(false);
				}
			}
			float total = 0.0f;
			for (final Item item : all) {
				total += along(item) + (total > 0.0f ? gap : 0.0f);
			}
			int kept = all.size();
			if (total > available + 0.01f) {
				// the room of the ">>" button is kept even though it is hidden until now
				final float limit = available - alongMore() - gap;
				float used = 0.0f;
				kept = 0;
				for (final Item item : all) {
					final float need = along(item) + (kept > 0 ? gap : 0.0f);
					if (used + need > limit) {
						break;
					}
					used += need;
					kept++;
				}
				// nothing dangles before the ">>" button: a separator or a spacer that ends what is kept goes
				while (kept > 0 && !all.get(kept - 1).isButton() && all.get(kept - 1).kind != Kind.WIDGET) {
					kept--;
				}
			}
			final boolean overflow = kept < all.size();
			for (int iii = 0; iii < all.size(); iii++) {
				final Item item = all.get(iii);
				item.overflowed = iii >= kept;
				item.widget.setVisible(!item.overflowed);
			}
			Toolbar.this.more.setVisible(overflow);
			super.onLayout();
		}
	}

	private final Strip strip = new Strip();
	private final List<Item> items = new ArrayList<>();
	private final Button more;
	/** The button that has the tab stop when none of them has the focus: the last one that had it. */
	private Button active = null;

	/** An empty horizontal toolbar. */
	public Toolbar() {
		this.more = Button.icon("chevron-double-right");
		this.more.setStyleName(BUTTON_STYLE);
		this.more.setTooltip("_T{ewol.toolbar.more}");
		this.more.setVisible(false);
		this.more.onClick(() -> openOverflow());
		this.strip.setAlign(Alignment.LEFT);
		this.strip.add(this.more);
		setPart(this.strip);
		setFocusable(false);
		setTabStop(false);
		this.propertyStretch = true;
	}

	// ========================================================================
	// Content
	// ========================================================================

	/** @return an empty horizontal toolbar */
	public static Toolbar create() {
		return new Toolbar();
	}

	/** @return an empty horizontal toolbar */
	public static Toolbar horizontal() {
		return new Toolbar();
	}

	/** @return an empty vertical toolbar */
	public static Toolbar vertical() {
		final Toolbar toolbar = new Toolbar();
		toolbar.setVertical(true);
		return toolbar;
	}

	private void addItem(final Item item) {
		if (item.id != null) {
			for (final Item other : this.items) {
				if (item.id.equals(other.id)) {
					throw new IllegalArgumentException("Toolbar: the id \"" + item.id + "\" is already used by an item");
				}
			}
		}
		// the ">>" button stays the last child
		this.strip.remove(this.more);
		this.items.add(item);
		this.strip.add(item.widget);
		this.strip.add(this.more);
		if (item.widget instanceof final Divider divider) {
			divider.setStanding(isVertical());
		}
	}

	private static String tooltipOf(final String label, final String keys) {
		final String hint = keys == null ? "" : String.join("+", ShortcutFormatter.parse(keys));
		if (hint.isEmpty()) {
			return label;
		}
		return label == null || label.isEmpty() ? "[" + hint + "]" : label + " [" + hint + "]";
	}

	private Button buildButton(final String icon, final String label) {
		if (icon == null && (label == null || label.isEmpty())) {
			throw new IllegalArgumentException("Toolbar: a button needs an icon or a label");
		}
		final Button button = icon != null ? Button.icon(icon) : Button.create(label);
		button.setStyleName(BUTTON_STYLE);
		return button;
	}

	private static void run(final Runnable action) {
		if (action == null) {
			return;
		}
		try {
			action.run();
		} catch (final Throwable error) {
			LOGGER.error("Toolbar: the action of an item failed", error);
		}
	}

	/**
	 * Add a button.
	 * @param id the name of the item, null for none
	 * @param icon the icon of the button (in theme/icon/, without the extension), null for a button of text
	 * @param label the label, the tooltip of an icon button (a plain text or a {@code _T{key}})
	 * @param action what a click runs
	 * @return this toolbar
	 * @throws IllegalArgumentException when there is no icon nor label, or the id is already used
	 */
	public Toolbar button(final String id, final String icon, final String label, final Runnable action) {
		return button(id, icon, label, null, action);
	}

	/**
	 * Add a button with its keys: the tooltip reads {@code Label [Ctrl+S]}, and the keys run the action while the
	 * focus is in the toolbar.
	 * @param id the name of the item, null for none
	 * @param icon the icon of the button, null for a button of text
	 * @param label the label (a plain text or a {@code _T{key}})
	 * @param keys the shortcut ({@code ctrl+s}), null for none
	 * @param action what a click or the keys run
	 * @return this toolbar
	 * @throws IllegalArgumentException when there is no icon nor label, the keys are not a shortcut, or the id is used
	 */
	public Toolbar button(final String id, final String icon, final String label, final String keys, final Runnable action) {
		final Button button = buildButton(icon, label);
		button.setTooltip(tooltipOf(label, keys));
		button.onClick(() -> run(action));
		if (keys != null) {
			shortcut(keys, () -> {
				if (!button.isDisabled()) {
					run(action);
				}
			});
		}
		addItem(new Item(Kind.BUTTON, id, button, label, icon, keys, action, null));
		return this;
	}

	/**
	 * Add a toggle: a button that stays pressed.
	 * @param id the name of the item, null for none
	 * @param icon the icon of the button, null for a button of text
	 * @param label the label (a plain text or a {@code _T{key}})
	 * @param keys the shortcut, null for none
	 * @param on whether it starts pressed
	 * @param onChange called with the new state when the user toggles it (not by {@link #setToggled}), null for none
	 * @return this toolbar
	 * @throws IllegalArgumentException when there is no icon nor label, the keys are not a shortcut, or the id is used
	 */
	public Toolbar toggle(final String id, final String icon, final String label, final String keys, final boolean on,
			final Consumer<Boolean> onChange) {
		final Button button = buildButton(icon, label);
		button.setTooltip(tooltipOf(label, keys));
		button.setChecked(on);
		final Runnable flip = () -> {
			button.setChecked(!button.isChecked());
			if (onChange != null) {
				try {
					onChange.accept(button.isChecked());
				} catch (final Throwable error) {
					LOGGER.error("Toolbar: the action of a toggle failed", error);
				}
			}
		};
		button.onClick(flip);
		if (keys != null) {
			shortcut(keys, () -> {
				if (!button.isDisabled()) {
					flip.run();
				}
			});
		}
		addItem(new Item(Kind.TOGGLE, id, button, label, icon, keys, null, onChange));
		return this;
	}

	/** @return this toolbar, with a line between the items before and after */
	public Toolbar separator() {
		final Divider divider = new Divider();
		addItem(new Item(Kind.SEPARATOR, null, divider, null, null, null, null, null));
		return this;
	}

	/** @return this toolbar, with a space that takes the room left: what follows goes to the end */
	public Toolbar spacer() {
		addItem(new Item(Kind.SPACER, null, Spacer.flex(), null, null, null, null, null));
		return this;
	}

	/**
	 * Add any widget (a search field, a {@link ButtonGroup}, a {@link Label}).
	 * @param widget the widget (not null)
	 * @return this toolbar
	 */
	public Toolbar widget(final Widget widget) {
		return widget(null, widget);
	}

	/**
	 * Add any widget, with a name.
	 * @param id the name of the item, null for none
	 * @param widget the widget (not null)
	 * @return this toolbar
	 * @throws IllegalArgumentException when the widget is null or the id is already used
	 */
	public Toolbar widget(final String id, final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("Toolbar.widget(null): give the widget");
		}
		addItem(new Item(Kind.WIDGET, id, widget, null, null, null, null, null));
		return this;
	}

	private Item find(final String id) {
		for (final Item item : this.items) {
			if (id != null && id.equals(item.id)) {
				return item;
			}
		}
		throw new IllegalArgumentException("Toolbar: no item named \"" + id + "\"");
	}

	/**
	 * The widget of an item.
	 * @param id the name of the item
	 * @return its widget (the Button of a button or a toggle)
	 * @throws IllegalArgumentException when no item has this name
	 */
	public Widget getItemWidget(final String id) {
		return find(id).widget;
	}

	/**
	 * Press or release a toggle from the code: nothing is called.
	 * @param id the name of the toggle
	 * @param on the new state
	 * @throws IllegalArgumentException when no item has this name, or it is not a toggle
	 */
	public void setToggled(final String id, final boolean on) {
		final Item item = find(id);
		if (item.kind != Kind.TOGGLE) {
			throw new IllegalArgumentException("Toolbar.setToggled(\"" + id + "\"): this item is not a toggle");
		}
		((Button) item.widget).setChecked(on);
	}

	/**
	 * @param id the name of the toggle
	 * @return whether the toggle is pressed
	 * @throws IllegalArgumentException when no item has this name, or it is not a toggle
	 */
	public boolean isToggled(final String id) {
		final Item item = find(id);
		if (item.kind != Kind.TOGGLE) {
			throw new IllegalArgumentException("Toolbar.isToggled(\"" + id + "\"): this item is not a toggle");
		}
		return ((Button) item.widget).isChecked();
	}

	/**
	 * Disable or enable an item (a disabled button does not react and its entry of the menu is grayed).
	 * @param id the name of the item
	 * @param disabled true to disable it
	 * @throws IllegalArgumentException when no item has this name
	 */
	public void setItemDisabled(final String id, final boolean disabled) {
		find(id).widget.setDisabled(disabled);
	}

	/**
	 * Show or hide an item, whatever the room: a hidden item takes none and has no entry in the {@code >>} menu. A
	 * {@code setVisible} on the widget of the item ({@link #getItemWidget}) does the same.
	 * @param id the name of the item
	 * @param visible false to hide it
	 * @throws IllegalArgumentException when no item has this name
	 */
	public void setItemVisible(final String id, final boolean visible) {
		final Item item = find(id);
		item.wanted = visible;
		// a widget left out for lack of room stays hidden until the next layout decides
		item.widget.setVisible(visible && !item.overflowed);
		requestLayout();
	}

	/**
	 * @param id the name of the item
	 * @return whether the application wants the item shown (false for an item it hid): an item that does not fit is
	 *         still true, it is in the {@code >>} menu
	 * @throws IllegalArgumentException when no item has this name
	 */
	public boolean isItemVisible(final String id) {
		final Item item = find(id);
		item.observe();
		return item.wanted;
	}

	/** @return the number of items (without the {@code >>} button) */
	public int getItemCount() {
		return this.items.size();
	}

	/** @return how many items are in the menu of the {@code >>} button (after a layout), 0 when all fit */
	public int getOverflowCount() {
		int count = 0;
		for (final Item item : this.items) {
			if (item.overflowed && item.isButton()) {
				count++;
			}
		}
		return count;
	}

	/** @return whether the toolbar is vertical */
	public boolean isVertical() {
		return this.strip.getMode() == DisplayMode.VERTICAL;
	}

	/**
	 * Make the toolbar horizontal or vertical.
	 * @param vertical true for a column of items
	 */
	public void setVertical(final boolean vertical) {
		if (vertical == isVertical()) {
			return;
		}
		this.strip.setMode(vertical ? DisplayMode.VERTICAL : DisplayMode.HORIZONTAL);
		this.strip.setAlign(vertical ? Alignment.TOP_LEFT : Alignment.LEFT);
		this.more.setContent(Icon.create(vertical ? "chevron-double-down" : "chevron-double-right"));
		setStyleName(vertical ? VERTICAL_STYLE : null);
		for (final Item item : this.items) {
			if (item.widget instanceof final Divider divider) {
				divider.setStanding(vertical);
			}
		}
		requestRedrawTree();
		requestLayout();
	}

	/**
	 * Fluent {@link #setVertical(boolean)}.
	 * @param vertical true for a column of items
	 * @return this toolbar
	 */
	public Toolbar standing(final boolean vertical) {
		setVertical(vertical);
		return this;
	}

	// ========================================================================
	// The ">>" menu
	// ========================================================================

	private void openOverflow() {
		final Menu menu = Menu.create();
		boolean pendingSeparator = false;
		boolean any = false;
		for (final Item item : this.items) {
			if (!item.overflowed) {
				continue;
			}
			if (item.kind == Kind.SEPARATOR) {
				pendingSeparator = any;
				continue;
			}
			if (!item.isButton()) {
				continue;
			}
			if (pendingSeparator) {
				menu.separator();
				pendingSeparator = false;
			}
			any = true;
			final String shown = item.label != null ? item.label : ((Button) item.widget).getText();
			final String text = shown != null ? shown : "";
			final boolean on = item.kind == Kind.TOGGLE && ((Button) item.widget).isChecked();
			final String icon = on ? "check" : item.icon;
			if (item.widget.isDisabled()) {
				menu.disabledItem(text, icon);
			} else {
				final Button button = (Button) item.widget;
				menu.item(text, icon, item.keys, () -> button.activate());
			}
		}
		if (any) {
			menu.anchorBelow(this.more).show();
		}
	}

	// ========================================================================
	// Keyboard: one tab stop, the arrows move along the buttons
	// ========================================================================

	/** The buttons the arrows go along: the buttons and toggles shown, then the {@code >>} button. */
	private List<Button> navigation() {
		final List<Button> out = new ArrayList<>();
		for (final Item item : this.items) {
			if (item.isButton() && item.widget.isVisible() && !item.widget.isDisabled()) {
				out.add((Button) item.widget);
			}
		}
		if (this.more.isVisible()) {
			out.add(this.more);
		}
		return out;
	}

	private boolean isNavigation(final Widget widget) {
		return widget == this.more || this.items.stream().anyMatch(item -> item.widget == widget && item.isButton());
	}

	/** One tab stop for all the buttons: the focused one, else the last that was, else the first. */
	@Override
	protected void collectTabStops(final List<Widget> out) {
		final List<Widget> inside = new ArrayList<>();
		super.collectTabStops(inside);
		Widget chosen = getWidgetManager().focusGet();
		if (chosen instanceof final Button button && inside.contains(chosen) && isNavigation(chosen)) {
			this.active = button;
		} else {
			chosen = this.active != null && inside.contains(this.active) ? this.active : null;
		}
		for (final Widget stop : inside) {
			if (chosen == null && isNavigation(stop)) {
				chosen = stop;
			}
			if (stop == chosen || !isNavigation(stop)) {
				out.add(stop);
			}
		}
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final Widget focused = getWidgetManager().focusGet();
		if (!isNavigation(focused)) {
			return super.onEventEntry(event);
		}
		final Button button = (Button) focused;
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			if (!event.repeat() && !button.isDisabled()) {
				button.activate();
			}
			return true;
		}
		final boolean standing = isVertical();
		final KeyKeyboard type = event.type();
		final List<Button> buttons = navigation();
		if (buttons.isEmpty()) {
			return super.onEventEntry(event);
		}
		final int index = buttons.indexOf(button);
		final int target;
		if (type == (standing ? KeyKeyboard.UP : KeyKeyboard.LEFT)) {
			target = Math.floorMod(index - 1, buttons.size());
		} else if (type == (standing ? KeyKeyboard.DOWN : KeyKeyboard.RIGHT)) {
			target = Math.floorMod(index + 1, buttons.size());
		} else if (type == KeyKeyboard.START || type == KeyKeyboard.HOME) {
			target = 0;
		} else if (type == KeyKeyboard.END) {
			target = buttons.size() - 1;
		} else {
			return super.onEventEntry(event);
		}
		final Button next = buttons.get(target);
		this.active = next;
		next.requestFocus(FocusCause.KEYBOARD);
		return true;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Toolbar borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Toolbar borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Toolbar background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Toolbar transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Toolbar border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Toolbar cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Toolbar padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Toolbar padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Toolbar padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Toolbar margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Toolbar margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Toolbar margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Toolbar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Toolbar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Toolbar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Toolbar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Toolbar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Toolbar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Toolbar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Toolbar grow() {
		super.grow();
		return this;
	}

	@Override
	public Toolbar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Toolbar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Toolbar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Toolbar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Toolbar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Toolbar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Toolbar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Toolbar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Toolbar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Toolbar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Toolbar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Toolbar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Toolbar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Toolbar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Toolbar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Toolbar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Toolbar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Toolbar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Toolbar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Toolbar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Toolbar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
